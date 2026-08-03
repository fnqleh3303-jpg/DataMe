package com.b204.datame.mirror.service;

import com.b204.datame.mirror.domain.MirrorChatMessage;
import com.b204.datame.mirror.domain.MirrorChatSummary;
import com.b204.datame.mirror.dto.res.MirrorChatSummaryResponse;
import com.b204.datame.mirror.exception.MirrorErrorCode;
import com.b204.datame.mirror.exception.MirrorException;
import com.b204.datame.mirror.repository.MirrorChatRedisRepository;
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
    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("[\\p{Z}\\s]+");

    private final MirrorChatRedisRepository chatRepository;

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
}
