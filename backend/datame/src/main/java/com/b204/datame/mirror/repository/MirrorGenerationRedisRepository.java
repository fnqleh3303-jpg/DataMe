package com.b204.datame.mirror.repository;

import com.b204.datame.mirror.domain.MirrorChatMessage;
import com.b204.datame.mirror.domain.MirrorChatMeta;
import com.b204.datame.mirror.domain.MirrorGeneration;
import com.b204.datame.mirror.domain.MirrorGenerationReservation;
import com.b204.datame.mirror.domain.MirrorGenerationStatus;
import com.b204.datame.mirror.domain.MirrorMessageRole;
import com.b204.datame.mirror.domain.MirrorStoredStreamEvent;
import com.b204.datame.mirror.domain.MirrorStreamEvent;
import com.b204.datame.mirror.messaging.MirrorGenerationHistoryMessage;
import com.b204.datame.mirror.messaging.MirrorGenerationProfileSnapshot;
import com.b204.datame.mirror.messaging.MirrorGenerationQueueMessage;
import com.b204.datame.mirror.redis.MirrorRedisKeys;
import com.b204.datame.mirror.redis.MirrorRedisProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.connection.Limit;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Repository;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * USER 메시지 하나당 AI 생성 작업 하나를 관리하는 Redis 저장소다.
 *
 * <p>별도 생성 ID는 사용하지 않는다. USER 메시지 ID가 큐 작업·생성 HASH·활성 임대·
 * 취소 마커·SSE 이벤트 STREAM을 모두 식별한다.</p>
 *
 * <p>접수 스크립트는 USER 메시지 저장까지 한 번에 처리한다. 메시지 저장과 큐 예약을 나누면
 * 장애 구간에서 메시지가 중복되거나 원본 메시지 없이 작업만 등록될 수 있다.</p>
 */
@Repository
@RequiredArgsConstructor
public class MirrorGenerationRedisRepository {

    private static final String FIELD_CHAT_ID = "mirrorChatId";
    private static final String FIELD_USER_ID = "userId";
    private static final String FIELD_USER_MESSAGE_ID = "userMessageId";
    private static final String FIELD_STATUS = "status";
    private static final String FIELD_ATTEMPT = "attempt";
    private static final String FIELD_CREATED_AT = "createdAt";
    private static final String FIELD_UPDATED_AT = "updatedAt";

    private static final String FIELD_EVENT_TYPE = "type";
    private static final String FIELD_EVENT_DELTA = "delta";
    private static final String FIELD_EVENT_CONTENT = "content";
    private static final String FIELD_EVENT_MESSAGE_ID = "messageId";
    private static final String FIELD_EVENT_ERROR_CODE = "errorCode";
    private static final String FIELD_EVENT_ERROR_MESSAGE = "errorMessage";

    /*
     * MIRROR-002 원자 처리 경계:
     * 멱등성 확인 -> 채팅·메타·메시지 생성 -> 활성 임대 -> 작업 상태 -> 큐 등록.
     */
    private static final DefaultRedisScript<String> ACCEPT_NEW_CHAT_SCRIPT =
            new DefaultRedisScript<>(
                    """
                    local replay = redis.call('GET', KEYS[1])
                    if replay then return 'REPLAY:' .. replay end

                    local active = redis.call('GET', KEYS[5])
                    if active then return 'BUSY:' .. active end

                    local metaType = redis.call('TYPE', KEYS[2]).ok
                    local indexType = redis.call('TYPE', KEYS[3]).ok
                    local messageType = redis.call('TYPE', KEYS[4]).ok
                    local generationType = redis.call('TYPE', KEYS[6]).ok
                    local generationIndexType = redis.call('TYPE', KEYS[8]).ok
                    local idempotencyIndexType = redis.call('TYPE', KEYS[9]).ok
                    if metaType ~= 'none' or messageType ~= 'none' or generationType ~= 'none' then
                        return 'CONFLICT'
                    end
                    if (indexType ~= 'none' and indexType ~= 'zset')
                        or (generationIndexType ~= 'none' and generationIndexType ~= 'set')
                        or (idempotencyIndexType ~= 'none' and idempotencyIndexType ~= 'set') then
                        return 'CORRUPT'
                    end

                    redis.call('HSET', KEYS[2],
                        'userId', ARGV[1],
                        'title', ARGV[3],
                        'createdAt', ARGV[4],
                        'lastViewedAt', ARGV[4])
                    redis.call('XADD', KEYS[4], '*',
                        'messageId', ARGV[2],
                        'role', 'user',
                        'content', ARGV[5],
                        'createdAt', ARGV[4])
                    redis.call('ZADD', KEYS[3], ARGV[4], ARGV[6])

                    redis.call('SET', KEYS[5], ARGV[2], 'PX', ARGV[7])
                    redis.call('HSET', KEYS[6],
                        'mirrorChatId', ARGV[6],
                        'userId', ARGV[1],
                        'userMessageId', ARGV[2],
                        'status', 'PENDING',
                        'attempt', '0',
                        'createdAt', ARGV[4],
                        'updatedAt', ARGV[4])
                    redis.call('PEXPIRE', KEYS[6], ARGV[8])
                    redis.call('SET', KEYS[1], ARGV[2], 'PX', ARGV[9])
                    redis.call('SADD', KEYS[8], ARGV[2])
                    redis.call('SADD', KEYS[9], KEYS[1])
                    redis.call('LPUSH', KEYS[7], ARGV[10])
                    return 'CREATED:' .. ARGV[2]
                    """,
                    String.class
            );

