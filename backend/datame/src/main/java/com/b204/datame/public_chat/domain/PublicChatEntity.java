package com.b204.datame.public_chat.domain;

import com.b204.datame.persona.domain.PersonaMessageRole;
import com.b204.datame.public_request.domain.PublicRequestEntity;
import com.b204.datame.user.domain.UserEntity;
import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

@Entity
@Table(
        name = "public_chat",
        indexes = @Index(
                name = "idx_public_chat_owner_status",
                columnList = "persona_owner_id, status, public_chat_id"
        )
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PublicChatEntity {

    private static final int MAX_RELATION_NAME_LENGTH = 100;
    private static final int MAX_TITLE_LENGTH = 40;
    private static final int MAX_SUMMARY_LENGTH = 120;
    private static final int MAX_VISITOR_NAME_LENGTH = 40;
    private static final int MAX_VISITOR_NICKNAME_LENGTH = 40;
    private static final String ANONYMOUS_VISITOR_NAME = "누군가";
    private static final String ANONYMOUS_VISITOR_NICKNAME = "익명";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "public_chat_id")
    private Long publicChatId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "persona_owner_id", nullable = false)
    private UserEntity personaOwner;

    /** 공개 요청 당시의 관계 이름을 보존한다. */
    @Column(name = "relation_name", nullable = false, length = MAX_RELATION_NAME_LENGTH)
    private String relationName;

    /** 공개 요청 당시 방문자의 표시 이름 스냅샷이다. */
    @Column(name = "visitor_name", nullable = false, length = MAX_VISITOR_NAME_LENGTH)
    private String visitorName;

    /** 공개 요청 당시 방문자의 표시 닉네임 스냅샷이다. */
    @Column(name = "visitor_nickname", nullable = false, length = MAX_VISITOR_NICKNAME_LENGTH)
    private String visitorNickname;

    /** 공개 요청 당시 방문자 익명 여부를 보존한다. */
    @Column(name = "is_anonymous", nullable = false)
    private boolean isAnonymous;

    /** AI 제목·요약 생성에 성공하기 전에는 없고, 공개 승인 전환과 동시에 채워진다. */
    @Column(name = "title", length = MAX_TITLE_LENGTH)
    private String title;

    /** AI 제목·요약 생성에 성공하기 전에는 없고, 공개 승인 전환과 동시에 채워진다. */
    @Column(name = "summary", length = MAX_SUMMARY_LENGTH)
    private String summary;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private PublicChatStatus status;

    @Column(name = "summary_started_at")
    private LocalDateTime summaryStartedAt;

    @Column(name = "summary_processed_at")
    private LocalDateTime summaryProcessedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "summary_error_code", length = 50)
    private PublicChatSummaryFailureCode summaryErrorCode;

    /** 이 공개 대화가 삭제되면 요청 시 복사한 메시지도 함께 삭제된다. */
    @OneToMany(
            mappedBy = "publicChat",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    @OrderBy("sequence ASC")
    private final List<PublicChatMessageEntity> messages = new ArrayList<>();

    @OneToOne(
            mappedBy = "publicChat",
            cascade = CascadeType.REMOVE,
            orphanRemoval = true
    )
    private PublicRequestEntity publicRequest;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    private PublicChatEntity(
            UserEntity personaOwner,
            UserEntity visitor,
            String relationName,
            boolean isAnonymous
    ) {
        this.personaOwner = Objects.requireNonNull(personaOwner, "personaOwner는 필수입니다.");
        UserEntity requiredVisitor = Objects.requireNonNull(visitor, "visitor는 필수입니다.");
        this.relationName = requireText(
                relationName,
                MAX_RELATION_NAME_LENGTH,
                "relationName"
        );
        this.isAnonymous = isAnonymous;
        this.visitorName = isAnonymous
                ? ANONYMOUS_VISITOR_NAME
                : requireText(requiredVisitor.getName(), MAX_VISITOR_NAME_LENGTH, "visitorName");
        this.visitorNickname = isAnonymous
                ? ANONYMOUS_VISITOR_NICKNAME
                : requireText(
                        requiredVisitor.getNickname(),
                        MAX_VISITOR_NICKNAME_LENGTH,
                        "visitorNickname"
                );
        this.status = PublicChatStatus.PENDING;
    }

    /** PublicRequest 생성 시 함께 만들 승인 대기 상태의 공개 대화다. */
    public static PublicChatEntity pending(
            UserEntity personaOwner,
            UserEntity visitor,
            String relationName,
            boolean isAnonymous
    ) {
        return new PublicChatEntity(personaOwner, visitor, relationName, isAnonymous);
    }

    /**
     * 요청 범위에서 복사한 메시지를 원본 순서대로 추가한다.
     * sequence는 공개 대화 내부에서 0부터 빠짐없이 증가한다.
     */
    public PublicChatMessageEntity addMessage(
            long sourceMessageId,
            int sequence,
            PersonaMessageRole role,
            String content,
            long originalCreatedAt
    ) {
        if (status != PublicChatStatus.PENDING) {
            throw new IllegalStateException("승인 대기 중인 공개 대화에만 메시지를 추가할 수 있습니다.");
        }
        if (sequence != messages.size()) {
            throw new IllegalArgumentException("sequence는 0부터 빠짐없이 증가해야 합니다.");
        }

        PublicChatMessageEntity message = PublicChatMessageEntity.create(
                this,
                sourceMessageId,
                sequence,
                role,
                content,
                originalCreatedAt
        );
        messages.add(message);
        return message;
    }

    /** 사람의 공개 승인이 끝난 뒤 AI 제목·요약 생성을 시작한다. */
    public void startSummaryGeneration() {
        if (status != PublicChatStatus.PENDING) {
            throw new IllegalStateException("승인 대기 중인 공개 대화만 요약 생성을 시작할 수 있습니다.");
        }
        if (messages.isEmpty()) {
            throw new IllegalStateException("메시지가 없는 공개 대화는 요약을 생성할 수 없습니다.");
        }

        this.status = PublicChatStatus.PROCESSING;
        this.summaryStartedAt = LocalDateTime.now();
        this.summaryProcessedAt = null;
        this.summaryErrorCode = null;
    }

    /** AI 제목과 요약을 확정하고 공개 조회가 가능한 상태로 전환한다. */
    public void approve(String title, String summary) {
        if (status != PublicChatStatus.PROCESSING) {
            throw new IllegalStateException("요약 생성 중인 공개 대화만 승인할 수 있습니다.");
        }

        String validatedTitle = requireGeneratedText(title, MAX_TITLE_LENGTH, "title");
        String validatedSummary = requireGeneratedText(summary, MAX_SUMMARY_LENGTH, "summary");

        this.title = validatedTitle;
        this.summary = validatedSummary;
        this.status = PublicChatStatus.APPROVED;
        this.summaryProcessedAt = LocalDateTime.now();
        this.summaryErrorCode = null;
    }

    /** AI 호출 또는 응답 검증이 최종 실패했음을 기록한다. */
    public void failSummaryGeneration(PublicChatSummaryFailureCode errorCode) {
        if (status != PublicChatStatus.PROCESSING) {
            throw new IllegalStateException("요약 생성 중인 공개 대화만 실패 처리할 수 있습니다.");
        }

        PublicChatSummaryFailureCode validatedErrorCode =
                Objects.requireNonNull(errorCode, "errorCode는 필수입니다.");

        this.status = PublicChatStatus.FAILED;
        this.summaryProcessedAt = LocalDateTime.now();
        this.summaryErrorCode = validatedErrorCode;
    }

    /** 연관관계는 엔티티 내부에서만 변경되도록 읽기 전용으로 노출한다. */
    public List<PublicChatMessageEntity> getMessages() {
        return Collections.unmodifiableList(messages);
    }

    public Long getPersonaOwnerId() {
        return personaOwner.getUserId();
    }

    private static String requireText(String value, int maxLength, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + "은 필수입니다.");
        }

        String normalized = value.strip();
        if (normalized.codePointCount(0, normalized.length()) > maxLength) {
            throw new IllegalArgumentException(field + "은 " + maxLength + "자를 초과할 수 없습니다.");
        }
        return normalized;
    }

    private static String requireGeneratedText(String value, int maxLength, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + "은 필수입니다.");
        }
        if (value.codePointCount(0, value.length()) > maxLength) {
            throw new IllegalArgumentException(field + "은 " + maxLength + "자를 초과할 수 없습니다.");
        }
        return value;
    }
}
