package com.b204.datame.profile.share.repository;

import com.b204.datame.profile.share.domain.ProfileShareSettingEntity;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProfileShareSettingRepository extends JpaRepository<ProfileShareSettingEntity, Long> {

    /**
     * 설정 응답을 조립할 때 관계 정보를 추가 조회하지 않도록 한 번에 가져온다.
     */
    @EntityGraph(attributePaths = "relation")
    List<ProfileShareSettingEntity> findAllByUser_UserId(Long userId);
}
