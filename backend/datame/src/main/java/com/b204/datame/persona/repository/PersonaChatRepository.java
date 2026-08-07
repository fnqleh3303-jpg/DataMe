package com.b204.datame.persona.repository;

import com.b204.datame.persona.domain.PersonaChat;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * 친구 AI 대화의 MySQL 접근 경계다.
 *
 * <p>대화 생성(PERSONA-002)은 저장만 필요하므로 상속받은 {@code save}를 그대로 쓴다.</p>
 *
 * <p>목록 질의는 {@code persona_chat_id} 내림차순 커서 방식이다. 이 컬럼이 AUTO_INCREMENT라
 * 생성 순서와 일치하므로 별도 정렬 컬럼이 필요 없고, 이미 만들어 둔
 * {@code (owner_id, persona_chat_id)}와 {@code (visitor_id, persona_chat_id)} 인덱스를 그대로 탄다.</p>
 *
 * <p>상대방을 함께 가져오는 방향이 목록마다 다르다. 내가 받은 대화의 상대는 방문자이고 내가 보낸
 * 대화의 상대는 주인이라, 필요한 쪽만 fetch join 해서 쓰지 않는 연관을 읽지 않는다. 세 질의 모두
 * 연관이 {@code ToOne}뿐이라 LIMIT이 SQL에서 적용된다. 컬렉션을 fetch join 했다면 Hibernate가
 * 전체를 읽어 메모리에서 잘랐을 것이다.</p>
 */
public interface PersonaChatRepository extends JpaRepository<PersonaChat, Long> {

    /**
     * 방문자가 시작한 대화를 읽는다. PERSONA-006이 소유권 확인과 ownerId 확정을 이 한 번의 조회로 끝낸다.
     *
     * <p>방문자를 함께 가져온다. 익명이 아닌 대화는 AI 요청의 {@code visitor.displayName}에 방문자
     * 닉네임을 실어야 하는데, 지연 로딩으로 두면 트랜잭션 밖에서 읽다가 실패한다. 주인은 함께
     * 가져오지 않는다. {@code PersonaChat.getOwnerId()}가 프록시를 초기화하지 않고 식별자만 읽어
     * 프로필 조회에 필요한 값을 얻기 때문이다.</p>
     *
     * <p>결과가 비어 있는 두 경우(대화 없음, 남의 대화)를 구분하지 않는다. 호출하는 쪽이 같은
     * 404로 묶어 대화 ID 탐색을 막는다.</p>
     */
    @Query("""
            select personaChat
            from PersonaChat personaChat
            left join fetch personaChat.visitor visitor
            where personaChat.personaChatId = :personaChatId
              and visitor.userId = :visitorId
            """)
    Optional<PersonaChat> findOwnedByVisitor(
            @Param("personaChatId") Long personaChatId,
            @Param("visitorId") Long visitorId
    );

    /**
     * 내가 주인인 대화를 최신순으로 읽는다. PERSONA-003이 쓴다.
     *
     * <p>상대는 방문자이므로 방문자와 그 프로필 이미지를 함께 가져온다. 이미지를 등록하지 않은
     * 사용자가 있어 outer join이어야 하고, 지연 로딩으로 두면 대화 수만큼 이미지 질의가 더 나간다.</p>
     *
     * <p>주인은 fetch 하지 않는다. 조회한 본인이므로 응답에 실을 일이 없다.</p>
     *
     * <p>{@code cursorExclusive}는 "이 ID보다 작은 것"이라는 상한이다. 첫 페이지는 호출하는 쪽이
     * {@code Long.MAX_VALUE}를 넘긴다. {@code :cursor is null or ...} 형태로 분기하면 옵티마이저가
     * 인덱스 범위 스캔 대신 전체 스캔을 고를 수 있어 상한 값으로 통일했다.</p>
     *
     * @param pageable 다음 페이지 유무를 판정하려고 한 건 더 읽는다. 정렬은 질의가 갖고 있으므로 비운다
     */
    @Query("""
            select personaChat
            from PersonaChat personaChat
            left join fetch personaChat.visitor visitor
            left join fetch visitor.userImageEntity
            where personaChat.owner.userId = :ownerId
              and personaChat.personaChatId < :cursorExclusive
              and personaChat.isOwnerVisible = true
            order by personaChat.personaChatId desc
            """)
    List<PersonaChat> findReceivedSlice(
            @Param("ownerId") Long ownerId,
            @Param("cursorExclusive") Long cursorExclusive,
            Pageable pageable
    );

    /**
     * 내가 방문자인 대화를 최신순으로 읽는다. PERSONA-004가 쓴다.
     *
     * <p>상대는 주인이므로 {@link #findReceivedSlice}와 fetch 방향이 반대다. 커서 규칙은 같다.</p>
     */
    @Query("""
            select personaChat
            from PersonaChat personaChat
            join fetch personaChat.owner owner
            left join fetch owner.userImageEntity
            where personaChat.visitor.userId = :visitorId
              and personaChat.personaChatId < :cursorExclusive
              and personaChat.isVisitorVisible = true
            order by personaChat.personaChatId desc
            """)
    List<PersonaChat> findSentSlice(
            @Param("visitorId") Long visitorId,
            @Param("cursorExclusive") Long cursorExclusive,
            Pageable pageable
    );

    /**
     * 대화 한 건을 참여자 자격으로 읽는다. PERSONA-005가 쓴다.
     *
     * <p>{@link #findOwnedByVisitor}와 달리 주인도 통과시킨다. 상세 조회는 양쪽이 열 수 있고
     * 질문 전송만 방문자로 제한되기 때문이다.</p>
     *
     * <p>조회자가 어느 쪽인지 질의 시점에는 모르므로 주인과 방문자를 모두 가져온다. 둘 중 하나는
     * 조회자 본인이라 응답에 쓰이지 않지만, 방향을 나눠 질의를 두 개로 늘리는 것보다 낫다.
     * 어느 쪽이든 한 건뿐이라 join 하나가 늘어나는 비용이 전부다.</p>
     *
     * <p>대화가 없는 경우와 참여자가 아닌 경우를 구분하지 않는다. 호출하는 쪽이 같은 404로 묶어
     * 남의 대화 ID를 찍어보는 것을 막는다.</p>
     */
    @Query("""
            select personaChat
            from PersonaChat personaChat
            join fetch personaChat.owner owner
            left join fetch owner.userImageEntity
            left join fetch personaChat.visitor visitor
            left join fetch visitor.userImageEntity
            where personaChat.personaChatId = :personaChatId
              and (owner.userId = :userId or visitor.userId = :userId)
            """)
    Optional<PersonaChat> findByParticipant(
            @Param("personaChatId") Long personaChatId,
            @Param("userId") Long userId
    );

    /** 회원 삭제 전에 Redis cleanup 대상으로 보존할 소유 채팅 ID를 조회한다. */
    @Query("""
            select distinct personaChat.personaChatId
            from PersonaChat personaChat
            where personaChat.owner.userId = :userId
            order by personaChat.personaChatId
            """)
    List<Long> findChatIdsByOwnerUserId(@Param("userId") Long userId);

    @Modifying
    @Query("""
            update PersonaChat personaChat
            set personaChat.visitor = null
            where personaChat.visitor.userId = :visitorId
            """)
    int clearVisitorByUserId(@Param("visitorId") Long visitorId);
}
