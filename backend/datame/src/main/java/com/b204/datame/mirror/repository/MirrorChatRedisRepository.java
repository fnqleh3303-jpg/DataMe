package com.b204.datame.mirror.repository;

import com.b204.datame.mirror.domain.MirrorChatMessage;
import com.b204.datame.mirror.domain.MirrorChatMeta;
import com.b204.datame.mirror.domain.MirrorChatSummary;
import com.b204.datame.mirror.domain.MirrorMessageRole;
import com.b204.datame.mirror.redis.MirrorRedisKeys;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.connection.Limit;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * 채팅 읽기·쓰기를 담당하는 저수준 저장소다.
 *
 * <p>MIRROR-002/005의 USER 메시지 명령은 메시지 저장·멱등성·활성 임대 생성·큐 등록을
 * 원자적으로 유지하기 위해 {@link MirrorGenerationRedisRepository}를 사용해야 한다.
 * 이 저장소는 채팅 조회, AI 메시지 추가, 읽음 상태 갱신을 담당한다.</p>
 */
@Repository
@RequiredArgsConstructor
public class MirrorChatRedisRepository {

    private static final String FIELD_USER_ID = "userId";
    private static final String FIELD_TITLE = "title";
    private static final String FIELD_CREATED_AT = "createdAt";
    private static final String FIELD_LAST_VIEWED_AT = "lastViewedAt";

    private static final String FIELD_MESSAGE_ID = "messageId";
    private static final String FIELD_ROLE = "role";
    private static final String FIELD_CONTENT = "content";
    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_MESSAGE_PAGE_SIZE = 200;
    private static final int MAX_GENERATION_HISTORY_SIZE = 10;

    private static final DefaultRedisScript<Long> CREATE_CHAT_SCRIPT =
            new DefaultRedisScript<>(
                    """
                    local metaType = redis.call('TYPE', KEYS[1]).ok
                    local indexType = redis.call('TYPE', KEYS[2]).ok
                    local messageType = redis.call('TYPE', KEYS[3]).ok

                    if metaType ~= 'none' or messageType ~= 'none' then
                        return -1
                    end
                    if indexType ~= 'none' and indexType ~= 'zset' then
                        return -2
                    end

                    redis.call('HSET', KEYS[1],
                        'userId', ARGV[1],
                        'title', ARGV[2],
                        'createdAt', ARGV[3],
                        'lastViewedAt', ARGV[4])
                    redis.call('XADD', KEYS[3], '*',
                        'messageId', ARGV[5],
                        'role', ARGV[6],
                        'content', ARGV[7],
                        'createdAt', ARGV[8])
                    redis.call('ZADD', KEYS[2], ARGV[8], ARGV[9])
                    return 1
                    """,
                    Long.class
            );

    private static final DefaultRedisScript<Long> APPEND_MESSAGE_SCRIPT =
            new DefaultRedisScript<>(
                    """
                    local metaType = redis.call('TYPE', KEYS[1]).ok
                    if metaType == 'none' then
                        return 0
                    end
                    if metaType ~= 'hash' then
                        return -2
                    end
                    if redis.call('HGET', KEYS[1], 'userId') ~= ARGV[1] then
                        return 0
                    end

                    local indexType = redis.call('TYPE', KEYS[2]).ok
                    local messageType = redis.call('TYPE', KEYS[3]).ok
                    if (indexType ~= 'none' and indexType ~= 'zset')
                        or (messageType ~= 'none' and messageType ~= 'stream') then
                        return -2
                    end

                    redis.call('XADD', KEYS[3], '*',
                        'messageId', ARGV[2],
                        'role', ARGV[3],
                        'content', ARGV[4],
                        'createdAt', ARGV[5])

                    local messageAt = tonumber(ARGV[5])
                    local previousScore = tonumber(redis.call('ZSCORE', KEYS[2], ARGV[6]) or '0')
                    local latestAt = math.max(messageAt, previousScore)
                    redis.call('ZADD', KEYS[2], latestAt, ARGV[6])

                    if ARGV[7] == '1' then
                        local previousViewedAt = tonumber(redis.call('HGET', KEYS[1], 'lastViewedAt') or '0')
                        redis.call('HSET', KEYS[1], 'lastViewedAt', math.max(previousViewedAt, latestAt))
                    end
                    return 1
                    """,
                    Long.class
            );

