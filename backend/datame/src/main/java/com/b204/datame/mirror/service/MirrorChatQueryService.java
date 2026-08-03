package com.b204.datame.mirror.service;

import com.b204.datame.mirror.domain.MirrorChatMessage;
import com.b204.datame.mirror.domain.MirrorChatMeta;
import com.b204.datame.mirror.domain.MirrorChatSummary;
import com.b204.datame.mirror.domain.MirrorGeneration;
import com.b204.datame.mirror.dto.res.MirrorChatDetailResponse;
import com.b204.datame.mirror.dto.res.MirrorChatMessageResponse;
import com.b204.datame.mirror.dto.res.MirrorChatSummaryResponse;
import com.b204.datame.mirror.exception.MirrorErrorCode;
import com.b204.datame.mirror.exception.MirrorException;
import com.b204.datame.mirror.repository.MirrorChatRedisRepository;
import com.b204.datame.mirror.repository.MirrorGenerationRedisRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** 나와의 AI 대화 목록과 상세 화면에 필요한 조회 흐름을 담당한다. */
@Service
@RequiredArgsConstructor
public class MirrorChatQueryService {

    private static final int PREVIEW_MAX_LENGTH = 80;
    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_MESSAGE_PAGE_SIZE = 200;
    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("[\\p{Z}\\s]+");

    private final MirrorChatRedisRepository chatRepository;
    private final MirrorGenerationRedisRepository generationRepository;

    /**
     * 사용자가 소유한 대화를 마지막 메시지 시각의 내림차순으로 조회한다.
     *
     * <p>목록 조회는 읽음 처리하지 않는다. preview는 별도 Redis 필드를 만들지 않고
     * 각 대화의 최신 메시지에서 계산하여 저장 정보가 서로 달라지는 문제를 피한다.</p>
     */
    public List<MirrorChatSummaryResponse> getChats(long userId, long offset, int limit) {
        validatePage(offset, limit);

        try {
            List<MirrorChatSummary> summaries = chatRepository.findRecentByUserId(
                    userId,
                    offset,
                    limit
            );
            if (summaries.isEmpty()) {
                return List.of();
            }

            List<MirrorChatSummaryResponse> responses = new ArrayList<>(summaries.size());
            for (MirrorChatSummary summary : summaries) {
                List<MirrorChatMessage> latestMessages = chatRepository.findRecentMessages(
                        summary.meta().mirrorChatId(),
                        userId,
                        1
                );

                // 목록 조회 중 다른 요청에서 삭제된 대화는 오래된 항목으로 응답하지 않는다.
                if (latestMessages.isEmpty()) {
                    continue;
                }

                responses.add(toResponse(summary, latestMessages.getFirst()));
            }
            return List.copyOf(responses);
        } catch (DataAccessException exception) {
            throw new MirrorException(MirrorErrorCode.STORE_UNAVAILABLE, exception);
        } catch (IllegalStateException exception) {
            throw new MirrorException(MirrorErrorCode.INVALID_STORE_STATE, exception);
        }
    }

