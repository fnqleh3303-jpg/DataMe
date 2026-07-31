package com.b204.datame.user.repository;

import com.b204.datame.user.domain.SocialLoginEntity;
import com.b204.datame.user.domain.SocialLoginPlatform;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SocialLoginRepository extends JpaRepository<SocialLoginEntity, Long> {
    Optional<SocialLoginEntity> findByPlatformAndPlatformId(
            SocialLoginPlatform platform,
            String platformId
    );
}
