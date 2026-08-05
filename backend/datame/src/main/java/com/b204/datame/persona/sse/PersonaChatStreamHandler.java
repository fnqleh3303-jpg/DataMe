package com.b204.datame.persona.sse;

import com.b204.datame.persona.ai.PersonaAiStreamHandler;
import com.b204.datame.persona.domain.PersonaChatMessage;
import com.b204.datame.persona.dto.res.PersonaSseEventPayload;
import com.b204.datame.persona.repository.PersonaChatRedisRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Instant;

/**
 * FastAPI 토큰 스트림을 방문자 SSE로 중계하고 최종 답변을 Redis에 저장한다.
 *
 * <p>emitter와 진행 상태를 들고 있으므로 요청 하나당 하나씩 만들어 쓴다. 빈으로 공유할 수 없다.
 * 스트림 하나는 스레드 하나가 끝까지 소비하므로 필드에 별도 동기화를 두지 않는다.</p>
 *
 * <p>전송 실패는 흡수한다. 방문자가 화면을 떠나도 done까지 받아 답변을 저장해야 대화 이력이
 * 질문만 남은 상태로 끊기지 않는다.</p>
 */
@Slf4j
public class PersonaChatStreamHandler implements PersonaAiStreamHandler {

    private static final String EVENT_TOKEN = "token";
    private static final String EVENT_DONE = "done";
    private static final String EVENT_ERROR = "error";

    // 답변을 다 받았지만 저장할 자리가 사라진 경우다. done을 보낼 수 없어 error로 알린다.
    private static final String DISCARDED_CODE = "ANSWER_DISCARDED";

    /*
     * 임대 확인은 Redis GET 한 번이다. 토큰마다 확인하면 답변 하나에 수백 번 왕복이 생기고
     * 그 시간이 다음 토큰 처리에 그대로 얹힌다. 확인 간격을 두면 중단 감지가 최대 이 값만큼
     * 늦어지는데, 늦게 멈춰도 임대를 잃은 답변은 어차피 저장되지 않으므로 안전한 지연이다.
     */
    private static final int ACTIVE_CHECK_TOKEN_INTERVAL = 16;

    private final SseEmitter emitter;
    private final long personaChatId;
    private final long userMessageId;
    private final PersonaChatRedisRepository chatRedisRepository;

    // 한 번 전송에 실패하면 이후 토큰은 시도하지 않는다. 스트림 소비는 계속한다.
    private boolean clientAlive = true;
    // done과 error가 겹쳐 종료 처리를 두 번 하지 않도록 표시한다.
    private boolean finished = false;
    // 임대를 한 번 잃으면 되찾을 수 없으므로 다시 확인하지 않는다.
    private boolean active = true;
    private int tokensUntilActiveCheck = 0;

    public PersonaChatStreamHandler(
            SseEmitter emitter,
            long personaChatId,
            long userMessageId,
            PersonaChatRedisRepository chatRedisRepository
    ) {
        this.emitter = emitter;
        this.personaChatId = personaChatId;
        this.userMessageId = userMessageId;
        this.chatRedisRepository = chatRedisRepository;
    }

    @Override
    public void onToken(String delta) {
        send(EVENT_TOKEN, PersonaSseEventPayload.token(delta, Instant.now().toEpochMilli()));
    }

