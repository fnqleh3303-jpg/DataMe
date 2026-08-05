"""스키마 공통 베이스."""

from typing import Annotated

from pydantic import AfterValidator, BaseModel, ConfigDict, Field
from pydantic.alias_generators import to_camel


class StrictModel(BaseModel):
    """JSON Schema 의 additionalProperties: false 에 대응하는 공통 베이스."""

    model_config = ConfigDict(
        alias_generator=to_camel,
        populate_by_name=True,
        extra="forbid",
    )


Score = Annotated[int, Field(ge=0, le=100)]


def _reject_neutral(value: int) -> int:
    """성향 5축은 중립값 50을 허용하지 않는다."""
    if value == 50:
        raise ValueError("성향 점수는 중립값 50을 가질 수 없습니다")
    return value


NonNeutralScore = Annotated[Score, AfterValidator(_reject_neutral)]
