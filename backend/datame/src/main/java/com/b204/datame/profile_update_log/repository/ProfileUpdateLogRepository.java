package com.b204.datame.profile_update_log.repository;

import com.b204.datame.profile_update_log.domain.ProfileUpdateLogEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProfileUpdateLogRepository extends JpaRepository<ProfileUpdateLogEntity, Long> {

    @EntityGraph(attributePaths = {"user", "user.userImageEntity", "relation"})
    @Query("""
            select log
            from ProfileUpdateLogEntity log
            where exists (
                select follow.followId
                from FollowEntity follow
                where follow.source.userId = :userId
                  and follow.target = log.user
            )
            order by log.createdAt desc, log.profileUpdateLogId desc
            """)
    List<ProfileUpdateLogEntity> findLatestLogsOfFollowing(
            @Param("userId") Long userId,
            Pageable pageable
    );
}
