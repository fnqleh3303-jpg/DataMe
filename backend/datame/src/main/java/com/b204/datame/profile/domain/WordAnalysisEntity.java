package com.b204.datame.profile.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 말습관 분석 결과. 프로필 하나당 한 행이다.
 * 워커가 결과 콜백의 wordAnalysis로 보내준 값을 그대로 보관한다.
 */
@Entity
@Table(
        name = "word_analysis",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_word_analysis_profile",
                columnNames = "profile_id"
        )
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class WordAnalysisEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "word_analysis_id")
    private Long wordAnalysisId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "profile_id", nullable = false)
    private ProfileEntity profile;

    public void setProfile(ProfileEntity profile) {
        this.profile = profile;
    }

    @Column(name = "question_rate", nullable = false)
    private int questionRate;

    // 비율이 아니라 하루 평균 횟수다. 상한이 없다.
    @Column(name = "empathy_day_avg", nullable = false)
    private int empathyDayAvg;

    @Column(name = "lmao_rate", nullable = false)
    private int lmaoRate;

    @Column(name = "lol_rate", nullable = false)
    private int lolRate;

    @Column(name = "observation", length = 150, nullable = false)
    private String observation;

    @Column(name = "ai_analysis", length = 150, nullable = false)
    private String aiAnalysis;

    @Builder
    public WordAnalysisEntity(
            ProfileEntity profile,
            int questionRate,
            int empathyDayAvg,
            int lmaoRate,
            int lolRate,
            String observation,
            String aiAnalysis
    ) {
        this.profile = profile;
        this.questionRate = questionRate;
        this.empathyDayAvg = empathyDayAvg;
        this.lmaoRate = lmaoRate;
        this.lolRate = lolRate;
        this.observation = observation;
        this.aiAnalysis = aiAnalysis;
    }
}