    private static final DefaultRedisScript<Long> MARK_VIEWED_SCRIPT =
            new DefaultRedisScript<>(
                    """
                    if redis.call('TYPE', KEYS[1]).ok ~= 'hash'
                        or redis.call('HGET', KEYS[1], 'userId') ~= ARGV[1] then
                        return -1
                    end

                    local lastMessageAt = redis.call('ZSCORE', KEYS[2], ARGV[2])
                    if not lastMessageAt then
                        return -2
                    end

                    local previousViewedAt = tonumber(redis.call('HGET', KEYS[1], 'lastViewedAt') or '0')
                    local viewedAt = math.max(previousViewedAt, tonumber(lastMessageAt))
                    redis.call('HSET', KEYS[1], 'lastViewedAt', viewedAt)
                    return viewedAt
                    """,
                    Long.class
            );

    /*
     * 상세 응답에 실제로 포함한 마지막 메시지 시각까지만 읽음 처리한다.
     * 조회 직후 새 AI 메시지가 도착해 ZSET 점수가 더 커져도 그 메시지를 미리 읽음 처리하지 않는다.
     */
    private static final DefaultRedisScript<Long> MARK_VIEWED_THROUGH_SCRIPT =
            new DefaultRedisScript<>(
                    """
                    if redis.call('TYPE', KEYS[1]).ok ~= 'hash'
                        or redis.call('HGET', KEYS[1], 'userId') ~= ARGV[1] then
                        return -1
                    end

                    local lastMessageAt = tonumber(redis.call('ZSCORE', KEYS[2], ARGV[2]) or '')
                    local requestedViewedAt = tonumber(ARGV[3])
                    if not lastMessageAt then
                        return -2
                    end
                    if not requestedViewedAt or requestedViewedAt <= 0 then
                        return -3
                    end

                    local previousViewedAt = tonumber(redis.call('HGET', KEYS[1], 'lastViewedAt') or '0')
                    local viewedAt = math.max(previousViewedAt, math.min(requestedViewedAt, lastMessageAt))
                    redis.call('HSET', KEYS[1], 'lastViewedAt', viewedAt)
                    return viewedAt
                    """,
                    Long.class
            );

    private final StringRedisTemplate redisTemplate;

    public long nextChatId() {
        return nextId(MirrorRedisKeys.CHAT_ID_SEQUENCE, "chat");
    }

    public long nextMessageId() {
        return nextId(MirrorRedisKeys.MESSAGE_ID_SEQUENCE, "message");
    }

    /** 저장소 테스트와 마이그레이션용 내부 명령이며 API 명령은 생성 작업 저장소를 사용한다. */
    void createWithFirstMessage(MirrorChatMeta meta, MirrorChatMessage firstMessage) {
        validateFirstMessage(meta, firstMessage);

        Long result = redisTemplate.execute(
                CREATE_CHAT_SCRIPT,
                List.of(
                        MirrorRedisKeys.chatMeta(meta.mirrorChatId()),
                        MirrorRedisKeys.userChats(meta.userId()),
                        MirrorRedisKeys.chatMessages(meta.mirrorChatId())
                ),
                Long.toString(meta.userId()),
                meta.title(),
                Long.toString(meta.createdAt()),
                Long.toString(meta.lastViewedAt()),
                Long.toString(firstMessage.messageId()),
                firstMessage.role().wireValue(),
                firstMessage.content(),
                Long.toString(firstMessage.createdAt()),
                Long.toString(meta.mirrorChatId())
        );

        requireSuccessfulWrite(result, "create chat");
    }

    /** 내부 명령이며 API에서는 AI 작업 예약까지 원자적으로 처리해야 한다. */
    void appendUserMessage(long userId, MirrorChatMessage message) {
        requireRole(message, MirrorMessageRole.USER);
        appendMessage(userId, message, true);
    }

