"""글 속 사진(메뉴판/가격표/진열대)에서 비전 LLM 으로 메뉴를 추출.

비용 설계 (사진 1장이 본문 텍스트보다 토큰이 클 수 있어 2단으로 나눈다):
  1단 분류 - 글의 이미지 최대 6장을 저해상도(detail=low)로 '한 번의 호출'에 넣어
             메뉴판/진열대/클로즈업/기타로 분류 (장당 고정 ~85토큰)
  2단 추출 - 글자가 읽히는 메뉴판/가격표/진열대만 고해상도(detail=high)로 추출

주의: blog.kakaocdn.net 이미지 URL 은 서명+만료(expires)가 붙어 있어
      글 HTML 을 새로 받아 그 시점의 URL 로 즉시 내려받아야 한다.
"""

import base64
import json
import re
import time

import httpx
from openai import OpenAI

from app.crawler.extract import create_with_retry

IMG_RE = re.compile(r"https://blog\.kakaocdn\.net/[^\"']+")
MAX_IMAGES_PER_POST = 6
MIN_IMAGE_BYTES = 15_000  # 아이콘/구분선 스킵
CALL_DELAY = 1.5  # 비전 호출은 토큰이 커서 TPM 을 금방 채운다 -> 페이싱

CLASSIFY_SCHEMA = {
    "name": "image_classify",
    "strict": True,
    "schema": {
        "type": "object",
        "properties": {
            "images": {
                "type": "array",
                "items": {
                    "type": "object",
                    "properties": {
                        "index": {"type": "integer", "description": "입력 순서 (0부터)"},
                        "kind": {
                            "type": "string",
                            "enum": ["menu_board", "display", "closeup", "receipt", "other"],
                            "description": "menu_board=메뉴판/가격표, display=진열대, closeup=빵 클로즈업, receipt=영수증",
                        },
                        "readable_text": {"type": "boolean", "description": "메뉴명이나 가격 글자가 읽히는지"},
                    },
                    "required": ["index", "kind", "readable_text"],
                    "additionalProperties": False,
                },
            }
        },
        "required": ["images"],
        "additionalProperties": False,
    },
}

EXTRACT_SCHEMA = {
    "name": "image_menu",
    "strict": True,
    "schema": {
        "type": "object",
        "properties": {
            "items": {
                "type": "array",
                "items": {
                    "type": "object",
                    "properties": {
                        "name": {"type": "string", "description": "사진에서 읽은 메뉴명 (빵/디저트/음료만)"},
                        "price_krw": {"type": ["integer", "null"], "description": "사진에 보이는 원화 가격, 안 보이면 null"},
                    },
                    "required": ["name", "price_krw"],
                    "additionalProperties": False,
                },
            }
        },
        "required": ["items"],
        "additionalProperties": False,
    },
}


def _data_url(raw: bytes) -> str:
    mime = "image/png" if raw[:4] == b"\x89PNG" else "image/jpeg"
    return f"data:{mime};base64,{base64.b64encode(raw).decode()}"


def collect_images(client: httpx.Client, post_url: str) -> list[bytes]:
    """글 HTML 을 새로 받아(서명 URL 갱신) 본문 이미지를 내려받는다."""
    try:
        html = client.get(post_url).text
    except httpx.HTTPError:
        return []
    images: list[bytes] = []
    for url in IMG_RE.findall(html):
        if len(images) >= MAX_IMAGES_PER_POST:
            break
        try:
            raw = client.get(url.replace("&amp;", "&")).content
        except httpx.HTTPError:
            continue
        if len(raw) >= MIN_IMAGE_BYTES:
            images.append(raw)
    return images


def classify_images(llm: OpenAI, model: str, images: list[bytes]) -> list[dict]:
    content: list[dict] = [
        {"type": "text", "text": f"빵집 후기 사진 {len(images)}장이다. 각 사진을 입력 순서대로 분류하라."}
    ]
    for raw in images:
        content.append({"type": "image_url", "image_url": {"url": _data_url(raw), "detail": "low"}})
    time.sleep(CALL_DELAY)
    resp = create_with_retry(
        llm,
        model=model,
        messages=[{"role": "user", "content": content}],
        response_format={"type": "json_schema", "json_schema": CLASSIFY_SCHEMA},
        temperature=0,
    )
    return json.loads(resp.choices[0].message.content)["images"]


def extract_from_image(llm: OpenAI, model: str, bakery_name: str, raw: bytes) -> list[dict]:
    time.sleep(CALL_DELAY)
    resp = create_with_retry(
        llm,
        model=model,
        messages=[
            {
                "role": "user",
                "content": [
                    {
                        "type": "text",
                        "text": f"'{bakery_name}' 빵집 후기 사진이다. 사진에서 글자로 읽히는 메뉴명과 가격만 추출하라. "
                        "빵/디저트/음료가 아닌 것(할인 안내, 매장 정보 등)은 제외. 추측 금지.",
                    },
                    {"type": "image_url", "image_url": {"url": _data_url(raw), "detail": "high"}},
                ],
            }
        ],
        response_format={"type": "json_schema", "json_schema": EXTRACT_SCHEMA},
        temperature=0,
    )
    return json.loads(resp.choices[0].message.content)["items"]


def process_post_images(
    llm: OpenAI, model: str, web: httpx.Client, bakery_name: str, post_url: str
) -> dict:
    """한 글의 이미지에서 메뉴 항목을 추출해 텍스트 추출과 같은 item 형태로 반환."""
    images = collect_images(web, post_url)
    items: list[dict] = []
    n_extracted = 0
    if images:
        kinds = classify_images(llm, model, images)
        for k in kinds:
            usable = k["kind"] in ("menu_board", "receipt") or (
                k["kind"] == "display" and k["readable_text"]
            )
            if not (usable and k["readable_text"]):
                continue
            if not 0 <= k["index"] < len(images):
                continue
            n_extracted += 1
            for it in extract_from_image(llm, model, bakery_name, images[k["index"]]):
                items.append(
                    {
                        "name": it["name"],
                        "price_krw": it["price_krw"],
                        "attributes": [],
                        "quote": None,
                        "quote_verified": False,
                        "sentiment": "neutral",
                        "from_image": True,
                    }
                )
    return {"n_images": len(images), "n_extracted_images": n_extracted, "items": items}
