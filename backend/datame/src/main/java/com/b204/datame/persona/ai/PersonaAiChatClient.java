package com.b204.datame.persona.ai;

import com.b204.datame.persona.messaging.PersonaAiChatRequest;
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
 * FastAPI의 친구 AI 답변 생성 스트림을 소비한다.
 *
 * <p>응답을 모아서 반환하지 않는다. FastAPI가 토큰 한 줄을 보낼 때마다 handler를 호출하므로
 * 호출자는 받는 즉시 방문자에게 흘려보낼 수 있다. 본문을 버퍼링하지 않도록 JDK HttpClient를
 * 직접 지정한다. 기본 요청 팩토리를 쓰면 스트림 전체를 메모리에 모은 뒤 한 번에 넘겨서
 * 글자가 흐르는 효과가 사라진다.</p>
 */
@Slf4j
@Component
public class PersonaAiChatClient {

    private static final String MESSAGES_PATH = "/internal/persona-chats/messages";
    private static final String API_KEY_HEADER = "x-internal-api-key";
    private static final String DATA_PREFIX = "data:";

    // 서버 로그와 방문자 error 이벤트에 함께 쓰는 실패 원인이다.
    private static final String UNAVAILABLE_CODE = "AI_UNAVAILABLE";
    private static final String INVALID_STREAM_CODE = "AI_STREAM_INVALID";

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String apiKey;

    public PersonaAiChatClient(PersonaAiChatProperties properties, ObjectMapper objectMapper) {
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
     * @throws PersonaAiStreamException 호출 실패, AI error 이벤트, done 없이 끊긴 스트림
     */
    public void streamAnswer(PersonaAiChatRequest request, PersonaAiStreamHandler handler) {
        restClient.post()
                .uri(MESSAGES_PATH)
                .header(API_KEY_HEADER, apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.TEXT_EVENT_STREAM)
                .body(request)
                .exchange((clientRequest, response) -> {
                    if (!response.getStatusCode().is2xxSuccessful()) {
                        log.error(
                                "AI 요청이 거부되었다. status={}, body={}",
                                response.getStatusCode().value(),
                                readErrorBody(response)
                        );
                        throw new PersonaAiStreamException(
                                UNAVAILABLE_CODE,
                                "AI 서버가 " + response.getStatusCode().value() + " 를 반환했습니다."
                        );
                    }
                    consume(response.getBody(), handler);
                    return null;
                });
    }

    private void consume(InputStream body, PersonaAiStreamHandler handler) throws IOException {
        if (body == null) {
            throw new PersonaAiStreamException(INVALID_STREAM_CODE, "AI 응답 본문이 비어 있습니다.");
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
            throw new PersonaAiStreamException(UNAVAILABLE_CODE, "AI 응답 스트림이 중단되었습니다.", exception);
        }

        // done 없이 본문이 끝났다. 전문을 받지 못했으므로 성공으로 볼 수 없다.
        throw new PersonaAiStreamException(INVALID_STREAM_CODE, "AI 응답이 done 없이 종료되었습니다.");
    }

    /** 이벤트 하나를 처리하고 스트림 소비를 끝낼지 알려준다. */
    private boolean isFinished(PersonaAiStreamEvent event, PersonaAiStreamHandler handler) {
        String type = event.type();
        if (type == null) {
            throw new PersonaAiStreamException(INVALID_STREAM_CODE, "AI 이벤트에 type이 없습니다.");
        }

        return switch (type) {
            case PersonaAiStreamEvent.TYPE_TOKEN -> {
                if (event.delta() == null || event.delta().isEmpty()) {
                    yield false;
                }
                handler.onToken(event.delta());
                // 방문자 연결이 끊겨도 계속 받는다. 소비를 멈추는 것은 대화 삭제나 임대 상실뿐이다.
                yield !handler.isActive();
            }
            case PersonaAiStreamEvent.TYPE_DONE -> {
                if (event.content() == null || event.content().isBlank()) {
                    throw new PersonaAiStreamException(INVALID_STREAM_CODE, "AI done 이벤트에 content가 없습니다.");
                }
                handler.onDone(event.content());
                yield true;
            }
            case PersonaAiStreamEvent.TYPE_ERROR -> throw new PersonaAiStreamException(
                    event.errorCode() == null ? UNAVAILABLE_CODE : event.errorCode(),
                    event.message() == null ? "AI 응답 생성에 실패했습니다." : event.message()
            );
            default -> {
                // 계약에 없는 종류다. 폐기된 sentence 이벤트가 남아 있어도 스트림을 깨지 않는다.
                log.debug("알 수 없는 AI 이벤트를 건너뛴다. type={}", type);
                yield false;
            }
        };
    }

    private PersonaAiStreamEvent parse(String payload) {
        try {
            return objectMapper.readValue(payload, PersonaAiStreamEvent.class);
        } catch (JacksonException exception) {
            throw new PersonaAiStreamException(INVALID_STREAM_CODE, "AI 이벤트 형식이 올바르지 않습니다.", exception);
        }
    }

    /**
     * 실패 응답의 본문을 로그용으로 읽는다.
     *
     * <p>FastAPI가 422와 함께 어떤 필드가 왜 거부됐는지 detail에 담아 보낸다. 이 값을 읽지 않으면
     * 원인이 AI 서버 로그에만 남아 BE 쪽에서 추적할 수 없다.</p>
     *
     * <p>본문을 읽다 실패해도 예외를 올리지 않는다. 진단용 정보라서, 이걸 읽으려다 원래의
     * 실패 원인을 덮으면 안 된다.</p>
     */
    private String readErrorBody(RestClient.RequestHeadersSpec.ConvertibleClientHttpResponse response) {
        try (InputStream body = response.getBody()) {
            if (body == null) {
                return "(본문 없음)";
            }
            return new String(body.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException exception) {
            return "(본문을 읽지 못했다: " + exception.getClass().getSimpleName() + ")";
        }
    }

}

