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

    /**
     * 방문자 화면에는 공개 설정된 관계만 노출하며 기본 선택에 사용할 수 있도록 관계 순서를 보장한다.
     */
    @EntityGraph(attributePaths = "relation")
    List<ProfileShareSettingEntity> findAllByUser_UserIdAndIsPublicTrueOrderByRelation_IdAsc(Long userId);

    /**
     * 종합 프로필 공개 설정을 자동 생성할 때 쓴다.
     * 사용자가 이미 바꿔 둔 설정을 덮어쓰지 않도록 존재 여부만 확인한다.
     */
    boolean existsByUser_UserIdAndRelation_Id(Long userId, Long relationId);
}
