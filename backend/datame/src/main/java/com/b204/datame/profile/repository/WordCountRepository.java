package com.b204.datame.profile.repository;

import com.b204.datame.profile.domain.WordCountEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WordCountRepository extends JpaRepository<WordCountEntity, Long> {

    // 워드클라우드는 많이 쓴 단어부터 그린다.
    List<WordCountEntity> findAllByProfile_ProfileIdOrderByCountDesc(Long profileId);
}
