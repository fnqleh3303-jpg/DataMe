package com.b204.datame.mirror.ai;

import com.b204.datame.mirror.messaging.MirrorAiChatRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;

/**
 * FastAPI의 나와의 AI 답변 생성 스트림을 소비한다.
 *
 * <p>응답을 모아서 반환하지 않는다. FastAPI가 토큰 한 줄을 보낼 때마다 handler를 호출하므로
 * 호출자는 받는 즉시 클라이언트로 흘려보낼 수 있다. 본문을 버퍼링하지 않도록 JDK HttpClient를
 * 직접 지정한다.</p>
 */
@Slf4j
@Component
public class MirrorAiChatClient {

    private static final String MESSAGES_PATH = "/internal/mirror-chats/messages";
    private static final String API_KEY_HEADER = "x-internal-api-key";
    private static final String DATA_PREFIX = "data:";

    // 서버 로그와 클라이언트 error 이벤트에 함께 쓰는 실패 원인이다.
    private static final String UNAVAILABLE_CODE = "AI_UNAVAILABLE";
    private static final String INVALID_STREAM_CODE = "AI_STREAM_INVALID";

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String apiKey;

    public MirrorAiChatClient(MirrorAiChatProperties properties, ObjectMapper objectMapper) {
        HttpClient httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(properties.connectTimeout())
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        // 스트리밍 응답이라 이 값은 응답 헤더가 도착할 때까지의 대기 시간으로만 쓰인다.
        requestFactory.setReadTimeout(properties.readTimeout());

        this.restClient = RestClient.builder()
                .baseUrl(properties.baseUrl())
                .requestFactory(requestFactory)
                .build();
        this.objectMapper = objectMapper;
        this.apiKey = properties.apiKey();
    }

    /**
     * 질문을 보내고 토큰 스트림을 소비한다.
     *
     * @throws MirrorAiStreamException 호출 실패, AI error 이벤트, done 없이 끊긴 스트림
     */
    public void streamAnswer(MirrorAiChatRequest request, MirrorAiStreamHandler handler) {
        restClient.post()
                .uri(MESSAGES_PATH)
                .header(API_KEY_HEADER, apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.TEXT_EVENT_STREAM)
                .body(request)
                .exchange((clientRequest, response) -> {
                    if (!response.getStatusCode().is2xxSuccessful()) {
                        throw new MirrorAiStreamException(
                                UNAVAILABLE_CODE,
                                "AI 서버가 " + response.getStatusCode().value() + " 를 반환했습니다."
                        );
                    }
                    consume(response.getBody(), handler);
                    return null;
                });
    }

    private void consume(InputStream body, MirrorAiStreamHandler handler) throws IOException {
        if (body == null) {
            throw new MirrorAiStreamException(INVALID_STREAM_CODE, "AI 응답 본문이 비어 있습니다.");
        }

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(body, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                // 빈 줄은 이벤트 구분자이고 event·주석 줄은 이 계약에서 쓰지 않는다.
                if (!line.startsWith(DATA_PREFIX)) {
                    continue;
                }

                String payload = line.substring(DATA_PREFIX.length()).strip();
                if (payload.isEmpty()) {
                    continue;
                }
                if (isFinished(parse(payload), handler)) {
                    return;
                }
            }
        } catch (IOException exception) {
            // 답변 도중 연결이 끊긴 경우다. 지금까지 받은 토큰만으로는 답변을 저장할 수 없다.
            throw new MirrorAiStreamException(UNAVAILABLE_CODE, "AI 응답 스트림이 중단되었습니다.", exception);
        }

        throw new MirrorAiStreamException(INVALID_STREAM_CODE, "AI 응답이 done 없이 종료되었습니다.");
    }

    /** 이벤트 하나를 처리하고 스트림 소비를 끝낼지 알려준다. */
    private boolean isFinished(MirrorAiStreamEvent event, MirrorAiStreamHandler handler) {
        String type = event.type();
        if (type == null) {
            throw new MirrorAiStreamException(INVALID_STREAM_CODE, "AI 이벤트에 type이 없습니다.");
        }

        return switch (type) {
            case MirrorAiStreamEvent.TYPE_TOKEN -> {
                if (event.delta() == null || event.delta().isEmpty()) {
                    yield false;
                }
                handler.onToken(event.delta());
                // 클라이언트가 끊겨도 계속 받는다. 소비를 멈추는 것은 삭제나 취소뿐이다.
                yield !handler.isActive();
            }
            case MirrorAiStreamEvent.TYPE_DONE -> {
                if (event.content() == null || event.content().isBlank()) {
                    throw new MirrorAiStreamException(INVALID_STREAM_CODE, "AI done 이벤트에 content가 없습니다.");
                }
                handler.onDone(event.content());
                yield true;
            }
            case MirrorAiStreamEvent.TYPE_ERROR -> throw new MirrorAiStreamException(
                    event.errorCode() == null ? UNAVAILABLE_CODE : event.errorCode(),
                    event.message() == null ? "AI 답변 생성에 실패했습니다." : event.message()
            );
            default -> {
                log.debug("알 수 없는 AI 이벤트를 건너뛴다. type={}", type);
                yield false;
            }
        };
    }

    private MirrorAiStreamEvent parse(String payload) {
        try {
            return objectMapper.readValue(payload, MirrorAiStreamEvent.class);
        } catch (JacksonException exception) {
            throw new MirrorAiStreamException(INVALID_STREAM_CODE, "AI 이벤트 형식이 올바르지 않습니다.", exception);
        }
    }
}