    /**
     * 완료된 AI 답변을 추가한다. chatActive가 true이면 전달 시 lastViewedAt도 갱신한다.
     * lastMessageAt은 활성 화면 여부와 관계없이 ZSET 점수로 항상 갱신한다.
     */
    void appendAiMessage(long userId, MirrorChatMessage message, boolean chatActive) {
        requireRole(message, MirrorMessageRole.AI);
        appendMessage(userId, message, chatActive);
    }

    /** 현재 채팅 ZSET 점수가 나타내는 시점까지 모든 메시지를 읽음 처리한다. */
    public long markViewed(long mirrorChatId, long userId) {
        Long result = redisTemplate.execute(
                MARK_VIEWED_SCRIPT,
                List.of(
                        MirrorRedisKeys.chatMeta(mirrorChatId),
                        MirrorRedisKeys.userChats(userId)
                ),
                Long.toString(userId),
                Long.toString(mirrorChatId)
        );

        if (result == null) {
            throw new IllegalStateException("Redis returned no result while marking a chat as viewed.");
        }
        if (result == -1L) {
            throw new IllegalArgumentException("The chat does not exist or is not owned by the user.");
        }
        if (result == -2L) {
            throw new IllegalStateException("The chat index is missing or corrupt.");
        }
        return result;
    }

    /**
     * 상세 응답에 포함된 {@code readThroughAt}까지만 읽음 시각을 전진시킨다.
     * 오래된 페이지를 다시 읽더라도 기존 lastViewedAt은 뒤로 이동하지 않는다.
     */
    public long markViewedThrough(long mirrorChatId, long userId, long readThroughAt) {
        if (readThroughAt <= 0) {
            throw new IllegalArgumentException("readThroughAt은 양수여야 합니다.");
        }

        Long result = redisTemplate.execute(
                MARK_VIEWED_THROUGH_SCRIPT,
                List.of(
                        MirrorRedisKeys.chatMeta(mirrorChatId),
                        MirrorRedisKeys.userChats(userId)
                ),
                Long.toString(userId),
                Long.toString(mirrorChatId),
                Long.toString(readThroughAt)
        );

        if (result == null) {
            throw new IllegalStateException("Redis returned no result while marking a chat as viewed.");
        }
        if (result == -1L) {
            throw new IllegalArgumentException("The chat does not exist or is not owned by the user.");
        }
        if (result == -2L) {
            throw new IllegalStateException("The chat index is missing or corrupt.");
        }
        if (result == -3L) {
            throw new IllegalArgumentException("readThroughAt must be positive.");
        }
        return result;
    }

    public Optional<MirrorChatMeta> findById(long mirrorChatId) {
        Map<Object, Object> values = redisTemplate.opsForHash()
                .entries(MirrorRedisKeys.chatMeta(mirrorChatId));

        if (values.isEmpty()) {
            return Optional.empty();
        }

        return Optional.of(toMeta(mirrorChatId, values));
    }

    public Optional<MirrorChatMeta> findOwnedBy(long mirrorChatId, long userId) {
        return findById(mirrorChatId)
                .filter(meta -> meta.userId() == userId);
    }

    public boolean existsOwnedBy(long mirrorChatId, long userId) {
        return findOwnedBy(mirrorChatId, userId).isPresent();
    }

    public List<MirrorChatSummary> findRecentByUserId(long userId, long offset, int limit) {
        validatePage(offset, limit, MAX_PAGE_SIZE);

        long end = Math.addExact(offset, limit - 1L);
        Set<ZSetOperations.TypedTuple<String>> tuples = redisTemplate.opsForZSet()
                .reverseRangeWithScores(MirrorRedisKeys.userChats(userId), offset, end);

        if (tuples == null || tuples.isEmpty()) {
            return List.of();
        }

        List<MirrorChatSummary> summaries = new ArrayList<>(tuples.size());
        for (ZSetOperations.TypedTuple<String> tuple : tuples) {
            String value = tuple.getValue();
            Double score = tuple.getScore();
            if (value == null || score == null) {
                continue;
            }

            long mirrorChatId = parseLong(value, "mirrorChatId");
            long lastMessageAt = score.longValue();
            findOwnedBy(mirrorChatId, userId)
                    .map(meta -> new MirrorChatSummary(meta, lastMessageAt))
                    .ifPresent(summaries::add);
        }

        return List.copyOf(summaries);
    }

