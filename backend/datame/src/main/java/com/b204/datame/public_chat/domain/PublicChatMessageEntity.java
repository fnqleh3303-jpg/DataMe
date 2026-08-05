package com.b204.datame.public_chat.domain;

import com.b204.datame.persona.domain.PersonaMessageRole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.Objects;

@Entity
@Table(
        name = "public_chat_message",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_public_chat_message_sequence",
                columnNames = {"public_chat_id", "message_sequence"}
        )
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PublicChatMessageEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "public_chat_message_id")
    private Long publicChatMessageId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "public_chat_id", nullable = false)
    private PublicChatEntity publicChat;

     /** 원본 PersonaChatMessage의 전역 식별자다. */
    @Column(name = "source_message_id", nullable = false, updatable = false)
    private Long sourceMessageId;

    /** 공개 대화 내부의 표시 순서다. */
    @Column(name = "message_sequence", nullable = false, updatable = false)
    private int sequence;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 10, updatable = false)
    private PersonaMessageRole role;

    /** AI 답변이 255자를 넘을 수 있으므로 TEXT로 저장한다. */
    @Column(name = "content", nullable = false, updatable = false, columnDefinition = "TEXT")
    private String content;

    /** 원본 메시지의 epoch millisecond 생성 시각이다. */
    @Column(name = "original_created_at", nullable = false, updatable = false)
    private long originalCreatedAt;

    private PublicChatMessageEntity(
            PublicChatEntity publicChat,
            long sourceMessageId,
            int sequence,
            PersonaMessageRole role,
            String content,
            long originalCreatedAt
    ) {
        this.publicChat = Objects.requireNonNull(publicChat, "publicChat은 필수입니다.");
        if (sourceMessageId <= 0) {
            throw new IllegalArgumentException("sourceMessageId는 양수여야 합니다.");
        }
        if (sequence < 0) {
            throw new IllegalArgumentException("sequence는 0 이상이어야 합니다.");
        }
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("content는 필수입니다.");
        }
        if (originalCreatedAt <= 0) {
            throw new IllegalArgumentException("originalCreatedAt은 양수여야 합니다.");
        }

        this.sourceMessageId = sourceMessageId;
        this.sequence = sequence;
        this.role = Objects.requireNonNull(role, "role은 필수입니다.");
        this.content = content;
        this.originalCreatedAt = originalCreatedAt;
    }

    static PublicChatMessageEntity create(
            PublicChatEntity publicChat,
            long sourceMessageId,
            int sequence,
            PersonaMessageRole role,
            String content,
            long originalCreatedAt
    ) {
        return new PublicChatMessageEntity(
                publicChat,
                sourceMessageId,
                sequence,
                role,
                content,
                originalCreatedAt
        );
    }
}
