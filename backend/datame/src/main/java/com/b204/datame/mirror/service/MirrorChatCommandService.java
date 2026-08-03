package com.b204.datame.mirror.service;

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
import com.b204.datame.mirror.messaging.MirrorGenerationProfileSnapshot;
import com.b204.datame.mirror.repository.MirrorChatRedisRepository;
import com.b204.datame.mirror.repository.MirrorGenerationRedisRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * MIRROR-002와 MIRROR-005의 애플리케이션 흐름을 조율한다.
 *
 * <p>Controller는 인증 사용자와 HTTP 입력만 전달하고, 이 서비스가 입력 정규화, 멱등성,
 * 소유권, 프로필·이전 대화 조립, Redis 원자 명령 결과의 HTTP 의미 변환을 담당한다.
 * 실제 AI 호출과 답변 생성은 pending 큐를 소비하는 FastAPI 워커의 책임이다.</p>
 */
@Service
@RequiredArgsConstructor
public class MirrorChatCommandService {

    private static final int MAX_QUESTION_LENGTH = 2_000;
    private static final int MAX_HISTORY_SIZE = 10;
    private static final String NEW_CHAT_IDEMPOTENCY_SCOPE = "new-chat-";
    private static final String MESSAGE_IDEMPOTENCY_SCOPE = "message-";

    private final MirrorChatRedisRepository chatRepository;
    private final MirrorGenerationRedisRepository generationRepository;
    private final MirrorProfileSnapshotFactory profileSnapshotFactory;

    /**
     * 새 대화와 최초 질문을 저장하고 비동기 AI 작업을 함께 예약한다.
     *
     * <p>Spring은 AI 응답을 기다리지 않는다. Redis Lua 명령이 채팅 메타데이터, USER 메시지,
     * 생성 상태, 멱등성 키, pending 큐 등록을 한 번에 처리한 뒤 이 메서드는 202 응답 값을 반환한다.</p>
     */
    public MirrorChatCreatedResponse createChat(
            long userId,
            String rawIdempotencyKey,
            String rawQuestion
    ) {
        String question = normalizeQuestion(rawQuestion);
        String idempotencyKey = normalizeIdempotencyKey(
                rawIdempotencyKey,
                NEW_CHAT_IDEMPOTENCY_SCOPE
        );

        try {
            // HTTP 재시도는 새 ID 발급이나 MySQL 조회 전에 기존 접수 결과를 우선 복원한다.
            // 동시에 들어온 요청은 아래 Lua 스크립트가 한 번 더 검사하므로 이 선조회만 믿지 않는다.
            var replay = generationRepository.findIdempotentUserMessageId(userId, idempotencyKey);
            if (replay.isPresent()) {
                return restoreCreatedChat(userId, replay.get());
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

            // 저장과 큐 등록 사이에 장애가 생겨 한쪽만 남지 않도록 Repository의 Lua 경계를 사용한다.
            MirrorGenerationReservation reservation = generationRepository.acceptNewChat(
                    meta,
                    firstMessage,
                    generation,
                    profile,
                    List.of(),
                    idempotencyKey
            );

            return switch (reservation.status()) {
                case CREATED -> new MirrorChatCreatedResponse(
                        mirrorChatId,
                        meta.title(),
                        userMessageId
                );
                case REPLAY -> restoreCreatedChat(userId, reservation.userMessageId());
                case BUSY -> throw new MirrorException(MirrorErrorCode.GENERATION_IN_PROGRESS);
            };
        } catch (DataAccessException exception) {
            // Redis와 MySQL의 일시 장애를 FE가 재시도 가능한 503 계약으로 통일한다.
            throw new MirrorException(MirrorErrorCode.STORE_UNAVAILABLE, exception);
        }
    }

    /**
     * 기존 대화에 질문을 저장하고 직전 대화와 프로필을 포함한 AI 작업을 예약한다.
     *
     * <p>현재 질문은 queue payload의 question에 별도로 들어간다. 따라서 history는 USER 메시지를
     * 저장하기 전에 읽어 같은 질문이 history와 question에 중복되지 않게 한다.</p>
     */
    public MirrorMessageAcceptedResponse sendMessage(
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

        try {
            // 존재 여부와 소유권을 구분하지 않아 다른 사용자의 대화 ID 탐색을 막는다.
            if (!chatRepository.existsOwnedBy(mirrorChatId, userId)) {
                throw new MirrorException(MirrorErrorCode.CHAT_NOT_FOUND);
            }

            // 활성 작업보다 재시도를 먼저 확인해야 처리 중인 최초 요청도 정상 202로 재생된다.
            var replay = generationRepository.findIdempotentUserMessageId(userId, idempotencyKey);
            if (replay.isPresent()) {
                return restoreAcceptedMessage(userId, mirrorChatId, replay.get());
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
                // USER 메시지 저장, 읽음 시각 갱신, 생성 상태, 큐 등록을 원자적으로 실행한다.
                reservation = generationRepository.acceptMessage(
                        userMessage,
                        generation,
                        profile,
                        history,
                        idempotencyKey
                );
            } catch (IllegalArgumentException exception) {
                // 소유권 확인 뒤 삭제가 동시에 일어난 경우에도 외부에는 동일하게 404를 반환한다.
                if (!chatRepository.existsOwnedBy(mirrorChatId, userId)) {
                    throw new MirrorException(MirrorErrorCode.CHAT_NOT_FOUND);
                }
                throw exception;
            }

            return switch (reservation.status()) {
                case CREATED -> new MirrorMessageAcceptedResponse(userMessageId);
                case REPLAY -> restoreAcceptedMessage(
                        userId,
                        mirrorChatId,
                        reservation.userMessageId()
                );
                case BUSY -> throw new MirrorException(MirrorErrorCode.GENERATION_IN_PROGRESS);
            };
        } catch (DataAccessException exception) {
            // 접수 결과를 알 수 없는 경우에도 같은 Idempotency-Key로 안전하게 재시도할 수 있다.
            throw new MirrorException(MirrorErrorCode.STORE_UNAVAILABLE, exception);
        }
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

    private MirrorChatCreatedResponse restoreCreatedChat(long userId, long userMessageId) {
        MirrorGeneration generation = findReplayGeneration(userId, userMessageId);
        MirrorChatMeta meta = chatRepository
                .findOwnedBy(generation.mirrorChatId(), userId)
                .orElseThrow(() -> new MirrorException(MirrorErrorCode.INVALID_STORE_STATE));
        return new MirrorChatCreatedResponse(
                meta.mirrorChatId(),
                meta.title(),
                userMessageId
        );
    }

    private MirrorMessageAcceptedResponse restoreAcceptedMessage(
            long userId,
            long mirrorChatId,
            long userMessageId
    ) {
        MirrorGeneration generation = findReplayGeneration(userId, userMessageId);
        if (generation.mirrorChatId() != mirrorChatId) {
            throw new MirrorException(MirrorErrorCode.IDEMPOTENCY_CONFLICT);
        }
        return new MirrorMessageAcceptedResponse(userMessageId);
    }

    private MirrorGeneration findReplayGeneration(long userId, long userMessageId) {
        MirrorGeneration generation = generationRepository
                .findByUserMessageId(userMessageId)
                .orElseThrow(() -> new MirrorException(MirrorErrorCode.INVALID_STORE_STATE));
        if (generation.userId() != userId) {
            throw new MirrorException(MirrorErrorCode.IDEMPOTENCY_CONFLICT);
        }
        return generation;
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
