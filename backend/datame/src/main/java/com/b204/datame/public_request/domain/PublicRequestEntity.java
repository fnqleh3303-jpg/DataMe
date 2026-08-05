package com.b204.datame.public_request.domain;

import com.b204.datame.persona.domain.PersonaChat;
import com.b204.datame.public_chat.domain.PublicChatEntity;
import com.b204.datame.public_request.Exception.PublicRequestErrorCode;
import com.b204.datame.public_request.Exception.PublicRequestException;
import com.b204.datame.user.domain.UserEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.Objects;

@Entity
@Table(
        name = "public_request",
        indexes = {
                @Index(
                        name = "idx_public_request_persona_chat",
                        columnList = "persona_chat_id, public_request_id"
                ),
                @Index(
                        name = "idx_public_request_requester",
                        columnList = "requester_id, status, public_request_id"
                ),
                @Index(
                        name = "idx_public_request_approver",
                        columnList = "approver_id, status, public_request_id"
                )
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PublicRequestEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "public_request_id")
    private Long publicRequestId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "persona_chat_id", nullable = false)
    private PersonaChat personaChat;

    /**
     * 요청자가 공개하려는 메시지 스냅샷이다.
     * 요청 삭제가 승인된 공개 대화까지 전파되지 않도록 REMOVE cascade를 두지 않는다.
     */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "public_chat_id", unique = true)
    private PublicChatEntity publicChat;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requester_id", nullable = false)
    private UserEntity requester;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "approver_id", nullable = false)
    private UserEntity approver;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private PublicRequestStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope_type", nullable = false, length = 20)
    private PublicRequestScopeType scopeType;

    @Column(name = "is_anonymous", nullable = false)
    private boolean isAnonymous;

    /**
     * Redis에 저장된 PersonaChatMessage의 전역 식별자
     * PersonaChatMessage는 JPA 엔티티가 아니므로 외래 키 관계 대신 식별자 값을 보관한다.
     */
    @Column(name = "start_message_id", nullable = false)
    private Long startMessageId;

    @Column(name = "end_message_id", nullable = false)
    private Long endMessageId;

    @CreationTimestamp
    @Column(name = "requested_at", nullable = false, updatable = false)
    private LocalDateTime requestedAt;

    @Column(name = "responded_at")
    private LocalDateTime respondedAt;

    private PublicRequestEntity(
            PersonaChat personaChat,
            PublicChatEntity publicChat,
            UserEntity requester,
            UserEntity approver,
            PublicRequestScopeType scopeType,
            boolean isAnonymous,
            Long startMessageId,
            Long endMessageId
    ) {
        this.personaChat = Objects.requireNonNull(personaChat, "personaChat은 필수입니다.");
        this.publicChat = Objects.requireNonNull(publicChat, "publicChat은 필수입니다.");
        this.requester = Objects.requireNonNull(requester, "requester는 필수입니다.");
        this.approver = Objects.requireNonNull(approver, "approver는 필수입니다.");
        this.scopeType = Objects.requireNonNull(scopeType, "scopeType은 필수입니다.");
        validateMessageRange(startMessageId, endMessageId);
        this.isAnonymous = isAnonymous;
        this.startMessageId = startMessageId;
        this.endMessageId = endMessageId;
        this.status = PublicRequestStatus.PENDING;
    }

    public static PublicRequestEntity create(
            PersonaChat personaChat,
            PublicChatEntity publicChat,
            UserEntity requester,
            UserEntity approver,
            PublicRequestScopeType scopeType,
            boolean isAnonymous,
            Long startMessageId,
            Long endMessageId
    ) {
        return new PublicRequestEntity(
                personaChat,
                publicChat,
                requester,
                approver,
                scopeType,
                isAnonymous,
                startMessageId,
                endMessageId
        );
    }

    public void approve() {
        respond(PublicRequestStatus.APPROVED);
    }

    public void reject() {
        respond(PublicRequestStatus.REJECTED);
    }

    /**
     * 거절된 요청의 이력은 남기고 공개 후보와 메시지만 삭제할 수 있도록 연결을 끊는다.
     */
    public PublicChatEntity detachRejectedPublicChat() {
        if (status != PublicRequestStatus.REJECTED) {
            throw new IllegalStateException("거절된 공개 요청만 공개 대화 연결을 해제할 수 있습니다.");
        }
        PublicChatEntity detached = Objects.requireNonNull(
                publicChat,
                "거절할 공개 대화가 존재하지 않습니다."
        );
        this.publicChat = null;
        return detached;
    }

    private void respond(PublicRequestStatus responseStatus) {
        if (status != PublicRequestStatus.PENDING) {
            throw new PublicRequestException(PublicRequestErrorCode.ALREADY_RESPONED_REQUEST);
        }

        if (!this.approver.getUserId().equals(
                Objects.requireNonNull(approver, "approver는 필수입니다.").getUserId()
        )) {
            throw new PublicRequestException(PublicRequestErrorCode.INVALID_APPROVER);
        }
        this.status = responseStatus;
        this.respondedAt = LocalDateTime.now();
    }

    private static void validateMessageRange(Long startMessageId, Long endMessageId) {
        if (startMessageId == null || startMessageId <= 0) {
//            throw new IllegalArgumentException("startMessageId는 양수여야 합니다.");
            throw new PublicRequestException(PublicRequestErrorCode.INVALID_MESSAGE_RANGE);
        }

        if (endMessageId == null || endMessageId <= 0) {
//            throw new IllegalArgumentException("endMessageId는 양수여야 합니다.");
            throw new PublicRequestException(PublicRequestErrorCode.INVALID_MESSAGE_RANGE);
        }

        if (startMessageId > endMessageId) {
//            throw new IllegalArgumentException("startMessageId는 endMessageId보다 클 수 없습니다.");
            throw new PublicRequestException(PublicRequestErrorCode.INVALID_MESSAGE_RANGE);
        }
    }
}
