package com.b204.datame.persona.redis;

/**
 * 친구 AI 대화 Redis 키 이름을 한곳에서 관리한다.
 *
 * <p>대화 자체는 MySQL {@code persona_chat}에 있으므로 여기에는 메타데이터 키가 없다.
 * Redis는 메시지 본문과 생성 진행 상태만 맡는다. 메시지는 STREAM, 대화당 진행 중인
 * 방문자 메시지는 갱신 없는 STRING 임대, 멱등성 키는 STRING이다.</p>
 *
 * <p>mirror와 키 접두사를 분리해 두 도메인이 같은 Redis 인스턴스를 써도 ID 시퀀스와
 * 메시지가 섞이지 않는다.</p>
 */
public final class PersonaRedisKeys {

    public static final String MESSAGE_ID_SEQUENCE = "persona:id:message";

    private PersonaRedisKeys() {
    }

    /** 대화 한 건의 방문자·AI 메시지를 시간 순으로 쌓는 STREAM이다. */
    public static String chatMessages(long personaChatId) {
        return "persona:chat:" + positiveId(personaChatId, "personaChatId") + ":messages";
    }

    /** 공개 요청의 메시지 범위 검증에 사용하는 대화별 애플리케이션 messageId 인덱스다. */
    public static String chatMessageIds(long personaChatId) {
        return "persona:chat:" + positiveId(personaChatId, "personaChatId") + ":message-ids";
    }

    /**
     * 응답 생성이 진행 중인 방문자 메시지 ID를 담는 임대 키다.
     *
     * <p>대화 하나에 동시에 하나의 응답만 생성한다. 스트림이 끝나면 지우고, 서버가 죽어
     * 지우지 못한 경우에도 TTL로 스스로 풀린다.</p>
     */
    public static String activeUserMessage(long personaChatId) {
        return "persona:chat:" + positiveId(personaChatId, "personaChatId") + ":active-user-message";
    }

    /**
     * 이 대화가 만든 멱등성 키 전체를 담는 SET이다.
     *
     * <p>대화 삭제(브랜치 3)가 SCAN 없이 남은 멱등성 키를 찾아 지우기 위한 색인이다.
     * 메시지를 접수할 때마다 함께 기록한다.</p>
     */
    public static String chatIdempotencyKeys(long personaChatId) {
        return "persona:chat:" + positiveId(personaChatId, "personaChatId") + ":idempotency-keys";
    }

    /**
     * 방문자별 Idempotency-Key를 방문자 메시지 ID에 대응시키는 키다.
     *
     * <p>방문자 ID를 함께 넣어 다른 사용자의 키와 충돌하지 않게 한다.</p>
     */
    public static String idempotency(long visitorId, String idempotencyKey) {
        return "persona:idempotency:"
                + positiveId(visitorId, "visitorId")
                + ":"
                + token(idempotencyKey, "idempotencyKey");
    }

    private static long positiveId(long value, String field) {
        if (value <= 0) {
            throw new IllegalArgumentException(field + "는 양수여야 합니다.");
        }
        return value;
    }

    private static String token(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + "는 필수입니다.");
        }
        // 키 구분자와 겹치면 서로 다른 값이 같은 키로 접히므로 미리 막는다.
        if (value.indexOf(':') >= 0) {
            throw new IllegalArgumentException(field + "에는 ':'를 포함할 수 없습니다.");
        }
        return value;
    }
}
