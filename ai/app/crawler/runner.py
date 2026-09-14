"""빵집 후기 크롤링 주기 실행기.

run_forever() 가 lifespan 에서 태스크로 떠서 CRAWLER_INTERVAL_HOURS 마다
run_once() 를 돌린다. 파이프라인 본체는 동기 코드(블로킹 HTTP + sleep)라
이벤트 루프를 막지 않도록 asyncio.to_thread 로 실행한다.

체크포인트(검색어/URL 단위 JSONL)가 데이터 디렉터리에 남으므로 매 실행은
'신규 글만' 크롤링·정제하는 증분 실행이다. 이전 결과에서 발견된 메뉴명을
다음 실행의 검색어로 되먹이는 스노우볼 확장도 이 파일이 담당한다.
"""

import asyncio
import json
import logging
import time
from collections import Counter
from datetime import UTC, datetime
from pathlib import Path

import httpx
from openai import OpenAI

from app.core.config import get_settings
from app.crawler.crawl import crawl_post
from app.crawler.extract import extract_menu
from app.crawler.images import process_post_images
from app.crawler.merge import merge_bakery, normalize
from app.crawler.search import search_posts

logger = logging.getLogger(__name__)

UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/126.0 Safari/537.36"
CRAWL_DELAY = 1.0
BAKERIES_PATH = Path(__file__).with_name("bakeries.json")


def _load_jsonl(path: Path) -> list[dict]:
    if not path.exists():
        return []
    return [json.loads(line) for line in path.read_text(encoding="utf-8").splitlines() if line]


