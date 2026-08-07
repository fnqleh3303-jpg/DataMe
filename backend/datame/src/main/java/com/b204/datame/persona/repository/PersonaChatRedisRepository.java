package com.b204.datame.persona.repository;

import com.b204.datame.persona.domain.PersonaChatMessage;
import com.b204.datame.persona.domain.PersonaMessageReservation;
import com.b204.datame.persona.domain.PersonaMessageRole;
import com.b204.datame.persona.redis.PersonaRedisKeys;
import com.b204.datame.persona.redis.PersonaRedisProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.connection.Limit;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 친구 AI 대화의 메시지 저장과 응답 생성 임대를 담당하는 Redis 저장소다.
 *
 * <p>대화의 존재와 소유권은 MySQL {@code persona_chat}이 판단한다. 이 저장소의 Lua는 대화 행을 볼
 * 수 없으므로 소유권을 검사하지 않는다. 호출하는 서비스가 방문자 소유 여부를 먼저 확인해야 한다.</p>
 *
 * <p>방문자 메시지 저장과 임대 획득은 반드시 한 번에 일어나야 한다. 둘을 나누면 임대 없이 메시지만
 * 남거나, 메시지 없이 임대만 남아 대화가 영구히 BUSY로 굳는 구간이 생긴다.</p>
 */
@Repository
@RequiredArgsConstructor
public class PersonaChatRedisRepository {

    private static final String FIELD_MESSAGE_ID = "messageId";
    private static final String FIELD_ROLE = "role";
    private static final String FIELD_CONTENT = "content";
    private static final String FIELD_CREATED_AT = "createdAt";
    private static final String MESSAGE_ID_INDEX_COMPLETE_MARKER = "__complete__";

    /** AI 요청의 {@code history}는 계약상 10건까지다. 이 상한은 그 계약을 지키려는 것이다. */
    private static final int MAX_HISTORY_SIZE = 10;

    /** 상세 조회 한 번에 내보낼 메시지 상한이다. AI 이력과 목적이 달라 값을 따로 둔다. */
    private static final int MAX_DETAIL_SIZE = 200;

    /*
     * PERSONA-006 접수의 원자 경계다.
     * 재시도 판정 -> 진행 중 여부 -> 방문자 메시지 저장 -> 임대 -> 멱등성 키와 색인.
     *
     * 재시도와 진행 중 판정을 XADD보다 앞에 두어 같은 요청이 메시지를 두 번 남기지 못하게 한다.
     */
    private static final DefaultRedisScript<String> ACCEPT_USER_MESSAGE_SCRIPT =
            new DefaultRedisScript<>(
                    """
                    local replay = redis.call('GET', KEYS[1])
                    if replay then return 'REPLAY:' .. replay end

                    local active = redis.call('GET', KEYS[2])
                    if active then return 'BUSY:' .. active end

                    local messageType = redis.call('TYPE', KEYS[3]).ok
                    local indexType = redis.call('TYPE', KEYS[4]).ok
                    local messageIdIndexType = redis.call('TYPE', KEYS[5]).ok
                    if (messageType ~= 'none' and messageType ~= 'stream')
                        or (indexType ~= 'none' and indexType ~= 'set')
                        or (messageIdIndexType ~= 'none' and messageIdIndexType ~= 'set') then
                        return 'CORRUPT'
                    end

                    if messageType == 'none' then
                        redis.call('SADD', KEYS[5], '__complete__')
                    end

                    redis.call('XADD', KEYS[3], '*',
                        'messageId', ARGV[1],
                        'role', 'user',
                        'content', ARGV[2],
                        'createdAt', ARGV[3])

                    redis.call('SET', KEYS[2], ARGV[1], 'PX', ARGV[4])
                    redis.call('SET', KEYS[1], ARGV[1], 'PX', ARGV[5])
                    redis.call('SADD', KEYS[4], KEYS[1])
                    redis.call('SADD', KEYS[5], ARGV[1])
                    return 'CREATED:' .. ARGV[1]
                    """,
                    String.class
            );

