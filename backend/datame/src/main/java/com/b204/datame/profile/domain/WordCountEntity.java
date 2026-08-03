package com.b204.datame.profile.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 자주 쓴 단어와 사용 횟수. 프로필 하나에 여러 행이다.
 * 프로필 화면의 말습관 워드클라우드가 이 값을 읽는다.
 */
@Entity
@Table(
        name = "word_count",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_word_count_profile_word",
                columnNames = {"profile_id", "word"}
        ),
        indexes = @Index(
                name = "idx_word_count_profile_count",
                columnList = "profile_id, count"
        )
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class WordCountEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "word_count_id")
    private Long wordCountId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "profile_id", nullable = false)
    private ProfileEntity profile;

    public void setProfile(ProfileEntity profile) {
        this.profile = profile;
    }

    @Column(name = "word", length = 30, nullable = false)
    private String word;

    // count는 MySQL 예약어가 아니지만 함수명과 겹쳐 보이므로 컬럼명을 명시해 둔다.
    @Column(name = "count", nullable = false)
    private int count;

    @Builder
    public WordCountEntity(ProfileEntity profile, String word, int count) {
        this.profile = profile;
        this.word = word;
        this.count = count;
    }
}
