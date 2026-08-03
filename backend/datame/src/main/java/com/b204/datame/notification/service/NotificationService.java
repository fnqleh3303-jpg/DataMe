package com.b204.datame.notification.service;

import com.b204.datame.notification.domain.NotificationEntity;
import com.b204.datame.notification.dto.res.NotificationResponseDto;
import com.b204.datame.notification.exception.NotificationErrorCode;
import com.b204.datame.notification.exception.NotificationException;
import com.b204.datame.notification.repository.NotificationRepository;
import com.b204.datame.user.Exception.UserErrorCode;
import com.b204.datame.user.Exception.UserException;
import com.b204.datame.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class NotificationService {
    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    @Transactional
    public List<NotificationResponseDto> getAllUserNotification(Long userId) {
        if(!userRepository.existsById(userId))
            throw new UserException(UserErrorCode.NOT_EXISTS_EMAIL);
        return notificationRepository.findByUser_UserIdOOrderByCreatedAtDesc(userId)
                .stream().map(NotificationResponseDto::from)
                .toList();
    }

    @Transactional
    public void readNotification(Long userId, Long notificationId) {
        // 해당 알림이 존재하는지 확인
        NotificationEntity notificationEntity = notificationRepository.findById(notificationId)
                .orElseThrow(()->new NotificationException(NotificationErrorCode.NOT_EXISTS_NOTIFICATION));
        
        // 내 소유가 아닌 알림에 대해
        if(!notificationEntity.getUser().getUserId().equals(userId))
            throw new NotificationException(NotificationErrorCode.UNAUTHORIZED_NOTIFICATION);

        notificationEntity.markAsRead();
    }

    @Transactional
    public void readAllNotification(Long userId) {
        notificationRepository.findByUser_UserIdAndIsReadFalse(userId)
                .forEach(NotificationEntity::markAsRead);
    }

    @Transactional
    public void deleteNotification(Long userId, Long notificationId) {
        // 해당 알림이 존재하는지 확인
        NotificationEntity notificationEntity = notificationRepository.findById(notificationId)
                .orElseThrow(()->new NotificationException(NotificationErrorCode.NOT_EXISTS_NOTIFICATION));

        // 내 소유가 아닌 알림에 대해
        if(!notificationEntity.getUser().getUserId().equals(userId))
            throw new NotificationException(NotificationErrorCode.UNAUTHORIZED_NOTIFICATION);

        // 삭제
        notificationRepository.delete(notificationEntity);
    }
}