    /*
     * 완성된 답변 저장과 임대 해제를 한 번에 처리한다.
     *
     * 임대가 아직 이 방문자 메시지를 가리킬 때만 저장한다. 임대가 사라졌거나 다른 메시지로
     * 넘어갔다면 대화가 삭제되었거나 임대가 만료된 뒤 다른 요청이 접수된 상황이므로, 뒤늦게
     * 도착한 답변을 저장하지 않는다. 두 번 호출해도 두 번째는 임대가 없어 저장되지 않는다.
     */
    private static final DefaultRedisScript<String> COMPLETE_WITH_ANSWER_SCRIPT =
            new DefaultRedisScript<>(
                    """
                    if redis.call('GET', KEYS[1]) ~= ARGV[1] then return 'LEASE_LOST' end
                    if redis.call('TYPE', KEYS[2]).ok ~= 'stream' then return 'CORRUPT' end
                    local messageIdIndexType = redis.call('TYPE', KEYS[3]).ok
                    if messageIdIndexType ~= 'none' and messageIdIndexType ~= 'set' then return 'CORRUPT' end

                    redis.call('XADD', KEYS[2], '*',
                        'messageId', ARGV[2],
                        'role', 'ai',
                        'content', ARGV[3],
                        'createdAt', ARGV[4])
                    redis.call('SADD', KEYS[3], ARGV[2])
                    redis.call('DEL', KEYS[1])
                    return 'SAVED'
                    """,
                    String.class
            );

    /* 자신이 잡은 임대만 해제한다. 만료 뒤 다른 요청이 잡은 임대를 빼앗지 않는다. */
    private static final DefaultRedisScript<Long> RELEASE_LEASE_SCRIPT =
            new DefaultRedisScript<>(
                    """
                    if redis.call('GET', KEYS[1]) ~= ARGV[1] then return 0 end
                    redis.call('DEL', KEYS[1])
                    return 1
                    """,
                    Long.class
            );

    /** 채팅별 멱등성 키를 포함한 Persona 채팅 데이터를 원자적으로 삭제한다. */
    private static final DefaultRedisScript<Long> DELETE_CHAT_SCRIPT =
            new DefaultRedisScript<>(
                    """
                    local indexType = redis.call('TYPE', KEYS[4]).ok
                    if indexType ~= 'none' and indexType ~= 'set' then return -1 end

                    local idempotencyKeys = redis.call('SMEMBERS', KEYS[4])
                    for _, idempotencyKey in ipairs(idempotencyKeys) do
                        redis.call('DEL', idempotencyKey)
                    end

                    return redis.call('DEL', KEYS[1], KEYS[2], KEYS[3], KEYS[4])
                    """,
                    Long.class
            );

    private final StringRedisTemplate redisTemplate;
    private final PersonaRedisProperties properties;

    public long nextMessageId() {
        Long id = redisTemplate.opsForValue().increment(PersonaRedisKeys.MESSAGE_ID_SEQUENCE);
        if (id == null || id <= 0) {
            throw new IllegalStateException("메시지 ID 발급에 실패했습니다.");
        }
        return id;
    }

    /**
     * 방문자 메시지를 저장하고 이 대화의 응답 생성 임대를 잡는다.
     *
     * <p>대화의 존재와 소유권은 검사하지 않는다. 호출 전에 MySQL에서 확인해야 한다.</p>
     *
     * @param idempotencyKey 방문자별로 유일한 재시도 판정 키
     * @return CREATED면 스트림을 열 수 있고, REPLAY·BUSY면 메시지를 저장하지 않았다
     */
    public PersonaMessageReservation acceptUserMessage(
            PersonaChatMessage userMessage,
            long visitorId,
            String idempotencyKey
    ) {
        requireRole(userMessage, PersonaMessageRole.USER);

        String result = redisTemplate.execute(
                ACCEPT_USER_MESSAGE_SCRIPT,
                List.of(
                        PersonaRedisKeys.idempotency(visitorId, idempotencyKey),
                        PersonaRedisKeys.activeUserMessage(userMessage.personaChatId()),
                        PersonaRedisKeys.chatMessages(userMessage.personaChatId()),
                        PersonaRedisKeys.chatIdempotencyKeys(userMessage.personaChatId()),
                        PersonaRedisKeys.chatMessageIds(userMessage.personaChatId())
                ),
                Long.toString(userMessage.messageId()),
                userMessage.content(),
                Long.toString(userMessage.createdAt()),
                millis(properties.activeGenerationTtl()),
                millis(properties.idempotencyTtl())
        );
        return parseReservation(result);
    }

