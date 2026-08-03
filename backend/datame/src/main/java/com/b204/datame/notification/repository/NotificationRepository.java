package com.b204.datame.notification.repository;

import com.b204.datame.notification.domain.NotificationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 브랜치 3은 저장만 한다.
 * 목록 조회와 읽음 처리 쿼리는 알림 담당자가 여기에 추가한다.
 */
@Repository
public interface NotificationRepository extends JpaRepository<NotificationEntity, Long> {
    List<NotificationEntity> findByUser_UserIdOOrderByCreatedAtDesc(long userId);
    List<NotificationEntity> findByUser_UserIdAndIsReadFalse(long userId);
}
