package com.b204.datame.public_request.dto.res;

import com.b204.datame.public_request.domain.PublicRequestEntity;
import com.b204.datame.public_request.domain.PublicRequestScopeType;
import com.b204.datame.public_request.domain.PublicRequestStatus;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@Builder
public class PublicRequestInfoResponseDto {
    private Long requestId;
    private Long personaChatId;
    private Long requesterId;
    private Long approverId;
    private PublicRequestScopeType scopeType;
    private PublicRequestStatus status;
    private boolean isAnonymous;
    private Long startMessageId;
    private Long endMessageId;
    private LocalDateTime requestedAt;
    private LocalDateTime respondedAt;

    public static PublicRequestInfoResponseDto from(PublicRequestEntity publicRequestEntity) {
        return PublicRequestInfoResponseDto.builder()
                .requestId(publicRequestEntity.getPublicRequestId())
                .personaChatId(publicRequestEntity.getPersonaChat().getPersonaChatId())
                .requesterId(publicRequestEntity.getRequester().getUserId())
                .approverId(publicRequestEntity.getApprover() == null
                        ? null
                        : publicRequestEntity.getApprover().getUserId())
                .scopeType(publicRequestEntity.getScopeType())
                .status(publicRequestEntity.getStatus())
                .isAnonymous(publicRequestEntity.isAnonymous())
                .startMessageId(publicRequestEntity.getStartMessageId())
                .endMessageId(publicRequestEntity.getEndMessageId())
                .requestedAt(publicRequestEntity.getRequestedAt())
                .respondedAt(publicRequestEntity.getRespondedAt())
                .build();
    }
}