    /**
     * 완성된 답변을 저장하고 임대를 해제한다.
     *
     * <p>임대를 잃은 상태에서 호출되면 저장하지 않고 false를 반환한다. 스트림을 소비하는 쪽은 이
     * 결과로 답변이 버려졌는지 알 수 있다.</p>
     *
     * @return 저장했으면 true, 임대를 잃어 버렸으면 false
     */
    public boolean completeWithAnswer(long userMessageId, PersonaChatMessage aiMessage) {
        requireRole(aiMessage, PersonaMessageRole.AI);
        requirePositive(userMessageId, "userMessageId");

        String result = redisTemplate.execute(
                COMPLETE_WITH_ANSWER_SCRIPT,
                List.of(
                        PersonaRedisKeys.activeUserMessage(aiMessage.personaChatId()),
                        PersonaRedisKeys.chatMessages(aiMessage.personaChatId()),
                        PersonaRedisKeys.chatMessageIds(aiMessage.personaChatId())
                ),
                Long.toString(userMessageId),
                Long.toString(aiMessage.messageId()),
                aiMessage.content(),
                Long.toString(aiMessage.createdAt())
        );

        if (result == null) {
            throw new IllegalStateException("Redis에서 답변 저장 결과를 반환하지 않았습니다.");
        }
        return switch (result) {
            case "SAVED" -> true;
            case "LEASE_LOST" -> false;
            case "CORRUPT" -> throw new IllegalStateException("대화 메시지 키의 자료형이 올바르지 않습니다.");
            default -> throw new IllegalStateException("Redis에서 예상하지 못한 답변 저장 결과를 반환했습니다: " + result);
        };
    }

    /**
     * 생성이 실패해 답변을 저장하지 못한 경우 임대만 해제한다.
     *
     * <p>방문자 메시지와 멱등성 키는 남긴다. 메시지는 이미 대화 이력의 일부이고, 멱등성 키를
     * 지우면 같은 키로 재요청한 사람이 같은 질문을 한 번 더 저장하게 된다.</p>
     */
    public boolean releaseLease(long personaChatId, long userMessageId) {
        requirePositive(userMessageId, "userMessageId");

        Long result = redisTemplate.execute(
                RELEASE_LEASE_SCRIPT,
                List.of(PersonaRedisKeys.activeUserMessage(personaChatId)),
                Long.toString(userMessageId)
        );
        return result != null && result == 1L;
    }

    /**
     * Persona 채팅의 메시지, 메시지 ID 인덱스, 활성 lease와 멱등성 키를 모두 삭제한다.
     * 이미 삭제된 채팅에 다시 호출해도 성공한다.
     */
    public void deleteChat(long personaChatId) {
        Long result = redisTemplate.execute(
                DELETE_CHAT_SCRIPT,
                List.of(
                        PersonaRedisKeys.chatMessages(personaChatId),
                        PersonaRedisKeys.chatMessageIds(personaChatId),
                        PersonaRedisKeys.activeUserMessage(personaChatId),
                        PersonaRedisKeys.chatIdempotencyKeys(personaChatId)
                )
        );

        if (result == null) {
            throw new IllegalStateException("Redis에서 Persona 채팅 삭제 결과를 반환하지 않았습니다.");
        }
        if (result < 0) {
            throw new IllegalStateException("Persona 채팅 멱등성 인덱스 자료형이 올바르지 않습니다.");
        }
    }

    /**
     * 이 방문자 메시지가 아직 대화의 임대를 갖고 있는지 확인한다.
     *
     * <p>스트림 소비를 계속할지 판단하는 근거다. 대화가 삭제되면 임대 키가 사라지므로 별도 취소
     * 마커 없이 중단을 감지할 수 있다.</p>
     */
    public boolean holdsLease(long personaChatId, long userMessageId) {
        String active = redisTemplate.opsForValue()
                .get(PersonaRedisKeys.activeUserMessage(personaChatId));
        return active != null && active.equals(Long.toString(userMessageId));
    }

    /**
     * AI 요청에 실을 직전 대화를 조회한다.
     *
     * <p>Redis XREVRANGE는 최신 메시지부터 반환하므로 프롬프트의 대화 순서를 보존하도록 과거부터
     * 현재 순서로 뒤집는다. 현재 방문자 메시지를 접수하기 전에 호출해야 같은 질문이
     * {@code history}와 {@code question}에 중복되지 않는다.</p>
     */
    public List<PersonaChatMessage> findRecentMessages(long personaChatId, int limit) {
        if (limit < 1 || limit > MAX_HISTORY_SIZE) {
            throw new IllegalArgumentException("대화 이력 조회 개수는 1 이상 " + MAX_HISTORY_SIZE + " 이하여야 합니다.");
        }
        return readLatestInOrder(personaChatId, limit);
    }