    /*
     * MIRROR-005 원자 처리 경계다. 재요청은 XADD 전에 반환하므로 같은 클라이언트 요청이
     * USER 메시지를 두 번 추가할 수 없다.
     */
    private static final DefaultRedisScript<String> ACCEPT_MESSAGE_SCRIPT =
            new DefaultRedisScript<>(
                    """
                    local replay = redis.call('GET', KEYS[1])
                    if replay then return 'REPLAY:' .. replay end

                    if redis.call('TYPE', KEYS[2]).ok ~= 'hash'
                        or redis.call('HGET', KEYS[2], 'userId') ~= ARGV[1] then
                        return 'NOT_FOUND'
                    end

                    local active = redis.call('GET', KEYS[5])
                    if active then return 'BUSY:' .. active end

                    local indexType = redis.call('TYPE', KEYS[3]).ok
                    local messageType = redis.call('TYPE', KEYS[4]).ok
                    local generationType = redis.call('TYPE', KEYS[6]).ok
                    local generationIndexType = redis.call('TYPE', KEYS[8]).ok
                    local idempotencyIndexType = redis.call('TYPE', KEYS[9]).ok
                    if (indexType ~= 'none' and indexType ~= 'zset')
                        or (messageType ~= 'stream')
                        or generationType ~= 'none'
                        or (generationIndexType ~= 'none' and generationIndexType ~= 'set')
                        or (idempotencyIndexType ~= 'none' and idempotencyIndexType ~= 'set') then
                        return 'CORRUPT'
                    end

                    redis.call('XADD', KEYS[4], '*',
                        'messageId', ARGV[2],
                        'role', 'user',
                        'content', ARGV[3],
                        'createdAt', ARGV[4])

                    local previousScore = tonumber(redis.call('ZSCORE', KEYS[3], ARGV[5]) or '0')
                    local latestAt = math.max(previousScore, tonumber(ARGV[4]))
                    local previousViewedAt = tonumber(redis.call('HGET', KEYS[2], 'lastViewedAt') or '0')
                    redis.call('ZADD', KEYS[3], latestAt, ARGV[5])
                    redis.call('HSET', KEYS[2], 'lastViewedAt', math.max(previousViewedAt, latestAt))

                    redis.call('SET', KEYS[5], ARGV[2], 'PX', ARGV[6])
                    redis.call('HSET', KEYS[6],
                        'mirrorChatId', ARGV[5],
                        'userId', ARGV[1],
                        'userMessageId', ARGV[2],
                        'status', 'PENDING',
                        'attempt', '0',
                        'createdAt', ARGV[4],
                        'updatedAt', ARGV[4])
                    redis.call('PEXPIRE', KEYS[6], ARGV[7])
                    redis.call('SET', KEYS[1], ARGV[2], 'PX', ARGV[8])
                    redis.call('SADD', KEYS[8], ARGV[2])
                    redis.call('SADD', KEYS[9], KEYS[1])
                    redis.call('LPUSH', KEYS[7], ARGV[9])
                    return 'CREATED:' .. ARGV[2]
                    """,
                    String.class
            );

    /* 지연된 워커가 더 최신 상태나 종료 상태를 덮어쓰지 못하도록 CAS로 전이한다. */
    private static final DefaultRedisScript<Long> TRANSITION_SCRIPT =
            new DefaultRedisScript<>(
                    """
                    if redis.call('TYPE', KEYS[1]).ok ~= 'hash' then return 0 end
                    if redis.call('HGET', KEYS[1], 'status') ~= ARGV[2] then return -1 end
                    if redis.call('GET', KEYS[2]) ~= ARGV[1] then return -2 end

                    local previousUpdatedAt = tonumber(redis.call('HGET', KEYS[1], 'updatedAt') or '0')
                    if tonumber(ARGV[4]) < previousUpdatedAt then return -3 end

                    redis.call('HSET', KEYS[1], 'status', ARGV[3], 'updatedAt', ARGV[4])
                    if ARGV[3] == 'PROCESSING' then redis.call('HINCRBY', KEYS[1], 'attempt', 1) end

                    if ARGV[5] == '1' then
                        redis.call('DEL', KEYS[2])
                        redis.call('PEXPIRE', KEYS[1], ARGV[7])
                        if redis.call('EXISTS', KEYS[3]) == 1 then redis.call('PEXPIRE', KEYS[3], ARGV[8]) end
                        if ARGV[3] == 'CANCELLED' then
                            redis.call('SET', KEYS[4], '1', 'PX', ARGV[9])
                        end
                    else
                        redis.call('PEXPIRE', KEYS[2], ARGV[6])
                        redis.call('PEXPIRE', KEYS[1], ARGV[7])
                    end
                    return 1
                    """,
                    Long.class
            );

