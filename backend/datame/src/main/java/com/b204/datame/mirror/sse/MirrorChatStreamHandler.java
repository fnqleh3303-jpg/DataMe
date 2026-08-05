package com.b204.datame.mirror.sse;

import com.b204.datame.mirror.ai.MirrorAiStreamHandler;
import com.b204.datame.mirror.domain.MirrorChatMessage;
import com.b204.datame.mirror.domain.MirrorGenerationStatus;
import com.b204.datame.mirror.domain.MirrorMessageRole;
import com.b204.datame.mirror.domain.MirrorGeneration;
import com.b204.datame.mirror.dto.res.MirrorSseEventPayload;
import com.b204.datame.mirror.repository.MirrorChatRedisRepository;
import com.b204.datame.mirror.repository.MirrorGenerationRedisRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Instant;

/**
 * FastAPI 토큰 스트림을 브라우저 SSE로 중계하고 최종 답변을 Redis에 저장한다.
 *
 * <p>emitter와 진행 상태를 들고 있으므로 요청 하나당 하나씩 만들어 쓴다. 빈으로 공유할 수 없다.
 * 스트림 하나는 스레드 하나가 끝까지 소비하므로 필드에 별도 동기화를 두지 않는다.</p>
 *
 * <p>전송 실패는 흡수한다. 사용자가 화면을 떠나도 done까지 받아 답변을 저장해야 하기 때문이다.
 * 저장할 때 chatActive로 실제 연결 여부를 넘겨, 이탈 중에 완성된 답변은 읽지 않은 상태로 남긴다.</p>
 */
@Slf4j
public class MirrorChatStreamHandler implements MirrorAiStreamHandler {

    private static final String EVENT_TOKEN = "token";
    private static final String EVENT_DONE = "done";
    private static final String EVENT_ERROR = "error";

    private final SseEmitter emitter;
    private final long userId;
    private final long mirrorChatId;
    private final long userMessageId;
    private final MirrorSseConnectionRegistry registry;
    private final MirrorGenerationRedisRepository generationRepository;
    private final MirrorChatRedisRepository chatRepository;

    // 한 번 전송에 실패하면 이후 토큰은 시도하지 않는다. 스트림 소비는 계속한다.
    private boolean clientAlive = true;
    // done과 error가 겹쳐 종료 처리를 두 번 하지 않도록 표시한다.
    private boolean finished = false;

    public MirrorChatStreamHandler(
            SseEmitter emitter,
            long userId,
            long mirrorChatId,
            long userMessageId,
            MirrorSseConnectionRegistry registry,
            MirrorGenerationRedisRepository generationRepository,
            MirrorChatRedisRepository chatRepository
    ) {
        this.emitter = emitter;
        this.userId = userId;
        this.mirrorChatId = mirrorChatId;
        this.userMessageId = userMessageId;
        this.registry = registry;
        this.generationRepository = generationRepository;
        this.chatRepository = chatRepository;
    }

    private boolean streaming = false;   // 필드 추가

    @Override
    public void onToken(String delta) {
        if (!streaming) {
            streaming = true;
            generationRepository.transition(
                    userMessageId,
                    MirrorGenerationStatus.PROCESSING,
                    MirrorGenerationStatus.STREAMING,
                    Instant.now().toEpochMilli()
            );
        }
        send(EVENT_TOKEN, MirrorSseEventPayload.token(delta, Instant.now().toEpochMilli()));
    }

    /**
     * 완성된 답변을 저장하고 done 이벤트로 스트림을 닫는다.
     *
     * <p>저장이 전송보다 앞선다. 전송에 실패해도 답변은 남아야 하고, done의 messageId는
     * 저장이 확정한 값이어야 하기 때문이다.</p>
     */
    @Override
    public void onDone(String content) {
        long now = Instant.now().toEpochMilli();
        long aiMessageId = chatRepository.nextMessageId();
        MirrorChatMessage aiMessage = new MirrorChatMessage(
                aiMessageId,
                mirrorChatId,
                MirrorMessageRole.AI,
                content,
                now
        );

        // 지금 이 대화 화면에 연결이 살아 있는지가 읽음 처리 기준이 된다.
        boolean chatActive = registry.hasActiveConnection(userId, mirrorChatId);
        long savedMessageId = generationRepository.completeWithAnswer(
                userMessageId,
                aiMessage,
                chatActive,
                now
        );

        finished = true;
        send(EVENT_DONE, MirrorSseEventPayload.done(content, savedMessageId, now));
        emitter.complete();
    }

    /**
     * 스트림 소비를 계속할지 알려준다.
     *
     * <p>클라이언트 연결 상태를 보지 않는다. 대화가 삭제되거나 취소 마커가 생긴 경우에만
     * 중단한다.</p>
     */
    @Override
    public boolean isActive() {
        return !generationRepository.isCancelled(userMessageId);
    }

    /**
     * 생성 실패를 기록하고 error 이벤트로 스트림을 닫는다.
     *
     * <p>이미 SSE 응답이 시작된 뒤라 HTTP 상태로는 알릴 수 없다. 스트림을 소비하는 쪽이
     * {@code MirrorAiStreamException}을 잡아 이 메서드를 호출한다.</p>
     */
    public void fail(String errorCode, String errorMessage) {
        if (finished) {
            return;
        }
        finished = true;

        long now = Instant.now().toEpochMilli();
        try {
            // 실패 시점의 실제 상태를 읽어 전이한다.
            // PENDING으로 고정하면 PROCESSING·STREAMING에서 실패한 경우 전이가 거부된다.
            generationRepository.findByUserMessageId(userMessageId)
                .map(MirrorGeneration::status)
                .filter(current -> !current.isTerminal())
                .ifPresent(current -> generationRepository.transition(
                        userMessageId,
                        current,
                        MirrorGenerationStatus.FAILED,
                        now
                ));
        } catch (RuntimeException exception) {
            // 대화가 이미 삭제되었거나 취소된 경우다. 상태를 남길 대상이 없으므로 로그만 남긴다.
            log.debug("생성 실패 상태를 기록하지 못했다. userMessageId={}", userMessageId, exception);
        }

        send(EVENT_ERROR, MirrorSseEventPayload.error(errorCode, errorMessage, now));
        emitter.complete();
    }

    private void send(String eventName, MirrorSseEventPayload payload) {
        if (!clientAlive) {
            return;
        }

        try {
            emitter.send(SseEmitter.event().name(eventName).data(payload));
        } catch (IOException | IllegalStateException exception) {
            // 사용자가 화면을 떠난 경우다. 남은 토큰은 보내지 않되 답변 생성은 끝까지 진행한다.
            clientAlive = false;
            log.debug("SSE 전송이 끊겨 이후 전송을 생략한다. mirrorChatId={}", mirrorChatId, exception);
        }
    }
}
