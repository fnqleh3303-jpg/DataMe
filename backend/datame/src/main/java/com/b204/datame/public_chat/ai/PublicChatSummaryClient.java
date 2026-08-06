package com.b204.datame.public_chat.ai;

import com.b204.datame.public_chat.domain.PublicChatSummaryFailureCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.net.http.HttpClient;

@Component
public class PublicChatSummaryClient {
    private static final String SUMMARY_PATH = "/internal/public-chats/summaries";
    private static final String API_KEY_HEADER = "X-Internal-Api-Key";

    private final RestClient restClient;
    private final String apiKey;

    public PublicChatSummaryClient(PublicChatSummaryProperties properties) {
        HttpClient httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(properties.connectTimeout())
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(properties.readTimeout());

        this.restClient = RestClient.builder()
                .baseUrl(properties.baseUrl())
                .requestFactory(requestFactory)
                .build();
        this.apiKey = properties.apiKey();
    }

    public PublicChatSummaryResponse generate(PublicChatSummaryRequest request) {
        try {
            PublicChatSummaryResponse response = restClient.post()
                    .uri(SUMMARY_PATH)
                    .header(API_KEY_HEADER, apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(PublicChatSummaryResponse.class);

            if (response == null) {
                throw new PublicChatSummaryException(
                        PublicChatSummaryFailureCode.INVALID_RESPONSE,
                        "AI 응답 본문이 비어 있습니다."
                );
            }
            if (response.publicRequestId() != request.publicRequestId()) {
                throw new PublicChatSummaryException(
                        PublicChatSummaryFailureCode.RESPONSE_ID_MISMATCH,
                        "AI 응답의 publicRequestId가 요청과 일치하지 않습니다."
                );
            }
            return response;
        } catch (PublicChatSummaryException exception) {
            throw exception;
        } catch (RestClientResponseException exception) {
            throw mapHttpFailure(exception);
        } catch (ResourceAccessException exception) {
            throw new PublicChatSummaryException(
                    PublicChatSummaryFailureCode.CONNECTION_FAILED,
                    "AI 서버 연결 또는 응답 대기에 실패했습니다.",
                    exception
            );
        } catch (RestClientException | IllegalArgumentException exception) {
            throw new PublicChatSummaryException(
                    PublicChatSummaryFailureCode.INVALID_RESPONSE,
                    "AI 응답 형식이 올바르지 않습니다.",
                    exception
            );
        }
    }

    private PublicChatSummaryException mapHttpFailure(RestClientResponseException exception) {
        PublicChatSummaryFailureCode errorCode = switch (exception.getStatusCode().value()) {
            case 401 -> PublicChatSummaryFailureCode.AUTHENTICATION_FAILED;
            case 422 -> PublicChatSummaryFailureCode.INVALID_REQUEST;
            case 429 -> PublicChatSummaryFailureCode.RATE_LIMITED;
            case 502 -> PublicChatSummaryFailureCode.GENERATION_FAILED;
            case 503 -> PublicChatSummaryFailureCode.AI_TIMEOUT;
            default -> PublicChatSummaryFailureCode.INTERNAL_ERROR;
        };
        return new PublicChatSummaryException(
                errorCode,
                "AI 서버가 " + exception.getStatusCode().value() + "를 반환했습니다.",
                exception
        );
    }
}