    /* 워커 하트비트는 해당 USER 메시지가 채팅 임대를 계속 소유할 때만 갱신한다. */
    private static final DefaultRedisScript<Long> RENEW_LEASE_SCRIPT =
            new DefaultRedisScript<>(
                    """
                    if redis.call('TYPE', KEYS[1]).ok ~= 'hash' then return 0 end
                    if redis.call('GET', KEYS[2]) ~= ARGV[1] then return -1 end

                    local status = redis.call('HGET', KEYS[1], 'status')
                    if status == 'COMPLETED' or status == 'FAILED' or status == 'CANCELLED' then return -2 end
                    local previousUpdatedAt = tonumber(redis.call('HGET', KEYS[1], 'updatedAt') or '0')
                    if tonumber(ARGV[2]) < previousUpdatedAt then return -3 end

                    redis.call('HSET', KEYS[1], 'updatedAt', ARGV[2])
                    redis.call('PEXPIRE', KEYS[1], ARGV[4])
                    redis.call('PEXPIRE', KEYS[2], ARGV[3])
                    return 1
                    """,
                    Long.class
            );

    /* 재생 가능한 payload 이벤트만 저장하고 연결 전용 HEARTBEAT은 저장하지 않는다. */
    private static final DefaultRedisScript<String> APPEND_EVENT_SCRIPT =
            new DefaultRedisScript<>(
                    """
                    if redis.call('TYPE', KEYS[1]).ok ~= 'hash' then return 'NOT_FOUND' end
                    if redis.call('GET', KEYS[3]) ~= ARGV[1] then return 'LEASE_LOST' end
                    local status = redis.call('HGET', KEYS[1], 'status')
                    if status == 'COMPLETED' or status == 'FAILED' or status == 'CANCELLED' then
                        return 'INVALID_STATE'
                    end
                    local eventId = redis.call('XADD', KEYS[2], '*',
                        'type', ARGV[2],
                        'delta', ARGV[3],
                        'content', ARGV[4],
                        'messageId', ARGV[5],
                        'errorCode', ARGV[6],
                        'errorMessage', ARGV[7],
                        'createdAt', ARGV[8])
                    redis.call('PEXPIRE', KEYS[2], ARGV[9])
                    return eventId
                    """,
                    String.class
            );

    /*
     * USER 메시지 하나의 완료 처리를 한 번만 수행한다. COMPLETED 이후 재시도하면
     * XADD를 다시 실행하지 않고 기존 AI 메시지 ID를 반환한다.
     */
    private static final DefaultRedisScript<String> COMPLETE_WITH_ANSWER_SCRIPT =
            new DefaultRedisScript<>(
                    """
                    if redis.call('TYPE', KEYS[1]).ok ~= 'hash' then return 'NOT_FOUND' end
                    local status = redis.call('HGET', KEYS[1], 'status')
                    if status == 'COMPLETED' then
                        local storedAnswer = redis.call('HGET', KEYS[1], 'answerMessageId')
                        if not storedAnswer then return 'CORRUPT' end
                        return 'REPLAY:' .. storedAnswer
                    end
                    if status ~= 'PROCESSING' and status ~= 'STREAMING' then return 'INVALID_STATE' end
                    if redis.call('GET', KEYS[2]) ~= ARGV[1] then return 'LEASE_LOST' end
                    if redis.call('HGET', KEYS[1], 'mirrorChatId') ~= ARGV[5]
                        or redis.call('HGET', KEYS[1], 'userId') ~= ARGV[6] then
                        return 'CORRUPT'
                    end

                    if redis.call('TYPE', KEYS[3]).ok ~= 'hash'
                        or redis.call('TYPE', KEYS[4]).ok ~= 'zset'
                        or redis.call('TYPE', KEYS[5]).ok ~= 'stream' then
                        return 'CORRUPT'
                    end
                    local eventType = redis.call('TYPE', KEYS[6]).ok
                    if eventType ~= 'none' and eventType ~= 'stream' then return 'CORRUPT' end

                    redis.call('XADD', KEYS[5], '*',
                        'messageId', ARGV[2],
                        'role', 'ai',
                        'content', ARGV[3],
                        'createdAt', ARGV[4])

                    local previousScore = tonumber(redis.call('ZSCORE', KEYS[4], ARGV[5]) or '0')
                    local latestAt = math.max(previousScore, tonumber(ARGV[4]))
                    redis.call('ZADD', KEYS[4], latestAt, ARGV[5])
                    if ARGV[7] == '1' then
                        local previousViewedAt = tonumber(redis.call('HGET', KEYS[3], 'lastViewedAt') or '0')
                        redis.call('HSET', KEYS[3], 'lastViewedAt', math.max(previousViewedAt, latestAt))
                    end

                    redis.call('XADD', KEYS[6], '*',
                        'type', 'done',
                        'delta', '',
                        'content', ARGV[3],
                        'messageId', ARGV[2],
                        'errorCode', '',
                        'errorMessage', '',
                        'createdAt', ARGV[4])
                    redis.call('HSET', KEYS[1],
                        'status', 'COMPLETED',
                        'updatedAt', ARGV[8],
                        'answerMessageId', ARGV[2])
                    redis.call('DEL', KEYS[2])
                    redis.call('PEXPIRE', KEYS[1], ARGV[9])
                    redis.call('PEXPIRE', KEYS[6], ARGV[10])
                    return 'CREATED:' .. ARGV[2]
                    """,
                    String.class
            );

