package com.b204.datame.user.repository;

import com.b204.datame.user.domain.SocialLoginEntity;
import com.b204.datame.user.domain.SocialLoginPlatform;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SocialLoginRepository extends JpaRepository<SocialLoginEntity, Long> {
    @Query("""
      select sl
      from SocialLoginEntity sl
      join fetch sl.user
      where sl.platform = :platform
        and sl.platformId = :platformId
  """)
    Optional<SocialLoginEntity> findByPlatformAndPlatformId(
            SocialLoginPlatform platform,
            String platformId
    );
}
