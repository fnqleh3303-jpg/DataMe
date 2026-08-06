package com.b204.datame.profile_update_log.service;

import com.b204.datame.profile_update_log.dto.res.ProfileUpdateLogResponseDto;
import com.b204.datame.profile_update_log.repository.ProfileUpdateLogRepository;
import com.b204.datame.user.Exception.UserErrorCode;
import com.b204.datame.user.Exception.UserException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class ProfileUpdateLogService {
    private final ProfileUpdateLogRepository profileUpdateLogRepository;

    @Transactional(readOnly = true)
    public List<ProfileUpdateLogResponseDto> getProfileUpdateLog(
            Long userId,
            int limit
    ) {
        if (limit < 1) {
            throw new IllegalArgumentException("limit은 1 이상이어야 합니다.");
        }

        return profileUpdateLogRepository
                .findLatestLogsOfFollowing(userId, PageRequest.of(0, limit))
                .stream()
                .map(ProfileUpdateLogResponseDto::from)
                .toList();
    }
}