    /*
     * MIRROR-007 물리 삭제다. 채팅별 SET 인덱스를 사용해 SCAN 없이 보존 중인 생성 상태·
     * 이벤트 STREAM·멱등성 키를 모두 삭제한다. 처리 중 워커가 중단할 수 있도록
     * 활성 취소 마커만 짧게 유지한다.
     */
    private static final DefaultRedisScript<String> DELETE_CHAT_SCRIPT =
            new DefaultRedisScript<>(
                    """
                    if redis.call('TYPE', KEYS[1]).ok ~= 'hash'
                        or redis.call('HGET', KEYS[1], 'userId') ~= ARGV[1] then
                        return 'NOT_FOUND'
                    end
                    local generationIndexType = redis.call('TYPE', KEYS[5]).ok
                    local idempotencyIndexType = redis.call('TYPE', KEYS[6]).ok
                    if (generationIndexType ~= 'none' and generationIndexType ~= 'set')
                        or (idempotencyIndexType ~= 'none' and idempotencyIndexType ~= 'set') then
                        return 'CORRUPT'
                    end

                    local active = redis.call('GET', KEYS[4])
                    local generationMessageIds = redis.call('SMEMBERS', KEYS[5])
                    for _, messageId in ipairs(generationMessageIds) do
                        redis.call('DEL', ARGV[3] .. messageId)
                        redis.call('DEL', ARGV[3] .. messageId .. ':events')
                        if not active or messageId ~= active then
                            redis.call('DEL', ARGV[4] .. messageId)
                        end
                    end

                    local idempotencyKeys = redis.call('SMEMBERS', KEYS[6])
                    for _, idempotencyKey in ipairs(idempotencyKeys) do
                        redis.call('DEL', idempotencyKey)
                    end

                    if active then
                        redis.call('SET', ARGV[4] .. active, '1', 'PX', ARGV[5])
                    end
                    redis.call('DEL', KEYS[1], KEYS[3], KEYS[4], KEYS[5], KEYS[6])
                    redis.call('ZREM', KEYS[2], ARGV[2])
                    if active then return 'CANCELLED:' .. active end
                    return 'DELETED'
                    """,
                    String.class
            );

    private static final Map<MirrorGenerationStatus, Set<MirrorGenerationStatus>> ALLOWED_TRANSITIONS = Map.of(
            MirrorGenerationStatus.PENDING,
            EnumSet.of(MirrorGenerationStatus.PROCESSING, MirrorGenerationStatus.FAILED, MirrorGenerationStatus.CANCELLED),
            MirrorGenerationStatus.PROCESSING,
            EnumSet.of(MirrorGenerationStatus.STREAMING,
                    MirrorGenerationStatus.FAILED, MirrorGenerationStatus.CANCELLED),
            MirrorGenerationStatus.STREAMING,
            EnumSet.of(MirrorGenerationStatus.FAILED, MirrorGenerationStatus.CANCELLED)
    );

    private final StringRedisTemplate redisTemplate;
    private final MirrorRedisProperties properties;
    private final ObjectMapper objectMapper;

    /** MIRROR-002의 저장과 큐 예약을 원자적으로 처리한다. */
    public MirrorGenerationReservation acceptNewChat(
            MirrorChatMeta meta,
            MirrorChatMessage firstMessage,
            MirrorGeneration generation,
            MirrorGenerationProfileSnapshot profile,
            List<MirrorChatMessage> history,
            String clientMessageId
    ) {
        validateReservation(meta.userId(), firstMessage, generation);
        validateNewChat(meta, firstMessage);
        validateHistory(firstMessage, history, true);

        String queuePayload = queuePayload(firstMessage, generation, profile, history);
        String result = redisTemplate.execute(
                ACCEPT_NEW_CHAT_SCRIPT,
                reservationKeys(meta.userId(), meta.mirrorChatId(), firstMessage.messageId(), clientMessageId),
                Long.toString(meta.userId()),
                Long.toString(firstMessage.messageId()),
                meta.title(),
                Long.toString(firstMessage.createdAt()),
                firstMessage.content(),
                Long.toString(meta.mirrorChatId()),
                millis(properties.activeGenerationTtl()),
                millis(properties.generationRetention()),
                millis(properties.idempotencyTtl()),
                queuePayload
        );
        return parseReservation(result);
    }