    /**
     * 완성된 답변을 저장하고 done 이벤트로 스트림을 닫는다.
     *
     * <p>저장이 전송보다 앞선다. 전송에 실패해도 답변은 남아야 하고, done의 messageId는 저장이
     * 확정한 값이어야 하기 때문이다.</p>
     *
     * <p>임대를 잃었으면 답변이 저장되지 않는다. 그때는 존재하지 않는 messageId를 실어 보내지
     * 않도록 done 대신 error를 내보낸다.</p>
     */
    @Override
    public void onDone(String content) {
        long now = Instant.now().toEpochMilli();
        long aiMessageId = chatRedisRepository.nextMessageId();
        PersonaChatMessage aiMessage = PersonaChatMessage.ai(aiMessageId, personaChatId, content, now);

        boolean saved = chatRedisRepository.completeWithAnswer(userMessageId, aiMessage);
        finished = true;

        if (saved) {
            send(EVENT_DONE, PersonaSseEventPayload.done(content, aiMessageId, now));
        } else {
            // 대화가 삭제되었거나 임대가 만료된 뒤 다른 요청이 접수된 상황이다.
            log.info(
                    "임대를 잃어 친구 AI 답변을 저장하지 못했다. personaChatId={}, userMessageId={}",
                    personaChatId,
                    userMessageId
            );
            send(EVENT_ERROR, PersonaSseEventPayload.error(
                    DISCARDED_CODE,
                    "대화가 종료되어 답변을 저장하지 못했습니다.",
                    now
            ));
        }
        emitter.complete();
    }

    /**
     * 스트림 소비를 계속할지 알려준다.
     *
     * <p>방문자 연결 상태를 보지 않는다. 이 방문자 메시지가 대화의 응답 생성 임대를 아직 갖고
     * 있는지만 확인한다. 대화가 삭제되면 임대 키가 사라지므로 별도 취소 마커 없이 중단된다.</p>
     *
     * <p>토큰마다 Redis를 읽지 않고 {@link #ACTIVE_CHECK_TOKEN_INTERVAL} 간격으로 확인한다.</p>
     */
    @Override
    public boolean isActive() {
        if (!active) {
            return false;
        }
        if (tokensUntilActiveCheck > 0) {
            tokensUntilActiveCheck--;
            return true;
        }

        tokensUntilActiveCheck = ACTIVE_CHECK_TOKEN_INTERVAL - 1;
        try {
            active = chatRedisRepository.holdsLease(personaChatId, userMessageId);
        } catch (DataAccessException exception) {
            // Redis 일시 장애로 답변 생성을 중단하지 않는다. 저장 시점에 다시 판정된다.
            log.debug("임대 확인에 실패해 스트림을 계속한다. userMessageId={}", userMessageId, exception);
        }
        return active;
    }

    /**
     * 생성 실패를 정리하고 error 이벤트로 스트림을 닫는다.
     *
     * <p>이미 SSE 응답이 시작된 뒤라 HTTP 상태로는 알릴 수 없다. 스트림을 소비하는 쪽이
     * {@code PersonaAiStreamException}을 잡아 이 메서드를 호출한다.</p>
     *
     * <p>임대만 해제하고 방문자 메시지와 멱등성 키는 남긴다. 질문은 이미 이력의 일부이고,
     * 멱등성 키를 지우면 같은 키로 재요청한 사람이 같은 질문을 한 번 더 저장하게 된다.</p>
     */
    public void fail(String errorCode, String errorMessage) {
        if (finished) {
            return;
        }
        finished = true;

        try {
            chatRedisRepository.releaseLease(personaChatId, userMessageId);
        } catch (RuntimeException exception) {
            // 임대를 못 풀어도 TTL로 스스로 만료된다. 방문자에게 실패를 알리는 일이 더 중요하다.
            log.warn(
                    "친구 AI 응답 임대를 해제하지 못했다. personaChatId={}, userMessageId={}",
                    personaChatId,
                    userMessageId,
                    exception
            );
        }

        send(EVENT_ERROR, PersonaSseEventPayload.error(
                errorCode,
                errorMessage,
                Instant.now().toEpochMilli()
        ));
        emitter.complete();
    }

    private void send(String eventName, PersonaSseEventPayload payload) {
        if (!clientAlive) {
            return;
        }

        try {
            emitter.send(SseEmitter.event().name(eventName).data(payload));
        } catch (IOException | IllegalStateException exception) {
            // 방문자가 화면을 떠난 경우다. 남은 토큰은 보내지 않되 답변 생성은 끝까지 진행한다.
            clientAlive = false;
            log.debug("SSE 전송이 끊겨 이후 전송을 생략한다. personaChatId={}", personaChatId, exception);
        }
    }
}
