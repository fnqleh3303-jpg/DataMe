package com.b204.datame.user.account.repository;

import com.b204.datame.user.account.domain.FollowEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FollowRepository extends JpaRepository<FollowEntity, Long> {
    List<FollowEntity> findBySource_UserId(Long userId);
    List<FollowEntity> findByTarget_UserId(Long userId);

    long deleteBySource_UserIdAndTarget_UserId(Long sourceId, Long targetId);

    boolean existsBySource_UserIdAndTarget_UserId(Long sourceId, Long targetId);


}
