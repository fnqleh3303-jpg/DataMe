"""병합: 글마다 표기가 다른 메뉴를 정규화 키로 묶어 빵집별 메뉴 사전을 만든다.

- 가격: 여러 글의 최빈값(동률이면 최신 글 우선이 아닌 첫 최빈값)
- 특징(attributes): 전 글에서 집계한 태그 카운트 -> 추천 시스템의 취향 매칭 피처
- 평가 문구: quote_verified=True(본문에 실존)인 것만 보존
"""
from __future__ import annotations

import re
from collections import Counter


def normalize(name: str) -> str:
    return re.sub(r"[^0-9a-z가-힣]+", "", name.lower())


def merge_bakery(bakery_name: str, extractions: list[dict]) -> list[dict]:
    grouped: dict[str, dict] = {}
    for ex in extractions:
        for item in ex["items"]:
            key = normalize(item["name"])
            if not key:
                continue
            g = grouped.setdefault(
                key,
                {
                    "names": Counter(),
                    "prices": Counter(),
                    "attributes": Counter(),
                    "quotes": [],
                    "sentiments": Counter(),
                    "mentions": 0,
                    "sources": set(),
                },
            )
            g["names"][item["name"].strip()] += 1
            g["mentions"] += 1
            g["sentiments"][item["sentiment"]] += 1
            g["sources"].add(ex["url"])
            if item["price_krw"]:
                g["prices"][item["price_krw"]] += 1
            for attr in item["attributes"]:
                g["attributes"][normalize(attr)] += 1
            if item.get("quote_verified") and item["quote"] not in g["quotes"]:
                g["quotes"].append(item["quote"])

    rows = []
    for g in grouped.values():
        rows.append(
            {
                "bakery": bakery_name,
                "name": g["names"].most_common(1)[0][0],
                "price_krw": g["prices"].most_common(1)[0][0] if g["prices"] else None,
                "price_candidates": dict(g["prices"]),
                "attributes": [a for a, _ in g["attributes"].most_common(8)],
                "quotes": g["quotes"][:5],
                "sentiment": dict(g["sentiments"]),
                "mentions": g["mentions"],
                "sources": sorted(g["sources"]),
            }
        )
    return sorted(rows, key=lambda r: -r["mentions"])
