package com.b204.datame.profile.share.dto.res;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/** 익명 방문자에게 공개가 허용된 프로필 정보만 반환한다. */
public record PublicProfileResponse(
        OwnerResponse owner,
        List<VisibleRelationResponse> visibleRelations,
        VisibleRelationResponse selectedRelation,
        ProfileResponse profile
) {
    public PublicProfileResponse {
        visibleRelations = List.copyOf(visibleRelations);
    }

    /** 방문자 화면 상단에 표시할 프로필 소유자 정보다. */
    public record OwnerResponse(
            @Schema(example = "홍길동")
            String name,

            @Schema(example = "honggildong")
            String nickname,

            @Schema(description = "프로필 이미지가 없으면 null", example = "https://cdn.example/profile.png")
            String profileImageUrl
    ) {
    }

    /** 방문자가 선택할 수 있는 공개 관계 한 건이다. */
    public record VisibleRelationResponse(
            @Schema(example = "1")
            Long relationId,

            @Schema(example = "overall")
            String relationType
    ) {
    }

    /** 선택 관계의 실제 공개 프로필 본문이다. */
    public record ProfileResponse(
            @Schema(example = "답장은 진심인 고양이형")
            String conversationType,

            @Schema(example = "대화를 시작하면 오래 들어주는 편이에요.")
            String conversationTypeIntro,

            List<SpectrumMetricResponse> spectrum,
            List<WordCountResponse> wordCounts
    ) {
        public ProfileResponse {
            spectrum = List.copyOf(spectrum);
            wordCounts = List.copyOf(wordCounts);
        }
    }

    /** 대화 성향 스펙트럼 한 축의 점수와 대표 태그다. */
    public record SpectrumMetricResponse(
            @Schema(example = "STABLE_RELATIONSHIP")
            String code,

            @Schema(example = "관계 안정성")
            String label,

            @Schema(example = "81")
            int score,

            DominantTagResponse dominantTag
    ) {
    }

    /** 한 스펙트럼 축에서 선택된 대표 태그 한 건이다. */
    public record DominantTagResponse(
            @Schema(example = "SECURE")
            String code,

            @Schema(example = "안정형")
            String label,

            @Schema(example = "감정을 비교적 솔직하게 표현하고 대화를 이어가는 경향이 있어요.")
            String description
    ) {
    }

    /** 기존 word_count에서 조회한 자주 쓰는 단어와 횟수다. */
    public record WordCountResponse(
            @Schema(example = "진짜")
            String word,

            @Schema(example = "124")
            int count
    ) {
    }
}
