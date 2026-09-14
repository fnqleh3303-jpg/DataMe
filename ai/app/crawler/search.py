"""티스토리 검색.

www.tistory.com/api/v1/search/posts 는 비공식 내부 API다(키 불필요).
실측 특성: 검색어당 최대 ~540건(18페이지 x 30건)에서 잘린다.
-> 글이 많은 가게는 최근 몇 달치만 나오므로, '검색어를 늘리는 것'이 커버리지 확장 수단이다
   (스노우볼: 1차에서 발견한 메뉴명을 2차 검색어로 되먹임 — cli.py 참고).
"""
from __future__ import annotations

import time

import httpx

SEARCH_API = "https://www.tistory.com/api/v1/search/posts"
DELAY = 0.5


def search_posts(client: httpx.Client, query: str, pages: int = 1) -> list[dict]:
    """검색어 하나로 글 메타데이터(제목/요약/URL/발행일) 목록을 반환."""
    entries: list[dict] = []
    for page in range(1, pages + 1):
        r = client.get(
            SEARCH_API,
            params={"keyword": query, "page": page, "sort": "ACCURACY"},
        )
        r.raise_for_status()
        data = r.json()["data"]
        for e in data["searchedEntries"]:
            entries.append(
                {
                    "url": e["entryUrl"],
                    "title": e["entryTitle"],
                    "summary": e["entrySummary"],
                    "published": e["entryPublished"],
                    "query": query,
                }
            )
        if not data.get("nextPage"):
            break
        time.sleep(DELAY)
    return entries
