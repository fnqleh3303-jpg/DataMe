package com.b204.datame.persona.service;

import com.b204.datame.persona.ai.PersonaAiChatClient;
import com.b204.datame.persona.ai.PersonaAiChatProperties;
import com.b204.datame.persona.ai.PersonaAiStreamException;
import com.b204.datame.persona.domain.PersonaChat;
import com.b204.datame.persona.domain.PersonaChatMessage;
import com.b204.datame.persona.domain.PersonaMessageReservation;
import com.b204.datame.persona.dto.res.PersonaMessageAcceptedResponse;
import com.b204.datame.persona.exception.PersonaErrorCode;
import com.b204.datame.persona.exception.PersonaException;
import com.b204.datame.persona.messaging.PersonaAiChatRequest;
import com.b204.datame.persona.messaging.PersonaHistoryMessage;
import com.b204.datame.persona.messaging.PersonaSnapshot;
import com.b204.datame.persona.repository.PersonaChatRedisRepository;
import com.b204.datame.persona.repository.PersonaChatRepository;
import com.b204.datame.persona.sse.PersonaChatStreamHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.RejectedExecutionException;

/**
 * PERSONA-006의 애플리케이션 흐름을 조율한다.
 *
 * <p>0804 채팅 아키텍쳐 문서의 친구 AI 채팅 프로세스 25~39번에 해당한다. 재검증 → ownerId 확정 →
 * 방문자 메시지 저장 → 이력 조회 → 주인 프로필 조회 → 컨텍스트 조립 → FastAPI 호출 → SSE 중계
 * 순서다.</p>
 *
 * <p>메시지를 저장하기 전에 실패하면 아직 응답이 시작되지 않았으므로 일반 HTTP 오류가 되고,
 * 저장 뒤에 실패하면 이미 열린 스트림의 error 이벤트로 전달된다. 이 경계가 이 클래스의 구조를
 * 결정한다.</p>
 *
 * <p>트랜잭션을 걸지 않는다. MySQL 조회는 각 협력자가 자기 트랜잭션 안에서 끝내고, 이 메서드는
 * 3분까지 이어질 수 있는 스트리밍을 DB 트랜잭션 밖에서 수행한다.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PersonaChatMessageService {

    private static final int MAX_QUESTION_LENGTH = 2_000;
    private static final int MAX_HISTORY_SIZE = 10;

    // 토큰보다 먼저 보내는 첫 이벤트다. 저장된 방문자 메시지 ID를 FE가 이 이벤트로 받는다.
    private static final String EVENT_ACCEPTED = "accepted";
    private static final String INTERNAL_ERROR_CODE = "INTERNAL_ERROR";

    private final PersonaChatRepository personaChatRepository;
    private final PersonaChatRedisRepository chatRedisRepository;
    private final PersonaAccessValidator accessValidator;
    private final PersonaPublicRelationProvider publicRelationProvider;
    private final PersonaSnapshotFactory snapshotFactory;
    private final PersonaAiChatClient aiChatClient;
    private final PersonaAiChatProperties aiChatProperties;
    // 필드 이름이 PersonaSseConfig의 빈 이름과 같아야 나와의 AI 풀과 구분된다.
    private final ThreadPoolTaskExecutor personaStreamExecutor;

    /**
     * 방문자 질문을 저장하고 친구 AI 답변을 SSE로 중계한다.
     *
     * <p>공개 설정을 매번 다시 읽는다. 대화를 만든 뒤 주인이 공개를 껐다면 여기서 403으로 막힌다.
     * 대화 행은 지우지 않으므로 주인이 다시 공개하면 같은 대화로 이어서 대화할 수 있다.</p>
     */
    public SseEmitter sendMessage(
            long visitorId,
            long personaChatId,
            String rawIdempotencyKey,
            String rawQuestion
    ) {
        // DB와 Redis를 읽기 전에 형식을 확정한다. 형식이 틀린 요청이 조회 비용을 쓰지 않는다.
        requirePositiveChatId(personaChatId);
        String question = normalizeQuestion(rawQuestion);
        String idempotencyKey = normalizeIdempotencyKey(rawIdempotencyKey);

        PersonaMessageAcceptedResponse accepted;
        PersonaAiChatRequest aiRequest;
        // 존재 여부와 소유권을 구분하지 않아 다른 사용자의 대화 ID 탐색을 막는다.
        PersonaChat personaChat = personaChatRepository
                .findOwnedByVisitor(personaChatId, visitorId)
                .orElseThrow(() -> new PersonaException(PersonaErrorCode.CHAT_NOT_FOUND));
        try {
            // 클라이언트가 보낸 값이 아니라 저장된 대화에서 주인을 확정한다.
            Long ownerId = personaChat.getOwnerId();

            // 주인이 탈퇴했는지 확인한다. 차단 기능이 들어오면 이 검증기 안에 함께 들어간다.
            accessValidator.validateAndLoadOwner(ownerId, visitorId);

            // 공개 설정이 대화 도중 바뀔 수 있어 저장하지 않고 매번 다시 읽는다.
            List<Long> relationIds = publicRelationProvider.findPublicRelationIds(ownerId);
            PersonaSnapshot persona = snapshotFactory.create(ownerId);

            // 반드시 현재 방문자 메시지를 저장하기 전에 조회해 AI 입력의 시간 순서를 보존한다.
            // 저장 뒤에 읽으면 같은 질문이 history와 question에 중복된다.
            List<PersonaHistoryMessage> history = chatRedisRepository
                    .findRecentMessages(personaChatId, MAX_HISTORY_SIZE)
                    .stream()
                    .map(PersonaHistoryMessage::from)
                    .toList();

            long userMessageId = chatRedisRepository.nextMessageId();
            long now = Instant.now().toEpochMilli();
            PersonaChatMessage userMessage = PersonaChatMessage.user(
                    userMessageId,
                    personaChatId,
                    question,
                    now
            );

            // 메시지 저장과 응답 생성 임대를 한 번에 처리한다.
            PersonaMessageReservation reservation = chatRedisRepository.acceptUserMessage(
                    userMessage,
                    visitorId,
                    idempotencyKey
            );
            requireAccepted(reservation);
            // 주인에게 해당 대화방이 보이도록 한다.
            personaChat.setOwnerVisible();

            accepted = new PersonaMessageAcceptedResponse(personaChatId, userMessageId);
            aiRequest = new PersonaAiChatRequest(
                    userMessageId,
                    personaChatId,
                    ownerId,
                    relationIds,
                    question,
                    new PersonaAiChatRequest.Relation(
                            personaChat.getRelationName(),
                            personaChat.isCustom()
                    ),
                    resolveVisitor(personaChat),
                    persona,
                    history
            );
        } catch (DataAccessException exception) {
            // Redis와 MySQL의 일시 장애를 FE가 재시도 가능한 503 계약으로 통일한다.
            throw new PersonaException(PersonaErrorCode.STORE_UNAVAILABLE, exception);
        } catch (IllegalStateException exception) {
            // Redis 키 자료형 손상처럼 서버 내부 확인이 필요한 상태다.
            throw new PersonaException(PersonaErrorCode.INVALID_STORE_STATE, exception);
        }

        return startStream(personaChat, accepted.userMessageId(), accepted, aiRequest);
    }

    /**
     * AI에 전달할 방문자 표기를 정한다.
     *
     * <p>익명이면 이름을 싣지 않는다. 실명 대화면 방문자 닉네임을 쓴다. 닉네임 컬럼이 40자이고
     * 계약의 상한도 40자라 자를 필요가 없다.</p>
     */
    private PersonaAiChatRequest.Visitor resolveVisitor(PersonaChat personaChat) {
        if (personaChat.isAnonymous()) {
            return PersonaAiChatRequest.Visitor.anonymous();
        }
        return personaChat.getVisitor() != null
                ? PersonaAiChatRequest.Visitor.named(personaChat.getVisitor().getNickname())
                : PersonaAiChatRequest.Visitor.anonymous();
    }

    /** 접수 결과가 CREATED가 아니면 스트림을 열지 않고 HTTP 오류로 끝낸다. */
    private void requireAccepted(PersonaMessageReservation reservation) {
        switch (reservation.status()) {
            case CREATED -> {
            }
            case REPLAY -> throw new PersonaException(PersonaErrorCode.MESSAGE_ALREADY_ACCEPTED);
            case BUSY -> throw new PersonaException(PersonaErrorCode.GENERATION_IN_PROGRESS);
        }
    }

    /**
     * SSE 연결을 열고 FastAPI 스트림 소비를 전용 스레드에 넘긴다.
     *
     * <p>요청 스레드는 여기서 반납된다. 방문자가 화면을 떠나도 넘겨받은 스레드가 done까지 소비해
     * 답변을 저장한다. 그래서 emitter의 완료·만료 콜백에 정리할 일이 없다.</p>
     */
    private SseEmitter startStream(
            PersonaChat personaChat,
            long userMessageId,
            PersonaMessageAcceptedResponse acceptedPayload,
            PersonaAiChatRequest aiRequest
    ) {
        SseEmitter emitter = new SseEmitter(aiChatProperties.streamTimeout().toMillis());
        PersonaChatStreamHandler handler = new PersonaChatStreamHandler(
                emitter,
                personaChat.getPersonaChatId(),
                userMessageId,
                chatRedisRepository
        );

        // 토큰보다 반드시 먼저 나가야 하므로 작업을 넘기기 전에 보낸다.
        sendAccepted(emitter, acceptedPayload);

        try {
            personaStreamExecutor.execute(() -> consume(handler, aiRequest));
        } catch (RejectedExecutionException exception) {
            // 동시 생성 상한을 넘었다. 이미 응답이 시작됐으므로 error 이벤트로 알린다.
            log.warn("동시 생성 상한을 초과했다. userMessageId={}", userMessageId, exception);
            handler.fail(
                    PersonaErrorCode.AI_BUSY.name(),
                    PersonaErrorCode.AI_BUSY.getMessage()
            );
        }
        personaChat.setVisitorVisible();

        return emitter;
    }

    private void sendAccepted(SseEmitter emitter, PersonaMessageAcceptedResponse payload) {
        try {
            emitter.send(SseEmitter.event().name(EVENT_ACCEPTED).data(payload));
        } catch (IOException | IllegalStateException exception) {
            // 첫 이벤트부터 끊긴 경우다. 생성은 그대로 진행되고 답변은 저장된다.
            log.debug("accepted 이벤트를 보내지 못했다.", exception);
        }
    }

    private void consume(PersonaChatStreamHandler handler, PersonaAiChatRequest aiRequest) {
        try {
            aiChatClient.streamAnswer(aiRequest, handler);
        } catch (PersonaAiStreamException exception) {
            handler.fail(exception.getErrorCode(), exception.getMessage());
        } catch (RuntimeException exception) {
            log.error(
                    "친구 AI 답변 중계에서 예기치 못한 오류가 발생했다. userMessageId={}",
                    aiRequest.userMessageId(),
                    exception
            );
            handler.fail(INTERNAL_ERROR_CODE, "답변 생성 중 오류가 발생했습니다.");
        }
    }

    private String normalizeQuestion(String rawQuestion) {
        if (rawQuestion == null || rawQuestion.isBlank()) {
            throw new PersonaException(PersonaErrorCode.INVALID_QUESTION);
        }
        String question = rawQuestion.strip();
        // 이모지처럼 두 칸을 차지하는 문자를 한 글자로 세어 사용자가 센 길이와 맞춘다.
        if (question.codePointCount(0, question.length()) > MAX_QUESTION_LENGTH) {
            throw new PersonaException(PersonaErrorCode.INVALID_QUESTION);
        }
        return question;
    }

    /**
     * Idempotency-Key를 표준 UUID 문자열로 확정한다.
     *
     * <p>같은 방문자의 재요청을 구분하는 유일한 근거이므로 형식을 엄격히 본다. 형식이 느슨하면
     * 대소문자나 축약형이 다른 같은 값이 서로 다른 키가 되어 중복 저장을 막지 못한다.</p>
     */
    private String normalizeIdempotencyKey(String rawKey) {
        if (rawKey == null || rawKey.isBlank()) {
            throw new PersonaException(PersonaErrorCode.INVALID_IDEMPOTENCY_KEY);
        }

        String value = rawKey.strip();
        try {
            UUID uuid = UUID.fromString(value);
            // UUID.fromString이 축약형을 허용할 수 있어 표준 36자 표현과 다시 비교한다.
            if (!uuid.toString().equals(value.toLowerCase(Locale.ROOT))) {
                throw new IllegalArgumentException("UUID가 표준 형식이 아닙니다.");
            }
            return uuid.toString();
        } catch (IllegalArgumentException exception) {
            throw new PersonaException(PersonaErrorCode.INVALID_IDEMPOTENCY_KEY);
        }
    }

    private void requirePositiveChatId(long personaChatId) {
        if (personaChatId <= 0) {
            throw new PersonaException(PersonaErrorCode.INVALID_CHAT_ID);
        }
    }
}