    /**
     * 상세 화면에 그릴 메시지를 조회한다. PERSONA-005가 쓴다.
     *
     * <p>{@link #findRecentMessages}와 읽는 방식은 같고 상한만 다르다. 그쪽은 AI 요청의
     * {@code history}를 만드는 용도라 계약에 맞춰 10건으로 묶여 있어 화면에 쓸 수 없다.</p>
     *
     * <p>커서를 받지 않는다. 최신 {@code limit}건을 주고 끝낸다. 대화가 그보다 길어지는 경우가
     * 실제로 생기면 STREAM entry ID를 커서로 쓰는 방식을 따로 설계한다.</p>
     */
    public List<PersonaChatMessage> findMessages(long personaChatId, int limit) {
        if (limit < 1 || limit > MAX_DETAIL_SIZE) {
            throw new IllegalArgumentException("메시지 조회 개수는 1 이상 " + MAX_DETAIL_SIZE + " 이하여야 합니다.");
        }
        return readLatestInOrder(personaChatId, limit);
    }

    /**
     * 진행 중인 응답의 방문자 메시지 ID를 읽는다.
     *
     * <p>{@link #holdsLease}와 같은 키를 보지만 묻는 것이 다르다. 그쪽은 "내가 아직 임대를 쥐고
     * 있나"를 확인하고, 이쪽은 "누구의 답변을 만들고 있나"를 가져온다.</p>
     *
     * <p>값이 있으면 그 질문의 답변은 아직 STREAM에 없다. 상세 조회가 이 값을 함께 내려주지 않으면
     * 화면에서 마지막 질문이 답변 없이 끝난 것처럼 보인다.</p>
     */
    public Optional<Long> findActiveUserMessageId(long personaChatId) {
        String active = redisTemplate.opsForValue()
                .get(PersonaRedisKeys.activeUserMessage(personaChatId));
        if (active == null) {
            return Optional.empty();
        }
        return Optional.of(parseLong(active, "activeUserMessageId"));
    }

    /**
     * 공개 범위의 양 끝 메시지가 모두 해당 대화에 저장되어 있는지 확인한다.
     * 기존 데이터에 messageId 인덱스가 없으면 Stream을 한 번 읽어 인덱스를 지연 생성한다.
     */
    public boolean containsMessageRange(long personaChatId, long startMessageId, long endMessageId) {
        requirePositive(personaChatId, "personaChatId");
        requirePositive(startMessageId, "startMessageId");
        requirePositive(endMessageId, "endMessageId");
        if (startMessageId > endMessageId) {
            return false;
        }

        String messageIdIndexKey = PersonaRedisKeys.chatMessageIds(personaChatId);
        Boolean indexComplete = redisTemplate.opsForSet()
                .isMember(messageIdIndexKey, MESSAGE_ID_INDEX_COMPLETE_MARKER);
        if (!Boolean.TRUE.equals(indexComplete)) {
            backfillMessageIdIndex(personaChatId, messageIdIndexKey);
        }

        Boolean containsStart = redisTemplate.opsForSet()
                .isMember(messageIdIndexKey, Long.toString(startMessageId));
        Boolean containsEnd = redisTemplate.opsForSet()
                .isMember(messageIdIndexKey, Long.toString(endMessageId));
        return Boolean.TRUE.equals(containsStart) && Boolean.TRUE.equals(containsEnd);
    }

    /**
     * 해당 대화 Stream에서 시작 메시지부터 끝 메시지까지 원본 순서대로 읽는다.
     *
     * <p>애플리케이션 messageId는 모든 Persona 대화가 공유하는 전역 시퀀스이므로 단순 숫자
     * 범위로 조회하지 않는다. 반드시 이 대화의 Stream 안에서 시작점을 찾은 뒤 끝점까지 수집한다.
     * 양 끝 중 하나라도 없거나 순서가 뒤집혀 있으면 빈 목록을 반환한다.</p>
     */
    public List<PersonaChatMessage> findMessageRange(
            long personaChatId,
            long startMessageId,
            long endMessageId
    ) {
        requirePositive(personaChatId, "personaChatId");
        requirePositive(startMessageId, "startMessageId");
        requirePositive(endMessageId, "endMessageId");
        if (startMessageId > endMessageId) {
            return List.of();
        }

        List<MapRecord<String, Object, Object>> records = redisTemplate.opsForStream()
                .range(PersonaRedisKeys.chatMessages(personaChatId), Range.unbounded());
        if (records == null || records.isEmpty()) {
            return List.of();
        }

        List<PersonaChatMessage> messages = new ArrayList<>();
        boolean collecting = false;
        for (MapRecord<String, Object, Object> record : records) {
            PersonaChatMessage message = toMessage(personaChatId, record.getValue());

            if (!collecting) {
                if (message.messageId() != startMessageId) {
                    continue;
                }
                collecting = true;
            }

            messages.add(message);
            if (message.messageId() == endMessageId) {
                return List.copyOf(messages);
            }
        }

        return List.of();
    }

