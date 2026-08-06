package com.b204.datame.persona.service;

import com.b204.datame.persona.domain.PersonaChat;
import com.b204.datame.persona.domain.PersonaChatViewerRole;
import com.b204.datame.persona.dto.req.PersonaChatListType;
import com.b204.datame.persona.dto.res.PersonaChatDetailResponse;
import com.b204.datame.persona.dto.res.PersonaChatMessageResponse;
import com.b204.datame.persona.dto.res.PersonaChatPartnerResponse;
import com.b204.datame.persona.dto.res.PersonaChatSliceResponse;
import com.b204.datame.persona.dto.res.PersonaChatSummaryResponse;
import com.b204.datame.persona.exception.PersonaErrorCode;
import com.b204.datame.persona.exception.PersonaException;
import com.b204.datame.persona.repository.PersonaChatRedisRepository;
import com.b204.datame.persona.repository.PersonaChatRepository;
import com.b204.datame.user.domain.UserEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 친구 AI 대화의 목록과 상세 조회를 담당한다.
 *
 * <p>대화 메타는 MySQL {@code persona_chat}, 메시지는 Redis STREAM에 있다. 목록은 MySQL만 읽고
 * 상세에서만 두 저장소를 합친다. 목록에 미리보기를 넣으면 대화 수만큼 Redis 왕복이 붙는다.</p>
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PersonaChatQueryService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_MESSAGE_LIMIT = 200;

    /** 커서가 없는 첫 페이지의 상한이다. 자세한 이유는 리포지토리 질의 주석에 있다. */
    private static final long NO_CURSOR = Long.MAX_VALUE;

    private final PersonaChatRepository personaChatRepository;
    private final PersonaChatRedisRepository personaChatRedisRepository;

    /**
     * 내가 받았거나 보낸 대화를 최신순 한 페이지로 조회한다. PERSONA-003·004다.
     *
     * <p>{@code type}이 조회 방향을 정하고, 그에 따라 내가 이 대화들에서 어느 쪽인지가 결정된다.
     * 받은 대화면 나는 주인이고 상대가 방문자, 보낸 대화면 반대다.</p>
     *
     * @param cursor 직전 페이지의 마지막 대화 ID. 첫 페이지는 null
     */
    public PersonaChatSliceResponse getChats(
            long userId,
            PersonaChatListType type,
            Long cursor,
            int size
    ) {
        validatePage(cursor, size);

        PersonaChatViewerRole viewerRole = viewerRoleOf(type);
        long cursorExclusive = cursor == null ? NO_CURSOR : cursor;
        // 다음 페이지가 있는지 판정하려고 한 건 더 읽는다. 잘라내는 일은 응답이 맡는다.
        Pageable pageable = PageRequest.of(0, size + 1);

        try {
            List<PersonaChat> chats = switch (type) {
                case RECEIVE -> personaChatRepository.findReceivedSlice(userId, cursorExclusive, pageable);
                case SEND -> personaChatRepository.findSentSlice(userId, cursorExclusive, pageable);
            };

            List<PersonaChatSummaryResponse> items = chats.stream()
                    .map(chat -> PersonaChatSummaryResponse.of(chat, partnerOf(chat, viewerRole)))
                    .toList();
            return PersonaChatSliceResponse.of(items, size);
        } catch (DataAccessException exception) {
            throw new PersonaException(PersonaErrorCode.STORE_UNAVAILABLE, exception);
        }
    }

    /**
     * 대화 한 건의 메타와 메시지를 함께 조회한다. PERSONA-005다.
     *
     * <p>주인과 방문자가 모두 열 수 있다. 질문을 보낼 수 있는 쪽은 방문자뿐이므로 응답에
     * {@code viewerRole}을 실어 FE가 입력창 노출을 판단하게 한다.</p>
     */
    public PersonaChatDetailResponse getChat(long userId, long personaChatId, int limit) {
        validateChatId(personaChatId);
        validateMessageLimit(limit);

        try {
            PersonaChat personaChat = personaChatRepository
                    .findByParticipant(personaChatId, userId)
                    .orElseThrow(() -> new PersonaException(PersonaErrorCode.CHAT_NOT_FOUND));

            PersonaChatViewerRole viewerRole = PersonaChatViewerRole.of(personaChat, userId);

            /*
             * 진행 중인 응답을 메시지보다 먼저 읽는다. 순서를 바꾸면 두 조회 사이에 답변이 저장될 때
             * 이미 읽어둔 메시지에는 답변이 없고 임대는 이미 풀려, 질문만 덩그러니 남고 대기 표시도
             * 없는 화면이 된다. 새로고침 전까지 FE가 알아챌 방법이 없다.
             *
             * 지금 순서에서는 반대 어긋남이 생긴다. activeUserMessageId가 있는데 메시지에 그 답변이
             * 이미 들어 있는 경우다. 이때는 FE가 "그 질문 뒤에 ai 메시지가 있으면 완료"로 판정하면
             * 되므로 화면에서 복구할 수 있다.
             */
            Long activeUserMessageId = personaChatRedisRepository
                    .findActiveUserMessageId(personaChatId)
                    .orElse(null);

            List<PersonaChatMessageResponse> messages = personaChatRedisRepository
                    .findMessages(personaChatId, limit)
                    .stream()
                    .map(PersonaChatMessageResponse::from)
                    .toList();

            return PersonaChatDetailResponse.of(
                    personaChat,
                    viewerRole,
                    partnerOf(personaChat, viewerRole),
                    activeUserMessageId,
                    messages
            );
        } catch (PersonaException exception) {
            throw exception;
        } catch (DataAccessException exception) {
            // Redis나 MySQL 연결 실패처럼 잠시 후 재시도할 수 있는 장애다.
            throw new PersonaException(PersonaErrorCode.STORE_UNAVAILABLE, exception);
        } catch (IllegalArgumentException | IllegalStateException exception) {
            // STREAM 자료형 손상, 필수 필드 누락, 참여자 판정 실패처럼 서버가 확인해야 하는 상태다.
            throw new PersonaException(PersonaErrorCode.INVALID_STORE_STATE, exception);
        }
    }

    /**
     * 조회 방향을 내가 그 대화들에서 갖는 위치로 바꾼다.
     *
     * <p>목록과 상세가 같은 규칙으로 상대방을 고르게 하려는 변환이다. 이게 없으면 목록은 {@code type}
     * 으로, 상세는 {@code viewerRole}로 분기해 마스킹 규칙이 두 벌이 된다.</p>
     */
    private PersonaChatViewerRole viewerRoleOf(PersonaChatListType type) {
        return switch (type) {
            case RECEIVE -> PersonaChatViewerRole.OWNER;
            case SEND -> PersonaChatViewerRole.VISITOR;
        };
    }

    /**
     * 조회자의 반대편을 응답 형태로 만든다.
     *
     * <p>익명은 방문자에게만 적용된다. 주인은 방문자가 프로필을 보고 직접 고른 상대라 가릴 대상이
     * 아니다. 따라서 내가 주인일 때만 마스킹을 검사한다.</p>
     *
     * <p>여기서 읽는 연관은 질의에서 fetch join 해 둔 쪽이다. 반대쪽을 읽으면 목록에서 대화 수만큼
     * 추가 질의가 나간다.</p>
     */
    private PersonaChatPartnerResponse partnerOf(
            PersonaChat personaChat,
            PersonaChatViewerRole viewerRole
    ) {
        if (viewerRole == PersonaChatViewerRole.VISITOR) {
            return PersonaChatPartnerResponse.of(personaChat.getOwner());
        }
        UserEntity visitor = personaChat.getVisitor();
    
        // 익명 여부를 먼저 검사
        if(visitor == null)
            return PersonaChatPartnerResponse.deletedUser();
        if (personaChat.isAnonymous()) {
            return PersonaChatPartnerResponse.anonymous();
        }
        return PersonaChatPartnerResponse.of(visitor);
    }

    private void validatePage(Long cursor, int size) {
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new PersonaException(PersonaErrorCode.INVALID_PAGINATION);
        }
        // 커서는 직전 페이지에서 받은 대화 ID다. 없을 수는 있어도 0 이하일 수는 없다.
        if (cursor != null && cursor <= 0) {
            throw new PersonaException(PersonaErrorCode.INVALID_PAGINATION);
        }
    }

    private void validateMessageLimit(int limit) {
        if (limit < 1 || limit > MAX_MESSAGE_LIMIT) {
            throw new PersonaException(PersonaErrorCode.INVALID_PAGINATION);
        }
    }

    private void validateChatId(long personaChatId) {
        if (personaChatId <= 0) {
            throw new PersonaException(PersonaErrorCode.INVALID_CHAT_ID);
        }
    }

    @Transactional
    public void leftChat(Long userId, long personaChatId) {
        PersonaChat personaChat = personaChatRepository.findByParticipant(personaChatId, userId)
                .orElseThrow(() -> new PersonaException(PersonaErrorCode.CHAT_NOT_FOUND));
        if(personaChat.getOwnerId().equals(userId))
            personaChat.setOwnerInvisible();
        else if(personaChat.getVisitorId() != null
                ? personaChat.getVisitorId().equals(userId)
                : false)
            personaChat.setVisitorInvisible();
        else
            throw new PersonaException(PersonaErrorCode.CHAT_NOT_FOUND);
    }
}
