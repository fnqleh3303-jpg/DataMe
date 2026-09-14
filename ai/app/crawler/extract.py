"""빵집 후기 본문 LLM 정제: 메뉴명 / 가격 / 특징 태그 / 평가 문구 추출.

핵심 설계:
- relevant 판정: 가게 이름이 본문에 없거나 방문기가 아니면 items 를 비운다
  (검색 결과에 '제일성심당' 같은 동명이인 가게, 짜깁기 글이 실제로 섞여 나온다)
- quote 는 본문 '원문 그대로' 발췌하게 하고, 추출 후 substring 검사로 검증한다.
  quote_verified 비율이 곧 환각(hallucination) 지표다.
"""

import json
import logging
import re
import time
from typing import Any

import openai
from openai import OpenAI

logger = logging.getLogger(__name__)

# 비전 호출까지 포함하면 TPM(분당 토큰 한도)을 금방 채우므로 429 는 백오프로 넘긴다
_RETRY_MAX = 6

ATTRIBUTE_HINT = "바삭, 촉촉, 고소, 달콤, 짭짤, 담백, 부드러움, 쫄깃, 진한, 버터리, 크리미, 매콤, 든든함, 가벼움"

MENU_SCHEMA = {
    "name": "menu_extraction",
    "strict": True,
    "schema": {
        "type": "object",
        "properties": {
            "relevant": {
                "type": "boolean",
                "description": "본문에 해당 가게 이름이 실제로 등장하고, 그 가게의 방문기/메뉴 소개인지",
            },
            "items": {
                "type": "array",
                "items": {
                    "type": "object",
                    "properties": {
                        "name": {
                            "type": "string",
                            "description": "메뉴명. 가게 이름 수식어 제거 (예: '성심당 튀김소보로' -> '튀김소보로')",
                        },
                        "price_krw": {
                            "type": ["integer", "null"],
                            "description": "본문에 숫자로 명시된 원화 가격. 없으면 null (추측 금지)",
                        },
                        "attributes": {
                            "type": "array",
                            "items": {"type": "string"},
                            "description": f"본문 평가에 근거한 맛/식감 태그 (예: {ATTRIBUTE_HINT}). 근거 없으면 빈 배열",
                        },
                        "quote": {
                            "type": ["string", "null"],
                            "description": "이 메뉴에 대한 평가 문구를 본문에서 '원문 그대로' 발췌 (한 문장, 수정 금지). 없으면 null",
                        },
                        "sentiment": {
                            "type": "string",
                            "enum": ["positive", "neutral", "negative"],
                            "description": "본문 필자의 이 메뉴에 대한 평가",
                        },
                    },
                    "required": ["name", "price_krw", "attributes", "quote", "sentiment"],
                    "additionalProperties": False,
                },
            },
        },
        "required": ["relevant", "items"],
        "additionalProperties": False,
    },
}

SYSTEM_PROMPT = (
    "너는 블로그 본문에서 특정 빵집의 메뉴 정보를 추출하는 도구다.\n"
    "1) 먼저 본문에 그 가게 이름이 실제로 등장하고 그 가게의 방문기/메뉴 소개인지 판정하라. "
    "가게 이름이 없거나, 이름만 비슷한 다른 가게(예: '성심당'과 '제일성심당'은 다른 가게), "
    "집 레시피, 단순 나열식 광고 글이면 relevant=false 로 하고 items 는 비워라.\n"
    "2) relevant=true 일 때만 본문에 실제 언급된 그 가게의 메뉴를 추출하라. "
    "가격은 본문에 숫자로 명시된 경우만 기록하고 절대 추측하지 마라.\n"
    "3) attributes 는 필자의 실제 평가에 근거한 맛/식감 태그만 넣어라.\n"
    "4) quote 는 반드시 본문에 있는 문장을 한 글자도 바꾸지 말고 그대로 복사하라."
)


def create_with_retry(llm: OpenAI, **kwargs: Any) -> Any:
    """429(TPM 초과)는 몇 초 뒤 풀리는 일시 오류라 지수 백오프로 재시도한다."""
    for attempt in range(_RETRY_MAX):
        try:
            return llm.chat.completions.create(**kwargs)
        except (openai.RateLimitError, openai.APITimeoutError):
            if attempt == _RETRY_MAX - 1:
                raise
            time.sleep(2**attempt * 2)
    raise AssertionError("unreachable")


def extract_menu(llm: OpenAI, model: str, bakery_name: str, post: dict) -> dict:
    resp = create_with_retry(
        llm,
        model=model,
        messages=[
            {"role": "system", "content": SYSTEM_PROMPT},
            {"role": "user", "content": f"가게 이름: {bakery_name}\n\n블로그 본문:\n{post['text']}"},
        ],
        response_format={"type": "json_schema", "json_schema": MENU_SCHEMA},
        temperature=0,
    )
    result = json.loads(resp.choices[0].message.content)
    _verify_quotes(result, post["text"])
    return result


def _squash(s: str) -> str:
    return re.sub(r"\s+", "", s)


def _verify_quotes(extraction: dict, text: str) -> None:
    """quote 가 본문에 실제로 존재하는지 검사해 quote_verified 플래그를 단다."""
    squashed = _squash(text)
    for item in extraction["items"]:
        item["quote_verified"] = bool(item["quote"]) and _squash(item["quote"]) in squashed