    /** MIRROR-005의 저장과 큐 예약을 원자적으로 처리한다. */
    public MirrorGenerationReservation acceptMessage(
            MirrorChatMessage userMessage,
            MirrorGeneration generation,
            MirrorGenerationProfileSnapshot profile,
            List<MirrorChatMessage> history,
            String clientMessageId
    ) {
        validateReservation(generation.userId(), userMessage, generation);
        validateHistory(userMessage, history, false);

        String queuePayload = queuePayload(userMessage, generation, profile, history);
        String result = redisTemplate.execute(
                ACCEPT_MESSAGE_SCRIPT,
                reservationKeys(
                        generation.userId(),
                        userMessage.mirrorChatId(),
                        userMessage.messageId(),
                        clientMessageId
                ),
                Long.toString(generation.userId()),
                Long.toString(userMessage.messageId()),
                userMessage.content(),
                Long.toString(userMessage.createdAt()),
                Long.toString(userMessage.mirrorChatId()),
                millis(properties.activeGenerationTtl()),
                millis(properties.generationRetention()),
                millis(properties.idempotencyTtl()),
                queuePayload
        );
        return parseReservation(result);
    }

    public Optional<MirrorGeneration> findByUserMessageId(long userMessageId) {
        Map<Object, Object> values = redisTemplate.opsForHash()
                .entries(MirrorRedisKeys.generation(userMessageId));
        if (values.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(toGeneration(values));
    }

    public Optional<Long> findActiveUserMessageId(long mirrorChatId) {
        return optionalPositiveLong(
                redisTemplate.opsForValue().get(MirrorRedisKeys.activeUserMessage(mirrorChatId)),
                "activeUserMessageId"
        );
    }

    public Optional<Long> findIdempotentUserMessageId(long userId, String clientMessageId) {
        return optionalPositiveLong(
                redisTemplate.opsForValue().get(MirrorRedisKeys.idempotency(userId, clientMessageId)),
                "idempotentUserMessageId"
        );
    }

    public void transition(
            long userMessageId,
            MirrorGenerationStatus expected,
            MirrorGenerationStatus next,
            long updatedAt
    ) {
        requireAllowedTransition(expected, next);
        Long result = redisTemplate.execute(
                TRANSITION_SCRIPT,
                List.of(
                        MirrorRedisKeys.generation(userMessageId),
                        activeKeyForGeneration(userMessageId),
                        MirrorRedisKeys.generationEvents(userMessageId),
                        MirrorRedisKeys.cancelledMessage(userMessageId)
                ),
                Long.toString(userMessageId),
                expected.wireValue(),
                next.wireValue(),
                Long.toString(updatedAt),
                next.isTerminal() ? "1" : "0",
                millis(properties.activeGenerationTtl()),
                millis(properties.generationRetention()),
                millis(properties.eventRetention()),
                millis(properties.cancellationTtl())
        );
        requireTransitionSuccess(result);
    }

    public void renewLease(long userMessageId, long updatedAt) {
        Long result = redisTemplate.execute(
                RENEW_LEASE_SCRIPT,
                List.of(
                        MirrorRedisKeys.generation(userMessageId),
                        activeKeyForGeneration(userMessageId)
                ),
                Long.toString(userMessageId),
                Long.toString(updatedAt),
                millis(properties.activeGenerationTtl()),
                millis(properties.generationRetention())
        );

        if (result == null || result != 1L) {
            throw new IllegalStateException("Cannot renew generation lease. Redis result: " + result);
        }
    }

    public String appendEvent(long userMessageId, MirrorStreamEvent event) {
        if (event.type() == MirrorStreamEvent.Type.HEARTBEAT) {
            throw new IllegalArgumentException("HEARTBEAT is connection-local and must not be persisted.");
        }

        MirrorGeneration generation = findByUserMessageId(userMessageId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Generation does not exist for USER message: " + userMessageId
                ));
        String result = redisTemplate.execute(
                APPEND_EVENT_SCRIPT,
                List.of(
                        MirrorRedisKeys.generation(userMessageId),
                        MirrorRedisKeys.generationEvents(userMessageId),
                        MirrorRedisKeys.activeUserMessage(generation.mirrorChatId())
                ),
                Long.toString(userMessageId),
                event.type().wireValue(),
                nullable(event.delta()),
                nullable(event.content()),
                event.messageId() == null ? "" : event.messageId().toString(),
                nullable(event.errorCode()),
                nullable(event.errorMessage()),
                Long.toString(event.createdAt()),
                millis(properties.eventRetention())
        );

        if (result == null || result.equals("NOT_FOUND")) {
            throw new IllegalArgumentException("Generation does not exist for USER message: " + userMessageId);
        }
        if (result.equals("LEASE_LOST")) {
            throw new IllegalStateException("Generation lease is missing or owned by another job.");
        }
        if (result.equals("INVALID_STATE")) {
            throw new IllegalStateException("A terminal generation cannot append another SSE event.");
        }
        RecordId.of(result);
        return result;
    }

