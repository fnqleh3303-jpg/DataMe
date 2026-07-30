"""스키마 공통 베이스."""

from typing import Annotated

from pydantic import BaseModel, ConfigDict, Field
from pydantic.alias_generators import to_camel


class StrictModel(BaseModel):
    """JSON Schema 의 additionalProperties: false 에 대응하는 공통 베이스."""

    model_config = ConfigDict(
        alias_generator=to_camel,
        populate_by_name=True,
        extra="forbid",
    )


Score = Annotated[int, Field(ge=0, le=100)]