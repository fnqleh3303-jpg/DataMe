"""티스토리 글 본문 크롤링.

스킨과 무관하게 존재하는 두 소스를 쓴다:
- 메타데이터: <script type="application/ld+json"> 의 BlogPosting
- 본문: div.contents_style (기본 에디터), 실패 시 구스킨 셀렉터 폴백
"""
from __future__ import annotations

import json
import re

import httpx
from bs4 import BeautifulSoup

CONTENT_SELECTORS = (".contents_style", ".entry-content", ".article_view", ".tt_article_useless_p_margin")
JUNK_SELECTOR = "script, style, iframe, ins, .revenue_unit_item, .container_postbtn, .another_category"
MAX_BODY_CHARS = 8000


def crawl_post(client: httpx.Client, url: str) -> dict | None:
    try:
        r = client.get(url)
        r.raise_for_status()
    except httpx.HTTPError:
        return None

    soup = BeautifulSoup(r.text, "lxml")
    body = next((soup.select_one(s) for s in CONTENT_SELECTORS if soup.select_one(s)), None)
    if body is None:
        return None
    for junk in body.select(JUNK_SELECTOR):
        junk.decompose()

    meta: dict = {}
    for tag in soup.select('script[type="application/ld+json"]'):
        try:
            d = json.loads(tag.string or "")
        except json.JSONDecodeError:
            continue
        if d.get("@type") == "BlogPosting":
            meta = d
            break

    text = re.sub(r"\n{3,}", "\n\n", body.get_text("\n", strip=True))
    return {
        "url": url,
        "title": soup.title.string.strip() if soup.title and soup.title.string else None,
        "published_at": meta.get("datePublished"),
        "text": text[:MAX_BODY_CHARS],
    }