    public List<MirrorChatMessage> findMessages(
            long mirrorChatId,
            long userId,
            long offset,
            int limit
    ) {
        validatePage(offset, limit, MAX_MESSAGE_PAGE_SIZE);
        if (findOwnedBy(mirrorChatId, userId).isEmpty()) {
            return List.of();
        }

        List<MapRecord<String, Object, Object>> records = redisTemplate.opsForStream()
                .range(
                        MirrorRedisKeys.chatMessages(mirrorChatId),
                        Range.unbounded(),
                        Limit.limit().offset(Math.toIntExact(offset)).count(limit)
                );

        if (records == null || records.isEmpty()) {
            return List.of();
        }

        return records.stream()
                .map(record -> toMessage(mirrorChatId, record.getValue()))
                .toList();
    }

    /**
     * 상세 화면에 보여줄 메시지를 최신 항목 기준으로 페이지 조회한다.
     * Redis는 최신순으로 읽고, 응답은 화면 표시 순서인 과거부터 현재 순서로 되돌린다.
     */
    public List<MirrorChatMessage> findRecentMessagePage(
            long mirrorChatId,
            long userId,
            long offset,
            int limit
    ) {
        validatePage(offset, limit, MAX_MESSAGE_PAGE_SIZE);
        if (findOwnedBy(mirrorChatId, userId).isEmpty()) {
            return List.of();
        }

        List<MapRecord<String, Object, Object>> records = redisTemplate.opsForStream()
                .reverseRange(
                        MirrorRedisKeys.chatMessages(mirrorChatId),
                        Range.unbounded(),
                        Limit.limit().offset(Math.toIntExact(offset)).count(limit)
                );

        if (records == null || records.isEmpty()) {
            return List.of();
        }

        List<MirrorChatMessage> messages = new ArrayList<>(records.size());
        for (MapRecord<String, Object, Object> record : records) {
            messages.add(toMessage(mirrorChatId, record.getValue()));
        }
        Collections.reverse(messages);
        return List.copyOf(messages);
    }

    /**
     * AI 큐 스냅샷에 포함할 직전 대화를 조회한다.
     *
     * <p>Redis XREVRANGE는 최신 메시지부터 반환하므로 프롬프트의 대화 순서를 보존하도록
     * 과거부터 현재 순서로 뒤집는다. 현재 USER 메시지를 원자적으로 접수하기 전에 호출해야
     * 같은 질문이 {@code history}와 {@code question}에 중복되지 않는다.</p>
     */
    public List<MirrorChatMessage> findRecentMessages(
            long mirrorChatId,
            long userId,
            int limit
    ) {
        if (limit < 1 || limit > MAX_GENERATION_HISTORY_SIZE) {
            throw new IllegalArgumentException("history limit must be between 1 and 10.");
        }
        if (findOwnedBy(mirrorChatId, userId).isEmpty()) {
            return List.of();
        }

        List<MapRecord<String, Object, Object>> records = redisTemplate.opsForStream()
                .reverseRange(
                        MirrorRedisKeys.chatMessages(mirrorChatId),
                        Range.unbounded(),
                        Limit.limit().count(limit)
                );
        if (records == null || records.isEmpty()) {
            return List.of();
        }

        List<MirrorChatMessage> messages = new ArrayList<>(records.size());
        for (MapRecord<String, Object, Object> record : records) {
            messages.add(toMessage(mirrorChatId, record.getValue()));
        }
        Collections.reverse(messages);
        return List.copyOf(messages);
    }

    private long nextId(String key, String target) {
        Long id = redisTemplate.opsForValue().increment(key);
        if (id == null || id <= 0) {
            throw new IllegalStateException("Failed to issue a " + target + " ID.");
        }
        return id;
    }

