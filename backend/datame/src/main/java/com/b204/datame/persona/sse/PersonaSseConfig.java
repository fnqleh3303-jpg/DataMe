package com.b204.datame.persona.sse;

import com.b204.datame.persona.ai.PersonaAiChatProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * 친구 AI 답변 스트림을 소비하는 전용 스레드 풀이다.
 *
 * <p>톰캣 요청 스레드는 SseEmitter를 만든 직후 반납되므로 FastAPI 스트림 소비는 이 풀이 이어받는다.
 * 방문자가 화면을 떠나도 이 스레드가 done까지 받아 답변을 저장한다.</p>
 *
 * <p>풀 크기가 동시 생성 수의 상한이다. 스레드가 비기를 기다리지 않고 즉시 거절한다. 기다리게
 * 하면 이미 열린 SSE 연결이 토큰을 하나도 받지 못한 채 만료되기 때문이다.</p>
 *
 * <p>나와의 AI 풀과 분리한다. 공유 링크로 들어오는 방문자 트래픽이 몰려도 사용자 본인의 대화가
 * 스레드를 못 잡는 상황을 만들지 않는다.</p>
 */
@Configuration
public class PersonaSseConfig {

    public static final String STREAM_EXECUTOR = "personaStreamExecutor";

    @Bean(STREAM_EXECUTOR)
    public ThreadPoolTaskExecutor personaStreamExecutor(PersonaAiChatProperties properties) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(properties.maxConcurrentStreams());
        executor.setMaxPoolSize(properties.maxConcurrentStreams());
        // ThreadPoolExecutor가 내부에 두는 작업 보관용 자료구조이며 Redis와 무관하다.
        // 0이면 보관하지 않으므로 남는 스레드가 없을 때 곧바로 거절된다.
        executor.setQueueCapacity(0);
        executor.setThreadNamePrefix("persona-stream-");
        // 배포로 종료될 때 진행 중인 답변을 저장할 시간을 준다.
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds((int) properties.streamTimeout().toSeconds());
        return executor;
    }
}
