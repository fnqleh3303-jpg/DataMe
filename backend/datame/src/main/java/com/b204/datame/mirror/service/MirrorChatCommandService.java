package com.b204.datame.mirror.service;

import com.b204.datame.mirror.ai.MirrorAiChatClient;
import com.b204.datame.mirror.ai.MirrorAiChatProperties;
import com.b204.datame.mirror.ai.MirrorAiStreamException;
import com.b204.datame.mirror.domain.MirrorChatMessage;
import com.b204.datame.mirror.domain.MirrorChatMeta;
import com.b204.datame.mirror.domain.MirrorGeneration;
import com.b204.datame.mirror.domain.MirrorGenerationReservation;
import com.b204.datame.mirror.domain.MirrorGenerationStatus;
import com.b204.datame.mirror.domain.MirrorMessageRole;
import com.b204.datame.mirror.dto.res.MirrorChatCreatedResponse;
import com.b204.datame.mirror.dto.res.MirrorMessageAcceptedResponse;
import com.b204.datame.mirror.exception.MirrorErrorCode;
import com.b204.datame.mirror.exception.MirrorException;
import com.b204.datame.mirror.messaging.MirrorAiChatRequest;
import com.b204.datame.mirror.messaging.MirrorGenerationHistoryMessage;
import com.b204.datame.mirror.messaging.MirrorGenerationProfileSnapshot;
import com.b204.datame.mirror.repository.MirrorChatRedisRepository;
import com.b204.datame.mirror.repository.MirrorGenerationRedisRepository;
import com.b204.datame.mirror.sse.MirrorChatStreamHandler;
import com.b204.datame.mirror.sse.MirrorSseConnectionRegistry;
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
 * MIRROR-002와 MIRROR-005의 애플리케이션 흐름을 조율한다.
 *
 * <p>Controller는 인증 사용자와 HTTP 입력만 전달하고, 이 서비스가 입력 정규화, 멱등성,
 * 소유권, 프로필·이전 대화 조립, Redis 원자 명령 결과의 HTTP 의미 변환을 담당한다.</p>
 *
 * <p>질문을 저장한 뒤 FastAPI를 직접 호출해 답변을 SSE로 중계한다. 저장 전에 실패하면 아직
 * 응답이 시작되지 않았으므로 일반 HTTP 오류가 되고, 저장 뒤에 실패하면 이미 열린 스트림의
 * error 이벤트로 전달된다.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MirrorChatCommandService {

    private static final int MAX_QUESTION_LENGTH = 2_000;
    private static final int MAX_HISTORY_SIZE = 10;
    private static final String NEW_CHAT_IDEMPOTENCY_SCOPE = "new-chat-";
    private static final String MESSAGE_IDEMPOTENCY_SCOPE = "message-";

    // 토큰보다 먼저 보내는 첫 이벤트다. 새 대화의 식별자를 FE가 이 이벤트로 받는다.
    private static final String EVENT_ACCEPTED = "accepted";
    private static final String BUSY_CODE = "AI_BUSY";
    private static final String INTERNAL_ERROR_CODE = "INTERNAL_ERROR";

    private final MirrorChatRedisRepository chatRepository;
    private final MirrorGenerationRedisRepository generationRepository;
    private final MirrorProfileSnapshotFactory profileSnapshotFactory;
    private final MirrorSseConnectionRegistry connectionRegistry;
    private final MirrorAiChatClient aiChatClient;
    private final MirrorAiChatProperties aiChatProperties;
    // 필드 이름이 MirrorSseConfig의 빈 이름과 같아야 자동 구성된 executor와 구분된다.
    private final ThreadPoolTaskExecutor mirrorStreamExecutor;

    /**
     * 새 대화와 최초 질문을 저장하고 AI 답변을 SSE로 중계한다.
     *
     * <p>Redis Lua 명령이 채팅 메타데이터, USER 메시지, 생성 상태, 멱등성 키를 한 번에 처리한다.
     * 그 뒤 accepted 이벤트로 새 대화의 식별자를 먼저 알리고 토큰을 이어서 보낸다.</p>
     */
    public SseEmitter createChat(
            long userId,
            String rawIdempotencyKey,
            String rawQuestion
    ) {
        String question = normalizeQuestion(rawQuestion);
        String idempotencyKey = normalizeIdempotencyKey(
                rawIdempotencyKey,
                NEW_CHAT_IDEMPOTENCY_SCOPE
        );

        MirrorChatCreatedResponse accepted;
        MirrorAiChatRequest aiRequest;
        try {
            // 재시도는 이미 접수된 생성에 다시 붙을 수 없다. 스트림을 이어받는 수단이 없으므로
            // FE가 대화를 다시 불러와 저장된 답변을 확인해야 한다.
            if (generationRepository.findIdempotentUserMessageId(userId, idempotencyKey).isPresent()) {
                throw new MirrorException(MirrorErrorCode.GENERATION_ALREADY_ACCEPTED);
            }

            // 프로필 조회가 실패한 요청은 Redis ID를 소비하지 않도록 ID 발급보다 먼저 수행한다.
            MirrorGenerationProfileSnapshot profile = profileSnapshotFactory.create(userId);
            long mirrorChatId = chatRepository.nextChatId();
            long userMessageId = chatRepository.nextMessageId();
            long now = Instant.now().toEpochMilli();

            MirrorChatMeta meta = MirrorChatMeta.fromFirstMessage(
                    mirrorChatId,
                    userId,
                    question,
                    now
            );
            MirrorChatMessage firstMessage = userMessage(
                    userMessageId,
                    mirrorChatId,
                    question,
                    now
            );
            MirrorGeneration generation = pendingGeneration(
                    mirrorChatId,
                    userId,
                    userMessageId,
                    now
            );

            // 저장과 작업 접수 사이에 장애가 생겨 한쪽만 남지 않도록 Repository의 Lua 경계를 사용한다.
            MirrorGenerationReservation reservation = generationRepository.acceptNewChat(
                    meta,
                    firstMessage,
                    generation,
                    idempotencyKey
            );
            requireAccepted(reservation);

            accepted = new MirrorChatCreatedResponse(mirrorChatId, meta.title(), userMessageId);
            aiRequest = new MirrorAiChatRequest(
                    userMessageId,
                    mirrorChatId,
                    userId,
                    question,
                    profile,
                    List.of()
            );
        } catch (DataAccessException exception) {
            // Redis와 MySQL의 일시 장애를 FE가 재시도 가능한 503 계약으로 통일한다.
            throw new MirrorException(MirrorErrorCode.STORE_UNAVAILABLE, exception);
        }

        return startStream(userId, accepted.mirrorChatId(), accepted.userMessageId(), accepted, aiRequest);
    }

    /**
     * 기존 대화에 질문을 저장하고 AI 답변을 SSE로 중계한다.
     *
     * <p>현재 질문은 요청 본문의 question에 별도로 들어간다. 따라서 history는 USER 메시지를
     * 저장하기 전에 읽어 같은 질문이 history와 question에 중복되지 않게 한다.</p>
     */
    public SseEmitter sendMessage(
            long userId,
            long mirrorChatId,
            String rawIdempotencyKey,
            String rawQuestion
    ) {
        requirePositiveChatId(mirrorChatId);
        String question = normalizeQuestion(rawQuestion);
        String idempotencyKey = normalizeIdempotencyKey(
                rawIdempotencyKey,
                MESSAGE_IDEMPOTENCY_SCOPE
        );

        MirrorMessageAcceptedResponse accepted;
        MirrorAiChatRequest aiRequest;
        try {
            // 존재 여부와 소유권을 구분하지 않아 다른 사용자의 대화 ID 탐색을 막는다.
            if (!chatRepository.existsOwnedBy(mirrorChatId, userId)) {
                throw new MirrorException(MirrorErrorCode.CHAT_NOT_FOUND);
            }

            // 활성 작업보다 재시도를 먼저 확인해 이미 접수된 질문을 새 생성으로 만들지 않는다.
            if (generationRepository.findIdempotentUserMessageId(userId, idempotencyKey).isPresent()) {
                throw new MirrorException(MirrorErrorCode.GENERATION_ALREADY_ACCEPTED);
            }

            // 불필요한 프로필 조회를 줄이는 선검사이며, 실제 동시성 제어는 Lua가 다시 수행한다.
            if (generationRepository.findActiveUserMessageId(mirrorChatId).isPresent()) {
                throw new MirrorException(MirrorErrorCode.GENERATION_IN_PROGRESS);
            }

            // 반드시 현재 USER 메시지를 저장하기 전에 조회해 AI 입력의 시간 순서를 보존한다.
            List<MirrorChatMessage> history = chatRepository.findRecentMessages(
                    mirrorChatId,
                    userId,
                    MAX_HISTORY_SIZE
            );
            MirrorGenerationProfileSnapshot profile = profileSnapshotFactory.create(userId);
            long userMessageId = chatRepository.nextMessageId();
            long now = Instant.now().toEpochMilli();
            MirrorChatMessage userMessage = userMessage(
                    userMessageId,
                    mirrorChatId,
                    question,
                    now
            );
            MirrorGeneration generation = pendingGeneration(
                    mirrorChatId,
                    userId,
                    userMessageId,
                    now
            );

            MirrorGenerationReservation reservation;
            try {
                // USER 메시지 저장, 읽음 시각 갱신, 생성 상태를 원자적으로 실행한다.
                reservation = generationRepository.acceptMessage(
                        userMessage,
                        generation,
                        idempotencyKey
                );
            } catch (IllegalArgumentException exception) {
                // 소유권 확인 뒤 삭제가 동시에 일어난 경우에도 외부에는 동일하게 404를 반환한다.
                if (!chatRepository.existsOwnedBy(mirrorChatId, userId)) {
                    throw new MirrorException(MirrorErrorCode.CHAT_NOT_FOUND);
                }
                throw exception;
            }
            requireAccepted(reservation);

            accepted = new MirrorMessageAcceptedResponse(userMessageId);
            aiRequest = new MirrorAiChatRequest(
                    userMessageId,
                    mirrorChatId,
                    userId,
                    question,
                    profile,
                    history.stream().map(MirrorGenerationHistoryMessage::from).toList()
            );
        } catch (DataAccessException exception) {
            // 접수 결과를 알 수 없는 경우에도 같은 Idempotency-Key로 안전하게 재시도할 수 있다.
            throw new MirrorException(MirrorErrorCode.STORE_UNAVAILABLE, exception);
        }

        return startStream(userId, mirrorChatId, accepted.userMessageId(), accepted, aiRequest);
    }

    /**
     * 사용자가 선택한 대화와 메시지를 Redis에서 즉시 삭제한다.
     * 예를 들어 사용자 7이 대화 501을 삭제하면 사용자 7의 목록, 대화 정보와 메시지가 함께 제거된다.
     * 대화 501이 없거나 다른 사용자의 대화인 경우에는 모두 같은 404를 반환한다.
     */
    public void deleteChat(long userId, long mirrorChatId) {
        requirePositiveChatId(mirrorChatId);

        try {
            // 예: 메시지 9001의 AI 답변을 생성 중이라면, 생성 처리가 삭제 사실을 확인하고 중단할 수 있도록
            // 9001의 취소 표시만 잠시 남기고 대화 501에 속한 나머지 데이터는 한 번에 삭제한다.
            generationRepository.deleteChat(mirrorChatId, userId);

            // 삭제된 대화의 SSE 연결은 서버가 먼저 끊는다. 남겨두면 취소된 생성의 토큰을
            // 기다리다 만료될 뿐이고, 클라이언트는 사라진 대화의 화면을 열어둔 채로 남는다.
            connectionRegistry.closeByChatId(mirrorChatId);
        } catch (DataAccessException exception) {
            // Redis 연결 실패처럼 잠시 후 재시도할 수 있는 장애다.
            throw new MirrorException(MirrorErrorCode.STORE_UNAVAILABLE, exception);
        } catch (IllegalArgumentException exception) {
            // 존재하지 않는 대화와 다른 사용자의 대화를 외부에서 구분할 수 없게 같은 404로 처리한다.
            throw new MirrorException(MirrorErrorCode.CHAT_NOT_FOUND, exception);
        } catch (IllegalStateException exception) {
            // Redis 키 자료형 손상이나 예상하지 못한 삭제 결과처럼 서버 내부 확인이 필요한 상태다.
            throw new MirrorException(MirrorErrorCode.INVALID_STORE_STATE, exception);
        }
    }

    /** 접수 결과가 CREATED가 아니면 스트림을 열지 않고 HTTP 오류로 끝낸다. */
    private void requireAccepted(MirrorGenerationReservation reservation) {
        switch (reservation.status()) {
            case CREATED -> {
            }
            case REPLAY -> throw new MirrorException(MirrorErrorCode.GENERATION_ALREADY_ACCEPTED);
            case BUSY -> throw new MirrorException(MirrorErrorCode.GENERATION_IN_PROGRESS);
        }
    }

    /**
     * SSE 연결을 열고 FastAPI 스트림 소비를 전용 스레드에 넘긴다.
     *
     * <p>요청 스레드는 여기서 반납된다. 사용자가 화면을 떠나도 넘겨받은 스레드가 done까지
     * 소비해 답변을 저장한다.</p>
     */
    private SseEmitter startStream(
            long userId,
            long mirrorChatId,
            long userMessageId,
            Object acceptedPayload,
            MirrorAiChatRequest aiRequest
    ) {
        SseEmitter emitter = new SseEmitter(aiChatProperties.streamTimeout().toMillis());
        connectionRegistry.register(userId, mirrorChatId, emitter);

        // 정상 종료·만료·전송 실패를 모두 해제해야 chatActive 판단이 참으로 굳지 않는다.
        emitter.onCompletion(() -> connectionRegistry.unregister(mirrorChatId, emitter));
        emitter.onTimeout(() -> connectionRegistry.unregister(mirrorChatId, emitter));
        emitter.onError(throwable -> connectionRegistry.unregister(mirrorChatId, emitter));

        MirrorChatStreamHandler handler = new MirrorChatStreamHandler(
                emitter,
                userId,
                mirrorChatId,
                userMessageId,
                connectionRegistry,
                generationRepository,
                chatRepository
        );

        // 토큰보다 반드시 먼저 나가야 하므로 작업을 넘기기 전에 보낸다.
        sendAccepted(emitter, acceptedPayload);

        try {
            mirrorStreamExecutor.execute(() -> consume(handler, aiRequest));
        } catch (RejectedExecutionException exception) {
            // 동시 생성 상한을 넘었다. 이미 응답이 시작됐으므로 error 이벤트로 알린다.
            log.warn("동시 생성 상한을 초과했다. userMessageId={}", userMessageId, exception);
            handler.fail(BUSY_CODE, "동시 생성 한도를 초과했습니다. 잠시 후 다시 시도해 주세요.");
        }
        return emitter;
    }

    private void sendAccepted(SseEmitter emitter, Object payload) {
        try {
            emitter.send(SseEmitter.event().name(EVENT_ACCEPTED).data(payload));
        } catch (IOException | IllegalStateException exception) {
            // 첫 이벤트부터 끊긴 경우다. 생성은 그대로 진행되고 답변은 저장된다.
            log.debug("accepted 이벤트를 보내지 못했다.", exception);
        }
    }

    private void consume(MirrorChatStreamHandler handler, MirrorAiChatRequest aiRequest) {
        try {
            generationRepository.transition(
                aiRequest.userMessageId(),
                MirrorGenerationStatus.PENDING,
                MirrorGenerationStatus.PROCESSING,
                Instant.now().toEpochMilli()
            );  
            aiChatClient.streamAnswer(aiRequest, handler);
        } catch (MirrorAiStreamException exception) {
            handler.fail(exception.getErrorCode(), exception.getMessage());
        } catch (RuntimeException exception) {
            log.error(
                    "미러 AI 답변 중계에서 예기치 못한 오류가 발생했다. userMessageId={}",
                    aiRequest.userMessageId(),
                    exception
            );
            handler.fail(INTERNAL_ERROR_CODE, "답변 생성 중 오류가 발생했습니다.");
        }
    }

    private MirrorChatMessage userMessage(
            long userMessageId,
            long mirrorChatId,
            String question,
            long createdAt
    ) {
        return new MirrorChatMessage(
                userMessageId,
                mirrorChatId,
                MirrorMessageRole.USER,
                question,
                createdAt
        );
    }

    private MirrorGeneration pendingGeneration(
            long mirrorChatId,
            long userId,
            long userMessageId,
            long createdAt
    ) {
        return new MirrorGeneration(
                mirrorChatId,
                userId,
                userMessageId,
                MirrorGenerationStatus.PENDING,
                0,
                createdAt,
                createdAt
        );
    }

    private String normalizeQuestion(String rawQuestion) {
        if (rawQuestion == null || rawQuestion.isBlank()) {
            throw new MirrorException(MirrorErrorCode.INVALID_QUESTION);
        }
        String question = rawQuestion.strip();
        if (question.codePointCount(0, question.length()) > MAX_QUESTION_LENGTH) {
            throw new MirrorException(MirrorErrorCode.INVALID_QUESTION);
        }
        return question;
    }

    private String normalizeIdempotencyKey(String rawKey, String scope) {
        if (rawKey == null || rawKey.isBlank()) {
            throw new MirrorException(MirrorErrorCode.INVALID_IDEMPOTENCY_KEY);
        }

        String value = rawKey.strip();
        try {
            UUID uuid = UUID.fromString(value);
            // UUID.fromString이 축약형을 허용할 수 있어 표준 36자 표현과 다시 비교한다.
            if (!uuid.toString().equals(value.toLowerCase(Locale.ROOT))) {
                throw new IllegalArgumentException("UUID가 표준 형식이 아닙니다.");
            }
            // 같은 UUID가 MIRROR-002와 MIRROR-005 사이에서 잘못 재생되지 않도록 내부 키만 분리한다.
            return scope + uuid;
        } catch (IllegalArgumentException exception) {
            throw new MirrorException(MirrorErrorCode.INVALID_IDEMPOTENCY_KEY);
        }
    }

    private void requirePositiveChatId(long mirrorChatId) {
        if (mirrorChatId <= 0) {
            throw new MirrorException(MirrorErrorCode.INVALID_CHAT_ID);
        }
    }
}