    /**
     * 최신 {@code limit}건을 읽어 과거부터 현재 순서로 되돌린다.
     *
     * <p>Redis XREVRANGE는 최신부터 반환한다. 뒤집지 않으면 AI 프롬프트의 대화 순서가 거꾸로 들어가고
     * 화면에서도 답변이 질문보다 위에 그려진다. 상한 검사는 호출하는 쪽이 각자의 기준으로 마친다.</p>
     */
    private List<PersonaChatMessage> readLatestInOrder(long personaChatId, int limit) {
        List<MapRecord<String, Object, Object>> records = redisTemplate.opsForStream()
                .reverseRange(
                        PersonaRedisKeys.chatMessages(personaChatId),
                        Range.unbounded(),
                        Limit.limit().count(limit)
                );
        if (records == null || records.isEmpty()) {
            return List.of();
        }

        List<PersonaChatMessage> messages = new ArrayList<>(records.size());
        for (MapRecord<String, Object, Object> record : records) {
            messages.add(toMessage(personaChatId, record.getValue()));
        }
        Collections.reverse(messages);
        return List.copyOf(messages);
    }

    private void backfillMessageIdIndex(long personaChatId, String messageIdIndexKey) {
        List<MapRecord<String, Object, Object>> records = redisTemplate.opsForStream()
                .range(PersonaRedisKeys.chatMessages(personaChatId), Range.unbounded());
        if (records == null || records.isEmpty()) {
            redisTemplate.opsForSet().add(messageIdIndexKey, MESSAGE_ID_INDEX_COMPLETE_MARKER);
            return;
        }

        String[] messageIds = records.stream()
                .map(MapRecord::getValue)
                .map(values -> requiredString(values, FIELD_MESSAGE_ID))
                .toArray(String[]::new);
        redisTemplate.opsForSet().add(messageIdIndexKey, messageIds);
        redisTemplate.opsForSet().add(messageIdIndexKey, MESSAGE_ID_INDEX_COMPLETE_MARKER);
    }

    private PersonaMessageReservation parseReservation(String result) {
        if (result == null) {
            throw new IllegalStateException("Redis에서 메시지 접수 결과를 반환하지 않았습니다.");
        }
        if (result.equals("CORRUPT")) {
            throw new IllegalStateException("대화 Redis 키의 자료형이 올바르지 않습니다.");
        }

        int separator = result.indexOf(':');
        if (separator <= 0 || separator == result.length() - 1) {
            throw new IllegalStateException("Redis에서 예상하지 못한 메시지 접수 결과를 반환했습니다: " + result);
        }

        PersonaMessageReservation.Status status = switch (result.substring(0, separator)) {
            case "CREATED" -> PersonaMessageReservation.Status.CREATED;
            case "REPLAY" -> PersonaMessageReservation.Status.REPLAY;
            case "BUSY" -> PersonaMessageReservation.Status.BUSY;
            default -> throw new IllegalStateException(
                    "Redis에서 예상하지 못한 메시지 접수 결과를 반환했습니다: " + result
            );
        };
        return new PersonaMessageReservation(status, parseLong(result.substring(separator + 1), "userMessageId"));
    }

    private PersonaChatMessage toMessage(long personaChatId, Map<Object, Object> values) {
        return new PersonaChatMessage(
                parseLong(requiredString(values, FIELD_MESSAGE_ID), FIELD_MESSAGE_ID),
                personaChatId,
                PersonaMessageRole.fromWireValue(requiredString(values, FIELD_ROLE)),
                requiredString(values, FIELD_CONTENT),
                parseLong(requiredString(values, FIELD_CREATED_AT), FIELD_CREATED_AT)
        );
    }

    private String requiredString(Map<Object, Object> values, String field) {
        Object value = values.get(field);
        if (value == null || value.toString().isBlank()) {
            throw new IllegalStateException("필수 Redis 메시지 필드가 없거나 올바르지 않습니다: " + field);
        }
        return value.toString();
    }

    private long parseLong(String value, String field) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw new IllegalStateException("Redis 숫자 필드를 변환할 수 없습니다: " + field, exception);
        }
    }

    private void requireRole(PersonaChatMessage message, PersonaMessageRole expected) {
        if (message.role() != expected) {
            throw new IllegalArgumentException(
                    "메시지 역할이 올바르지 않습니다. 예상 역할: " + expected.wireValue()
            );
        }
    }

    private void requirePositive(long value, String field) {
        if (value <= 0) {
            throw new IllegalArgumentException(field + "는 양수여야 합니다.");
        }
    }

    private String millis(Duration duration) {
        return Long.toString(duration.toMillis());
    }
}
