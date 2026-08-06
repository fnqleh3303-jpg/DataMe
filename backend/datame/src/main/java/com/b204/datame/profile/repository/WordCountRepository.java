package com.b204.datame.profile.repository;

import com.b204.datame.profile.domain.WordCountEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface WordCountRepository extends JpaRepository<WordCountEntity, Long> {

    // 워드클라우드는 많이 쓴 단어부터, 횟수가 같으면 단어 오름차순으로 그린다.
    List<WordCountEntity> findAllByProfile_ProfileIdOrderByCountDescWordAsc(Long profileId);

    // 공개 프로필에는 자주 쓰는 단어를 상위 10개까지만 노출한다.
    List<WordCountEntity> findTop10ByProfile_ProfileIdOrderByCountDescWordAsc(Long profileId);

    /**
     * 종합 프로필용 단어 합산. 관계와 이력을 넘어 같은 단어를 한 행으로 합친다.
     *
     * <p>word_count는 (profile_id, word)가 UNIQUE라 합치지 않으면 INSERT가 충돌한다.
     * 합산 결과만 필요하므로 엔티티를 로딩하지 않고 DB에서 GROUP BY 한다.</p>
     */
    @Query("""
            SELECT wordCount.word AS word, SUM(wordCount.count) AS total
            FROM WordCountEntity wordCount
            WHERE wordCount.profile.user.userId = :userId
              AND wordCount.profile.relation.relationType <> :overallRelationType
            GROUP BY wordCount.word
            """)
    List<WordSum> sumWordsByUser(
            @Param("userId") Long userId,
            @Param("overallRelationType") String overallRelationType
    );

    /** GROUP BY 결과를 담는 조회 전용 투영. SUM은 Long으로 온다. */
    interface WordSum {
        String getWord();

        Long getTotal();
    }
}
