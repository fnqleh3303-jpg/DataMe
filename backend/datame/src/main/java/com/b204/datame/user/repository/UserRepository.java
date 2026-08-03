package com.b204.datame.user.repository;

import com.b204.datame.user.domain.UserEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends  JpaRepository<UserEntity, Long> {
    Optional<UserEntity> findByEmail(String email);
    boolean existsByEmail(String email);
    boolean existsByNickname(String nickname);

    List<UserEntity> findByNicknameContainsIgnoreCaseOrNameContainingIgnoreCaseOOrderByNicknameAsc(String keyword, String keyword2);
}