def _append_jsonl(path: Path, row: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("a", encoding="utf-8") as f:
        f.write(json.dumps(row, ensure_ascii=False) + "\n")


def _snowball_queries(bakery_name: str, menus_path: Path, limit: int) -> list[str]:
    """이전 병합 결과에서 검증된 메뉴명(2회 이상 언급)을 추가 검색어로 만든다."""
    if limit <= 0 or not menus_path.exists():
        return []
    menus = json.loads(menus_path.read_text(encoding="utf-8"))
    queries: list[str] = []
    for row in menus.get(bakery_name, []):
        menu = row["name"].replace(bakery_name, "").strip()
        if row["mentions"] >= 2 and len(normalize(menu)) >= 2:
            queries.append(f"{bakery_name} {menu}")
        if len(queries) >= limit:
            break
    return queries


def run_once() -> dict[str, int]:
    """검색 -> 크롤 -> 정제 -> 이미지 -> 병합 1회 실행. 빵집별 메뉴 수를 반환한다."""
    settings = get_settings()
    data_dir = Path(settings.crawler_data_dir)
    hits_path = data_dir / "raw" / "search_hits.jsonl"
    posts_path = data_dir / "raw" / "posts.jsonl"
    ext_path = data_dir / "extracted" / "extractions.jsonl"
    img_path = data_dir / "extracted" / "image_extractions.jsonl"
    menus_path = data_dir / "out" / "menus.json"

    bakeries = json.loads(BAKERIES_PATH.read_text(encoding="utf-8"))
    llm = OpenAI(
        api_key=settings.openai_api_key.get_secret_value() if settings.openai_api_key else None,
        base_url=settings.openai_base_url,
    )
    model = settings.openai_model

    with httpx.Client(headers={"User-Agent": UA}, timeout=30, follow_redirects=True) as web:
        # 검색 (검색어 단위 체크포인트 + 스노우볼)
        hits = _load_jsonl(hits_path)
        done_queries = {(h["bakery"], h["query"]) for h in hits}
        known_urls = {h["url"] for h in hits}
        for bakery in bakeries:
            name = bakery["name"]
            queries = list(bakery["queries"]) + _snowball_queries(
                name, menus_path, settings.crawler_snowball
            )
            new_hits = 0
            for query in queries:
                if (name, query) in done_queries:
                    continue
                for e in search_posts(web, query):
                    # 제목/요약에 가게명이 없는 글은 LLM 에 보내기 전에 컷
                    if name not in e["title"] and name not in e["summary"]:
                        continue
                    if e["url"] in known_urls:
                        continue
                    row = {"bakery": name, **e}
                    _append_jsonl(hits_path, row)
                    hits.append(row)
                    known_urls.add(e["url"])
                    new_hits += 1
                done_queries.add((name, query))
                time.sleep(0.5)
            logger.info("[크롤러] %s: 검색어 %d개, 신규 글 %d건", name, len(queries), new_hits)

        # 크롤
        posts = _load_jsonl(posts_path)
        crawled = {p["url"] for p in posts}
        per_bakery = Counter(p["bakery"] for p in posts)
        for h in hits:
            if h["url"] in crawled or per_bakery[h["bakery"]] >= settings.crawler_max_posts:
                continue
            time.sleep(CRAWL_DELAY)
            post = crawl_post(web, h["url"])
            if post is None:
                continue
            row = {"bakery": h["bakery"], **post}
            _append_jsonl(posts_path, row)
            posts.append(row)
            crawled.add(h["url"])
            per_bakery[h["bakery"]] += 1

        # 텍스트 정제
        extractions = _load_jsonl(ext_path)
        done = {e["url"] for e in extractions}
        for post in posts:
            if post["url"] in done:
                continue
            ex = extract_menu(llm, model, post["bakery"], post)
            row = {
                "bakery": post["bakery"],
                "url": post["url"],
                "published_at": post["published_at"],
                **ex,
            }
            _append_jsonl(ext_path, row)
            extractions.append(row)
        relevant = [e for e in extractions if e["relevant"]]

        # 이미지 정제
        image_rows = _load_jsonl(img_path)
        if not settings.crawler_skip_images:
            done_img = {r["url"] for r in image_rows}
            for ex in relevant:
                if ex["url"] in done_img:
                    continue
                time.sleep(CRAWL_DELAY)
                r = process_post_images(llm, model, web, ex["bakery"], ex["url"])
                row = {"bakery": ex["bakery"], "url": ex["url"], "relevant": True, **r}
                _append_jsonl(img_path, row)
                image_rows.append(row)

    # 병합
    combined = relevant + [r for r in image_rows if r["items"]]
    menus = {
        b["name"]: merge_bakery(b["name"], [e for e in combined if e["bakery"] == b["name"]])
        for b in bakeries
    }
    menus_path.parent.mkdir(parents=True, exist_ok=True)
    menus_path.write_text(json.dumps(menus, ensure_ascii=False, indent=2), encoding="utf-8")
    (data_dir / "out" / "last_run.txt").write_text(
        datetime.now(UTC).isoformat(), encoding="utf-8"
    )
    return {name: len(rows) for name, rows in menus.items()}


def _seconds_until_due() -> float:
    """마지막 실행 시각 기준으로 다음 실행까지 남은 시간. 기록이 없으면 0."""
    settings = get_settings()
    stamp = Path(settings.crawler_data_dir) / "out" / "last_run.txt"
    if not stamp.exists():
        return 0.0
    try:
        last = datetime.fromisoformat(stamp.read_text(encoding="utf-8").strip())
    except ValueError:
        return 0.0
    elapsed = (datetime.now(UTC) - last).total_seconds()
    return max(0.0, settings.crawler_interval_hours * 3600 - elapsed)


async def run_forever() -> None:
    """주기 실행 루프. 컨테이너 재시작 시 last_run 기준으로 남은 시간만 기다린다."""
    while True:
        wait = _seconds_until_due()
        if wait > 0:
            logger.info("[크롤러] 다음 실행까지 %.0f분 대기", wait / 60)
            await asyncio.sleep(wait)
        try:
            counts = await asyncio.to_thread(run_once)
            logger.info("[크롤러] 실행 완료: %s", counts)
        except Exception:  # noqa: BLE001 - 주기 작업은 죽지 않고 다음 주기에 재시도한다
            logger.exception("[크롤러] 실행 실패. 다음 주기에 재시도합니다")
            await asyncio.sleep(3600)
