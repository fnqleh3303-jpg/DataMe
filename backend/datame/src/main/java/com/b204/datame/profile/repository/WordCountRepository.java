package com.b204.datame.profile.repository;

import com.b204.datame.profile.domain.WordCountEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WordCountRepository extends JpaRepository<WordCountEntity, Long> {

    // 워드클라우드는 많이 쓴 단어부터, 횟수가 같으면 단어 오름차순으로 그린다.
    List<WordCountEntity> findAllByProfile_ProfileIdOrderByCountDescWordAsc(Long profileId);

    // 공개 프로필에는 자주 쓰는 단어를 상위 10개까지만 노출한다.
    List<WordCountEntity> findTop10ByProfile_ProfileIdOrderByCountDescWordAsc(Long profileId);
}
