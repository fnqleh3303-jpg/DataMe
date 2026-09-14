"""애플리케이션 설정.

.env 와 환경 변수에서 값을 읽는다. 모든 항목에 기본값이 있어 .env 가 없어도
기동된다. API 키처럼 특정 기능에서만 필요한 값의 존재 확인은 그 기능을
사용하는 쪽(provider adapter)에서 수행한다.
"""

from functools import lru_cache
from typing import Literal

from pydantic import Field, SecretStr
from pydantic_settings import BaseSettings, SettingsConfigDict

LogLevel = Literal["DEBUG", "INFO", "WARNING", "ERROR", "CRITICAL"]


class Settings(BaseSettings):
    model_config = SettingsConfigDict(
        env_file=".env",
        env_file_encoding="utf-8",
        case_sensitive=False,
        extra="ignore",
    )

    openai_api_key: SecretStr | None = None
    internal_api_key: SecretStr | None = None
    log_level: LogLevel = "INFO"
    request_timeout_seconds: float = Field(default=30.0, gt=0, le=300)

    openai_base_url: str | None = None
    gemini_base_url: str | None = None

    gemini_model: str = "gemini-2.5-flash"
    openai_model: str = "gpt-5.4-mini"
    provider_max_retries: int = Field(default=2, ge=0, le=5)
    provider_retry_base_delay: float = Field(default=1.0, gt=0, le=10)

    # BE-AI
    be_base_url: str = "http://localhost:8080"
    callback_timeout_seconds: float = Field(default=10.0, gt=0, le=60)

    # Redis
    redis_host: str = "localhost"
    redis_port: int = Field(default=6379, gt=0, le=65535)
    redis_password: SecretStr | None = None
    redis_db: int = Field(default=0, ge=0)

    # MySQL
    mysql_host: str = "localhost"
    mysql_port: int = Field(default=3306, gt=0, le=65535)
    mysql_database: str = "datame"
    mysql_user: str = ""
    mysql_password: SecretStr | None = None

    # Qdrant
    qdrant_url: str = "http://localhost:6333"
    qdrant_api_key: SecretStr | None = None
    qdrant_collection: str = "chat_chunks"

    # 임베딩
    embedding_model: str = "text-embedding-3-small"
    embedding_dimension: int = Field(default=1536, gt=0)
    embedding_batch_size: int = Field(default=100, gt=0, le=2048)
    representative_sample_limit: int = Field(default=20, gt=0)

    # RSA
    rsa_private_key_path: str = "keys/private-key.pem"

    # 분석 워커
    worker_enabled: bool = False

    # 빵집 후기 크롤러 (app/crawler). 켜면 lifespan 에서 주기 실행 태스크가 뜬다
    crawler_enabled: bool = False
    crawler_interval_hours: int = Field(default=168, gt=0)  # 기본 주 1회
    crawler_data_dir: str = "data/crawler"  # 체크포인트가 남으므로 볼륨이어야 한다
    crawler_max_posts: int = Field(default=24, gt=0)  # 빵집당 크롤링 글 수 상한
    crawler_snowball: int = Field(default=6, ge=0)  # 메뉴명 되먹임 검색어 수 (0=끔)
    crawler_skip_images: bool = False  # 비전(이미지) 정제 생략 여부

    # 분석 llm
    analysis_chunk_size: int = Field(default=300, gt=0)
    analysis_max_chunks: int = Field(default=8, gt=0, le=50)
    analysis_temperature: float = Field(default=0.3, ge=0, le=2)

    # 공개 대화 요약. 멱등키가 있어도 LLM 은 비결정적이므로 낮게 고정한다
    summary_temperature: float = Field(default=0.2, ge=0, le=2)

    # wordCount 산출 기준
    word_top_n: int = Field(default=20, gt=0, le=100)
    word_min_count: int = Field(default=3, ge=1)


@lru_cache
def get_settings() -> Settings:
    """설정 싱글턴. 테스트에서는 get_settings.cache_clear() 로 초기화한다."""
    return Settings()