    private void appendMessage(long userId, MirrorChatMessage message, boolean updateLastViewedAt) {
        Long result = redisTemplate.execute(
                APPEND_MESSAGE_SCRIPT,
                List.of(
                        MirrorRedisKeys.chatMeta(message.mirrorChatId()),
                        MirrorRedisKeys.userChats(userId),
                        MirrorRedisKeys.chatMessages(message.mirrorChatId())
                ),
                Long.toString(userId),
                Long.toString(message.messageId()),
                message.role().wireValue(),
                message.content(),
                Long.toString(message.createdAt()),
                Long.toString(message.mirrorChatId()),
                updateLastViewedAt ? "1" : "0"
        );

        requireSuccessfulWrite(result, "append message");
    }

    private void validateFirstMessage(MirrorChatMeta meta, MirrorChatMessage firstMessage) {
        if (meta.mirrorChatId() != firstMessage.mirrorChatId()) {
            throw new IllegalArgumentException("The chat and first message IDs do not match.");
        }
        requireRole(firstMessage, MirrorMessageRole.USER);
        if (meta.createdAt() != firstMessage.createdAt()
                || meta.lastViewedAt() != firstMessage.createdAt()) {
            throw new IllegalArgumentException(
                    "A new chat must use the first message time for createdAt and lastViewedAt."
            );
        }

        String expectedTitle = MirrorChatMeta.fromFirstMessage(
                meta.mirrorChatId(),
                meta.userId(),
                firstMessage.content(),
                firstMessage.createdAt()
        ).title();
        if (!meta.title().equals(expectedTitle)) {
            throw new IllegalArgumentException("The chat title must be derived from the first message.");
        }
    }

    private void requireRole(MirrorChatMessage message, MirrorMessageRole expected) {
        if (message.role() != expected) {
            throw new IllegalArgumentException("Expected message role: " + expected.wireValue());
        }
    }

    private void requireSuccessfulWrite(Long result, String operation) {
        if (result == null) {
            throw new IllegalStateException("Redis returned no result while attempting to " + operation + ".");
        }
        if (result == 0L) {
            throw new IllegalArgumentException("The chat does not exist or is not owned by the user.");
        }
        if (result == -1L) {
            throw new IllegalStateException("The chat already exists.");
        }
        if (result == -2L) {
            throw new IllegalStateException("A Redis chat key has an unexpected data type.");
        }
        if (result != 1L) {
            throw new IllegalStateException("Unexpected Redis result while attempting to " + operation + ".");
        }
    }

    private void validatePage(long offset, int limit, int maxLimit) {
        if (offset < 0 || offset > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("offset must be between 0 and Integer.MAX_VALUE.");
        }
        if (limit <= 0 || limit > maxLimit) {
            throw new IllegalArgumentException("limit must be between 1 and " + maxLimit + ".");
        }
    }

    private MirrorChatMeta toMeta(long mirrorChatId, Map<Object, Object> values) {
        return new MirrorChatMeta(
                mirrorChatId,
                requiredLong(values, FIELD_USER_ID),
                requiredString(values, FIELD_TITLE),
                requiredLong(values, FIELD_CREATED_AT),
                requiredLong(values, FIELD_LAST_VIEWED_AT)
        );
    }

    private MirrorChatMessage toMessage(long mirrorChatId, Map<Object, Object> values) {
        return new MirrorChatMessage(
                requiredLong(values, FIELD_MESSAGE_ID),
                mirrorChatId,
                MirrorMessageRole.fromWireValue(requiredString(values, FIELD_ROLE)),
                requiredString(values, FIELD_CONTENT),
                requiredLong(values, FIELD_CREATED_AT)
        );
    }

    private long requiredLong(Map<Object, Object> values, String field) {
        return parseLong(requiredString(values, field), field);
    }

    private String requiredString(Map<Object, Object> values, String field) {
        Object value = values.get(field);
        if (value == null || value.toString().isBlank()) {
            throw new IllegalStateException("A required Redis chat field is missing or invalid: " + field);
        }
        return value.toString();
    }

    private long parseLong(String value, String field) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw new IllegalStateException("Failed to parse a numeric Redis field: " + field, exception);
        }
    }

}