    /**
     * USER 메시지의 유일한 AI 답변을 원자적으로 저장하고 작업을 완료한다.
     * 재시도해도 안전하며 최초 저장된 AI 메시지 ID를 반환한다.
     */
    public long completeWithAnswer(
            long userMessageId,
            MirrorChatMessage aiMessage,
            boolean chatActive,
            long updatedAt
    ) {
        if (aiMessage.role() != MirrorMessageRole.AI) {
            throw new IllegalArgumentException("Only an AI message can complete a generation.");
        }
        MirrorGeneration generation = findByUserMessageId(userMessageId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Generation does not exist for USER message: " + userMessageId
                ));
        if (generation.mirrorChatId() != aiMessage.mirrorChatId()) {
            throw new IllegalArgumentException("AI message and generation chat IDs do not match.");
        }
        if (updatedAt < generation.updatedAt() || updatedAt < aiMessage.createdAt()) {
            throw new IllegalArgumentException("Completion time cannot move backwards.");
        }

        String result = redisTemplate.execute(
                COMPLETE_WITH_ANSWER_SCRIPT,
                List.of(
                        MirrorRedisKeys.generation(userMessageId),
                        MirrorRedisKeys.activeUserMessage(generation.mirrorChatId()),
                        MirrorRedisKeys.chatMeta(generation.mirrorChatId()),
                        MirrorRedisKeys.userChats(generation.userId()),
                        MirrorRedisKeys.chatMessages(generation.mirrorChatId()),
                        MirrorRedisKeys.generationEvents(userMessageId)
                ),
                Long.toString(userMessageId),
                Long.toString(aiMessage.messageId()),
                aiMessage.content(),
                Long.toString(aiMessage.createdAt()),
                Long.toString(generation.mirrorChatId()),
                Long.toString(generation.userId()),
                chatActive ? "1" : "0",
                Long.toString(updatedAt),
                millis(properties.generationRetention()),
                millis(properties.eventRetention())
        );
        return parseCompletion(result);
    }

    public List<MirrorStoredStreamEvent> findEventsAfter(
            long userMessageId,
            String lastEventId,
            int limit
    ) {
        if (limit <= 0 || limit > properties.maxEventPageSize()) {
            throw new IllegalArgumentException(
                    "limit must be between 1 and " + properties.maxEventPageSize() + "."
            );
        }

        Range<String> range = Range.unbounded();
        if (lastEventId != null && !lastEventId.isBlank()) {
            RecordId.of(lastEventId);
            range = Range.from(Range.Bound.exclusive(lastEventId)).to(Range.Bound.unbounded());
        }

        List<MapRecord<String, Object, Object>> records = redisTemplate.opsForStream().range(
                MirrorRedisKeys.generationEvents(userMessageId),
                range,
                Limit.limit().count(limit)
        );
        if (records == null || records.isEmpty()) {
            return List.of();
        }

        return records.stream()
                .map(this::toStoredEvent)
                .toList();
    }

    public boolean isCancelled(long userMessageId) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(MirrorRedisKeys.cancelledMessage(userMessageId)));
    }

    /**
     * 채팅이 소유한 Redis 데이터를 모두 물리 삭제한다. 활성 작업이 있으면 FastAPI 워커가
     * 안전하게 중단할 수 있도록 짧은 수명의 취소 마커만 남긴다.
     */
    public Optional<Long> deleteChat(long mirrorChatId, long userId) {
        String result = redisTemplate.execute(
                DELETE_CHAT_SCRIPT,
                List.of(
                        MirrorRedisKeys.chatMeta(mirrorChatId),
                        MirrorRedisKeys.userChats(userId),
                        MirrorRedisKeys.chatMessages(mirrorChatId),
                        MirrorRedisKeys.activeUserMessage(mirrorChatId),
                        MirrorRedisKeys.chatGenerationMessages(mirrorChatId),
                        MirrorRedisKeys.chatIdempotencyKeys(mirrorChatId)
                ),
                Long.toString(userId),
                Long.toString(mirrorChatId),
                "mirror:generation:",
                "mirror:cancelled-message:",
                millis(properties.cancellationTtl())
        );

        if (result == null) {
            throw new IllegalStateException("Redis에서 채팅 삭제 결과를 반환하지 않았습니다.");
        } else if (result.equals("NOT_FOUND")) {
            throw new IllegalArgumentException("채팅이 존재하지 않거나 해당 사용자의 채팅이 아닙니다.");
        } else if (result.equals("CORRUPT")) {
            throw new IllegalStateException("채팅 삭제 인덱스의 Redis 자료형이 올바르지 않습니다.");
        } else if (result.equals("DELETED")) {
            return Optional.empty();
        } else if (!result.startsWith("CANCELLED:")) {
            throw new IllegalStateException("Redis에서 예상하지 못한 채팅 삭제 결과를 반환했습니다: " + result);
        }
        return Optional.of(parsePositiveLong(
                result.substring("CANCELLED:".length()),
                "cancelledUserMessageId"
        ));
    }

    private List<String> reservationKeys(
            long userId,
            long mirrorChatId,
            long userMessageId,
            String clientMessageId
    ) {
        return List.of(
                MirrorRedisKeys.idempotency(userId, clientMessageId),
                MirrorRedisKeys.chatMeta(mirrorChatId),
                MirrorRedisKeys.userChats(userId),
                MirrorRedisKeys.chatMessages(mirrorChatId),
                MirrorRedisKeys.activeUserMessage(mirrorChatId),
                MirrorRedisKeys.generation(userMessageId),
                MirrorRedisKeys.GENERATION_PENDING_QUEUE,
                MirrorRedisKeys.chatGenerationMessages(mirrorChatId),
                MirrorRedisKeys.chatIdempotencyKeys(mirrorChatId)
        );
    }

    private String activeKeyForGeneration(long userMessageId) {
        MirrorGeneration generation = findByUserMessageId(userMessageId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Generation does not exist for USER message: " + userMessageId
                ));
        return MirrorRedisKeys.activeUserMessage(generation.mirrorChatId());
    }

    private MirrorGenerationReservation parseReservation(String result) {
        if (result == null) {
            throw new IllegalStateException("Redis returned no generation reservation result.");
        }
        if (result.equals("NOT_FOUND")) {
            throw new IllegalArgumentException("The chat does not exist or is not owned by the user.");
        }
        if (result.equals("CONFLICT")) {
            throw new IllegalStateException("A chat or USER message ID already exists.");
        }
        if (result.equals("CORRUPT")) {
            throw new IllegalStateException("A Mirror Redis key has an unexpected data type.");
        }

        int separator = result.indexOf(':');
        if (separator <= 0 || separator == result.length() - 1) {
            throw new IllegalStateException("Unexpected generation reservation result: " + result);
        }

        MirrorGenerationReservation.Status status = switch (result.substring(0, separator)) {
            case "CREATED" -> MirrorGenerationReservation.Status.CREATED;
            case "REPLAY" -> MirrorGenerationReservation.Status.REPLAY;
            case "BUSY" -> MirrorGenerationReservation.Status.BUSY;
            default -> throw new IllegalStateException("Unexpected generation reservation result: " + result);
        };
        return new MirrorGenerationReservation(
                status,
                parsePositiveLong(result.substring(separator + 1), "userMessageId")
        );
    }

    private long parseCompletion(String result) {
        if (result == null || result.equals("NOT_FOUND")) {
            throw new IllegalArgumentException("Generation does not exist.");
        }
        if (result.equals("INVALID_STATE")) {
            throw new IllegalStateException("Generation is not ready to complete.");
        }
        if (result.equals("LEASE_LOST")) {
            throw new IllegalStateException("Generation lease is missing or owned by another job.");
        }
        if (result.equals("CORRUPT")) {
            throw new IllegalStateException("A Mirror Redis key or completed generation is corrupt.");
        }
        if (!result.startsWith("CREATED:") && !result.startsWith("REPLAY:")) {
            throw new IllegalStateException("Unexpected generation completion result: " + result);
        }
        return parsePositiveLong(result.substring(result.indexOf(':') + 1), "answerMessageId");
    }

    private void validateReservation(long userId, MirrorChatMessage message, MirrorGeneration generation) {
        if (message.role() != MirrorMessageRole.USER) {
            throw new IllegalArgumentException("Only a USER message can identify an AI generation.");
        }
        if (message.messageId() != generation.userMessageId()
                || message.mirrorChatId() != generation.mirrorChatId()
                || userId != generation.userId()) {
            throw new IllegalArgumentException("Message and generation identifiers do not match.");
        }
        if (generation.status() != MirrorGenerationStatus.PENDING
                || generation.attempt() != 0
                || generation.createdAt() != message.createdAt()
                || generation.updatedAt() != message.createdAt()) {
            throw new IllegalArgumentException("A new generation must start as PENDING at the USER message time.");
        }
    }

    private String queuePayload(
            MirrorChatMessage message,
            MirrorGeneration generation,
            MirrorGenerationProfileSnapshot profile,
            List<MirrorChatMessage> history
    ) {
        MirrorGenerationQueueMessage queueMessage = new MirrorGenerationQueueMessage(
                message.messageId(),
                message.mirrorChatId(),
                generation.userId(),
                message.content(),
                profile,
                history.stream().map(MirrorGenerationHistoryMessage::from).toList()
        );
        try {
            return objectMapper.writeValueAsString(queueMessage);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Failed to serialize the Mirror generation queue message.", exception);
        }
    }

    private void validateNewChat(MirrorChatMeta meta, MirrorChatMessage firstMessage) {
        MirrorChatMeta expected = MirrorChatMeta.fromFirstMessage(
                meta.mirrorChatId(), meta.userId(), firstMessage.content(), firstMessage.createdAt()
        );
        if (!meta.equals(expected)) {
            throw new IllegalArgumentException("New chat metadata must be derived from the first USER message.");
        }
    }

    private void validateHistory(
            MirrorChatMessage currentMessage,
            List<MirrorChatMessage> history,
            boolean newChat
    ) {
        if (history == null) {
            throw new IllegalArgumentException("history is required.");
        }
        if (newChat && !history.isEmpty()) {
            throw new IllegalArgumentException("A new chat must enqueue an empty history.");
        }

        long previousCreatedAt = 0L;
        for (MirrorChatMessage historyMessage : history) {
            if (historyMessage == null) {
                throw new IllegalArgumentException("history cannot contain null messages.");
            }
            if (historyMessage.mirrorChatId() != currentMessage.mirrorChatId()) {
                throw new IllegalArgumentException("Every history message must belong to the current chat.");
            }
            if (historyMessage.messageId() == currentMessage.messageId()) {
                throw new IllegalArgumentException("history must exclude the current USER message.");
            }
            if (historyMessage.createdAt() < previousCreatedAt
                    || historyMessage.createdAt() > currentMessage.createdAt()) {
                throw new IllegalArgumentException("history must be chronological and precede the current message.");
            }
            previousCreatedAt = historyMessage.createdAt();
        }
    }

    private void requireAllowedTransition(MirrorGenerationStatus expected, MirrorGenerationStatus next) {
        if (expected == null || next == null
                || !ALLOWED_TRANSITIONS.getOrDefault(expected, Set.of()).contains(next)) {
            throw new IllegalArgumentException("Unsupported generation transition: " + expected + " -> " + next);
        }
    }

    private void requireTransitionSuccess(Long result) {
        if (result == null || result == 0L) {
            throw new IllegalArgumentException("Generation does not exist.");
        }
        if (result == -1L) {
            throw new IllegalStateException("Generation status changed concurrently.");
        }
        if (result == -2L) {
            throw new IllegalStateException("Generation lease is missing or owned by another job.");
        }
        if (result == -3L) {
            throw new IllegalArgumentException("updatedAt cannot move backwards.");
        }
        if (result != 1L) {
            throw new IllegalStateException("Unexpected Redis transition result: " + result);
        }
    }

    private MirrorGeneration toGeneration(Map<Object, Object> values) {
        return new MirrorGeneration(
                requiredLong(values, FIELD_CHAT_ID),
                requiredLong(values, FIELD_USER_ID),
                requiredLong(values, FIELD_USER_MESSAGE_ID),
                MirrorGenerationStatus.fromWireValue(requiredString(values, FIELD_STATUS)),
                Math.toIntExact(requiredLong(values, FIELD_ATTEMPT)),
                requiredLong(values, FIELD_CREATED_AT),
                requiredLong(values, FIELD_UPDATED_AT)
        );
    }

    private MirrorStoredStreamEvent toStoredEvent(MapRecord<String, Object, Object> record) {
        Map<Object, Object> values = record.getValue();
        MirrorStreamEvent.Type type = MirrorStreamEvent.Type.fromWireValue(
                requiredString(values, FIELD_EVENT_TYPE)
        );
        long createdAt = requiredLong(values, FIELD_CREATED_AT);

        MirrorStreamEvent event = switch (type) {
            case TOKEN -> MirrorStreamEvent.token(requiredString(values, FIELD_EVENT_DELTA), createdAt);
            case DONE -> MirrorStreamEvent.done(
                    requiredString(values, FIELD_EVENT_CONTENT),
                    requiredLong(values, FIELD_EVENT_MESSAGE_ID),
                    createdAt
            );
            case ERROR -> MirrorStreamEvent.error(
                    requiredString(values, FIELD_EVENT_ERROR_CODE),
                    requiredString(values, FIELD_EVENT_ERROR_MESSAGE),
                    createdAt
            );
            case HEARTBEAT -> throw new IllegalStateException("Persisted HEARTBEAT event is invalid.");
        };
        return new MirrorStoredStreamEvent(record.getId().getValue(), event);
    }

    private Optional<Long> optionalPositiveLong(String value, String field) {
        if (value == null) {
            return Optional.empty();
        }
        return Optional.of(parsePositiveLong(value, field));
    }

    private long requiredLong(Map<Object, Object> values, String field) {
        return parsePositiveOrZeroLong(requiredString(values, field), field);
    }

    private String requiredString(Map<Object, Object> values, String field) {
        Object value = values.get(field);
        if (value == null || value.toString().isBlank()) {
            throw new IllegalStateException("Required Redis generation field is missing: " + field);
        }
        return value.toString();
    }

    private long parsePositiveLong(String value, String field) {
        long parsed = parsePositiveOrZeroLong(value, field);
        if (parsed <= 0) {
            throw new IllegalStateException(field + " must be positive.");
        }
        return parsed;
    }

    private long parsePositiveOrZeroLong(String value, String field) {
        try {
            long parsed = Long.parseLong(value);
            if (parsed < 0) {
                throw new IllegalStateException(field + " cannot be negative.");
            }
            return parsed;
        } catch (NumberFormatException exception) {
            throw new IllegalStateException("Invalid numeric Redis field: " + field, exception);
        }
    }

    private String nullable(String value) {
        return value == null ? "" : value;
    }

    private String millis(java.time.Duration duration) {
        return Long.toString(duration.toMillis());
    }
}