    /**
     * 사용자가 소유한 대화와 최근 메시지를 조회한다.
     *
     * <p>최신 페이지({@code offset == 0})만 읽음 처리한다. 이때 Redis의 현재 최신 시각이 아니라
     * 응답에 실제 포함된 마지막 메시지 시각까지만 갱신하여, 조회 도중 도착한 AI 답변을 미리 읽음으로
     * 만드는 경쟁 조건을 방지한다.</p>
     */
    public MirrorChatDetailResponse getChat(
            long userId,
            long mirrorChatId,
            long offset,
            int limit
    ) {
        validateChatId(mirrorChatId);
        validateMessagePage(offset, limit);

        try {
            MirrorChatMeta meta = chatRepository
                    .findOwnedBy(mirrorChatId, userId)
                    .orElseThrow(() -> new MirrorException(MirrorErrorCode.CHAT_NOT_FOUND));

            List<MirrorChatMessage> messages = chatRepository.findRecentMessagePage(
                    mirrorChatId,
                    userId,
                    offset,
                    limit
            );

            // 생성 직후부터 항상 최초 USER 메시지가 존재하므로 최신 페이지가 비어 있으면 손상 상태다.
            if (offset == 0 && messages.isEmpty()) {
                if (chatRepository.findOwnedBy(mirrorChatId, userId).isEmpty()) {
                    throw new MirrorException(MirrorErrorCode.CHAT_NOT_FOUND);
                }
                throw new MirrorException(MirrorErrorCode.INVALID_STORE_STATE);
            }

            Long activeUserMessageId = generationRepository
                    .findActiveUserMessageId(mirrorChatId)
                    .orElse(null);
            MirrorGeneration activeGeneration = activeUserMessageId == null
                    ? null
                    : requireActiveGeneration(activeUserMessageId, mirrorChatId, userId);

            long lastViewedAt = meta.lastViewedAt();
            if (offset == 0) {
                lastViewedAt = markLatestPageViewed(
                        mirrorChatId,
                        userId,
                        messages.getLast().createdAt()
                );
            }

            return new MirrorChatDetailResponse(
                    meta.mirrorChatId(),
                    meta.title(),
                    meta.createdAt(),
                    lastViewedAt,
                    activeUserMessageId,
                    activeGeneration == null ? null : activeGeneration.status(),
                    messages.stream().map(this::toMessageResponse).toList()
            );
        } catch (MirrorException exception) {
            throw exception;
        } catch (DataAccessException exception) {
            throw new MirrorException(MirrorErrorCode.STORE_UNAVAILABLE, exception);
        } catch (IllegalArgumentException exception) {
            throw new MirrorException(MirrorErrorCode.INVALID_STORE_STATE, exception);
        } catch (IllegalStateException exception) {
            throw new MirrorException(MirrorErrorCode.INVALID_STORE_STATE, exception);
        }
    }

    private MirrorChatSummaryResponse toResponse(
            MirrorChatSummary summary,
            MirrorChatMessage latestMessage
    ) {
        return new MirrorChatSummaryResponse(
                summary.meta().mirrorChatId(),
                summary.meta().title(),
                createPreview(latestMessage.content()),
                summary.lastMessageAt(),
                summary.hasUnread()
        );
    }

    private MirrorChatMessageResponse toMessageResponse(MirrorChatMessage message) {
        return new MirrorChatMessageResponse(
                message.messageId(),
                message.role().wireValue(),
                message.content(),
                message.createdAt()
        );
    }

    private MirrorGeneration requireActiveGeneration(
            long userMessageId,
            long mirrorChatId,
            long userId
    ) {
        MirrorGeneration generation = generationRepository
                .findByUserMessageId(userMessageId)
                .orElseThrow(() -> new MirrorException(MirrorErrorCode.INVALID_STORE_STATE));

        if (generation.mirrorChatId() != mirrorChatId
                || generation.userId() != userId
                || generation.status().isTerminal()) {
            throw new MirrorException(MirrorErrorCode.INVALID_STORE_STATE);
        }
        return generation;
    }

    private long markLatestPageViewed(long mirrorChatId, long userId, long readThroughAt) {
        try {
            return chatRepository.markViewedThrough(mirrorChatId, userId, readThroughAt);
        } catch (IllegalArgumentException exception) {
            // 소유권 확인 뒤 삭제가 동시에 완료된 경우 원자 명령에서 존재하지 않음을 알린다.
            throw new MirrorException(MirrorErrorCode.CHAT_NOT_FOUND, exception);
        }
    }

    private String createPreview(String content) {
        String normalized = WHITESPACE_PATTERN.matcher(content.strip()).replaceAll(" ");
        int codePointCount = normalized.codePointCount(0, normalized.length());
        if (codePointCount <= PREVIEW_MAX_LENGTH) {
            return normalized;
        }

        int contentLength = PREVIEW_MAX_LENGTH - 1;
        int endIndex = normalized.offsetByCodePoints(0, contentLength);
        return normalized.substring(0, endIndex) + "…";
    }

    private void validatePage(long offset, int limit) {
        if (offset < 0 || offset > Integer.MAX_VALUE
                || limit < 1 || limit > MAX_PAGE_SIZE) {
            throw new MirrorException(MirrorErrorCode.INVALID_PAGINATION);
        }
    }

    private void validateMessagePage(long offset, int limit) {
        if (offset < 0 || offset > Integer.MAX_VALUE
                || limit < 1 || limit > MAX_MESSAGE_PAGE_SIZE) {
            throw new MirrorException(MirrorErrorCode.INVALID_PAGINATION);
        }
    }

    private void validateChatId(long mirrorChatId) {
        if (mirrorChatId <= 0) {
            throw new MirrorException(MirrorErrorCode.INVALID_CHAT_ID);
        }
    }
}
