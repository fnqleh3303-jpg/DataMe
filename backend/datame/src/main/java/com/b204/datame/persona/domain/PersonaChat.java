package com.b204.datame.persona.domain;

import com.b204.datame.public_request.domain.PublicRequestEntity;
import com.b204.datame.user.domain.UserEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 방문자가 프로필 주인의 페르소나와 나누는 대화 한 건을 보관한다.
 *
 * <p>메시지 본문은 Redis에 쌓고 이 엔티티는 대화의 참여자와 관계 정보만 MySQL에 남긴다.
 * 공개 요청(PUBLIC-003)이 personaChatId를 참조하므로 대화 자체는 영속해야 한다.</p>
 *
 * <p>주인이 공개한 관계 ID 목록은 여기에 저장하지 않는다. 공개 설정은 대화 도중에도 바뀔 수
 * 있어서, AI를 호출하는 시점에 {@code profile_share_setting}을 다시 읽어야 변경이 즉시
 * 반영된다.</p>
 */
@Entity
@Table(
        name = "persona_chat",
        indexes = {
                // 내가 보낸 대화 목록(PERSONA-004) 조회 경로다.
                @Index(name = "idx_persona_chat_visitor", columnList = "visitor_id, persona_chat_id"),
                // 내가 받은 대화 목록(PERSONA-003) 조회 경로다.
                @Index(name = "idx_persona_chat_owner", columnList = "owner_id, persona_chat_id")
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PersonaChat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "persona_chat_id")
    private Long personaChatId;

    /** 페르소나 주인. AI가 이 사용자의 프로필과 말투로 답한다. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private UserEntity owner;

    /** 대화를 시작한 방문자. 주인과 반드시 다른 사용자다. */
    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "visitor_id", nullable = true)
    private UserEntity visitor;

    @OneToMany(
            mappedBy = "personaChat",
            cascade = CascadeType.REMOVE,
            orphanRemoval = true
    )
    private List<PublicRequestEntity> publicRequests = new ArrayList<>();

    /**
     * 방문자가 입력한 관계 설명 원문이다.
     *
     * <p>relation_type 고정 코드로 매핑하지 않고 자연어를 그대로 보관한다. AI 요청의
     * {@code relation.relationName}으로 전달되며, 프롬프트에서 데이터로 격리된다.
     * AI 계약이 100자로 제한하므로 같은 길이를 쓴다.</p>
     */
    @Column(name = "relation_name", nullable = false, length = 100)
    private String relationName;

    /** 프리셋(PERSONA-001)에서 고른 관계가 아니라 방문자가 직접 입력한 자연어인지 나타낸다. */
    @Column(name = "is_custom", nullable = false)
    private boolean isCustom;

    /** 방문자가 익명으로 대화할지 여부다. 공개 요청 시 방문자 표기를 가릴 때 함께 쓰인다. */
    @Column(name = "is_anonymous", nullable = false)
    private boolean isAnonymous;

    /** 대화 목록에 표시할 제목이다. 관계 설명을 바탕으로 만들므로 원문보다 길 수 있다. */
    @Column(name = "title", nullable = false, length = 120)
    private String title;

    /** 방문자가 익명으로 대화할지 여부다. 공개 요청 시 방문자 표기를 가릴 때 함께 쓰인다. */
    @Column(name = "is_owner_visible", nullable = false)
    private boolean isOwnerVisible;

    /** 방문자가 익명으로 대화할지 여부다. 공개 요청 시 방문자 표기를 가릴 때 함께 쓰인다. */
    @Column(name = "is_visitor_visible", nullable = false)
    private boolean isVisitorVisible;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    private PersonaChat(
            UserEntity owner,
            UserEntity visitor,
            String relationName,
            boolean isCustom,
            boolean isAnonymous,
            String title,
            boolean isOwnerVisible,
            boolean isVisitorVisible
    ) {
        this.owner = owner;
        this.visitor = visitor;
        this.relationName = relationName;
        this.isCustom = isCustom;
        this.isAnonymous = isAnonymous;
        this.title = title;
        this.isOwnerVisible = isOwnerVisible;
        this.isVisitorVisible = isVisitorVisible;
    }

    /**
     * 검증과 정규화를 마친 값으로 새 대화를 만든다.
     *
     * <p>관계 설명 정규화와 제목 생성 규칙은 서비스가 담당한다. 이 팩토리는 이미 확정된 값만 받는다.</p>
     */
    public static PersonaChat create(
            UserEntity owner,
            UserEntity visitor,
            String relationName,
            boolean isCustom,
            boolean isAnonymous,
            String title,
            boolean isOwnerVisible,
            boolean isVisitorVisible
    ) {
        return new PersonaChat(owner, visitor, relationName, isCustom, isAnonymous, title, isOwnerVisible, isVisitorVisible);
    }

    /** 지연 로딩 프록시를 초기화하지 않고 주인의 식별자만 얻는다. */
    public Long getOwnerId() {
        return owner.getUserId();
    }

    /** 지연 로딩 프록시를 초기화하지 않고 방문자의 식별자만 얻는다. */
    public Long getVisitorId() {
        return visitor != null ? visitor.getUserId() : null;
    }

    public void setVisitorVisible() {
        this.isVisitorVisible = true;
    }
    public void setVisitorInvisible() {
        this.isVisitorVisible = false;
    }
    public void setOwnerVisible() {
        this.isOwnerVisible = true;
    }
    public void setOwnerInvisible() {
        this.isOwnerVisible = false;
    }
}
