package com.b204.datame.mirror.sse;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 대화별로 살아 있는 SSE 연결을 들고 있는 레지스트리다.
 *
 * <p>두 가지 용도가 있다. 하나는 AI 최종 답변을 저장할 때 사용자가 그 대화 화면을 보고 있는지
 * 판단하는 것이고(chatActive), 다른 하나는 MIRROR-007 삭제처럼 서버가 먼저 연결을 끊어야 하는
 * 경우다. 한 사용자가 탭을 여러 개 열 수 있으므로 대화 하나에 연결이 여러 개일 수 있다.</p>
 */
@Slf4j
@Component
public class MirrorSseConnectionRegistry {

    // mirrorChatId -> (연결, 연결을 만든 userId)
    private final Map<Long, Map<SseEmitter, Long>> connectionsByChat = new ConcurrentHashMap<>();

    public void register(long userId, long mirrorChatId, SseEmitter emitter) {
        connectionsByChat
                .computeIfAbsent(mirrorChatId, key -> new ConcurrentHashMap<>())
                .put(emitter, userId);
    }

    /** 연결이 끝나면 반드시 호출한다. 남으면 chatActive 판단이 계속 참이 된다. */
    public void unregister(long mirrorChatId, SseEmitter emitter) {
        connectionsByChat.compute(mirrorChatId, (key, emitters) -> {
            if (emitters == null) {
                return null;
            }
            emitters.remove(emitter);
            return emitters.isEmpty() ? null : emitters;
        });
    }

    /**
     * 사용자가 지금 이 대화 화면에 연결돼 있는지 확인한다.
     *
     * <p>AI 답변 저장 시 chatActive 인자로 사용한다. false면 lastViewedAt을 올리지 않아
     * MIRROR-003이 읽지 않은 답변으로 표시할 수 있다.</p>
     */
    public boolean hasActiveConnection(long userId, long mirrorChatId) {
        Map<SseEmitter, Long> emitters = connectionsByChat.get(mirrorChatId);
        return emitters != null && emitters.containsValue(userId);
    }

    /**
     * 대화가 삭제된 경우처럼 서버가 먼저 끊어야 할 때 사용한다.
     *
     * <p>complete()는 각 연결의 onCompletion 콜백을 통해 unregister까지 이어진다.</p>
     */
    public void closeByChatId(long mirrorChatId) {
        Map<SseEmitter, Long> emitters = connectionsByChat.remove(mirrorChatId);
        if (emitters == null) {
            return;
        }

        emitters.keySet().forEach(emitter -> {
            try {
                emitter.complete();
            } catch (RuntimeException exception) {
                // 이미 끊긴 연결을 닫는 것은 실패해도 무시한다.
                log.debug("SSE 연결 종료 실패. mirrorChatId={}", mirrorChatId, exception);
            }
        });
    }
}
