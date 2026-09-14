"""빵집 메뉴 크롤링 결과 내부 API.

크롤러가 병합해 둔 menus.json 을 그대로 서빙한다. BE 가 추천 데이터로
가져갈 때 쓰며, /internal 프리픽스라 내부 인증(main.py)이 걸린다.
"""

import json
import logging
from pathlib import Path

from fastapi import APIRouter, HTTPException

from app.core.config import get_settings

logger = logging.getLogger(__name__)

router = APIRouter(prefix="/internal/crawler", tags=["crawler"])


@router.get("/menus")
def get_menus() -> dict:
    """빵집별 병합 메뉴 사전(메뉴명/가격/특징태그/평가문구/언급수)을 반환한다."""
    path = Path(get_settings().crawler_data_dir) / "out" / "menus.json"
    if not path.exists():
        raise HTTPException(status_code=404, detail="아직 크롤링 결과가 없습니다")
    return json.loads(path.read_text(encoding="utf-8"))
