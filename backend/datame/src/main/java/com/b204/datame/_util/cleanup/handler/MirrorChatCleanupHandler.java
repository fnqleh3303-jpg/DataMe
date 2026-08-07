package com.b204.datame._util.cleanup.handler;

import com.b204.datame._util.cleanup.domain.StorageCleanupTaskEntity;
import com.b204.datame._util.cleanup.domain.StorageCleanupTaskType;
import com.b204.datame.mirror.domain.MirrorChatMeta;
import com.b204.datame.mirror.repository.MirrorChatRedisRepository;
import com.b204.datame.mirror.repository.MirrorGenerationRedisRepository;
import com.b204.datame.mirror.sse.MirrorSseConnectionRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@RequiredArgsConstructor
public class MirrorChatCleanupHandler implements StorageCleanupHandler {

    private final MirrorChatRedisRepository chatRepository;
    private final MirrorGenerationRedisRepository generationRepository;
    private final MirrorSseConnectionRegistry connectionRegistry;

    @Override
    public StorageCleanupTaskType supports() {
        return StorageCleanupTaskType.MIRROR_CHAT;
    }

    @Override
    public void cleanup(StorageCleanupTaskEntity task) {
        long userId = requireUserId(task);
        long mirrorChatId = parseTargetId(task.getTarget(), "mirrorChatId");

        Optional<MirrorChatMeta> meta = chatRepository.findById(mirrorChatId);
        if (meta.isEmpty()) {
            chatRepository.removeFromUserIndex(userId, mirrorChatId);
            connectionRegistry.closeByChatId(mirrorChatId);
            return;
        }
        if (meta.get().userId() != userId) {
            throw new IllegalStateException(
                    "Mirror 채팅 소유자가 cleanup 작업의 사용자와 일치하지 않습니다."
            );
        }

        try {
            generationRepository.deleteChat(mirrorChatId, userId);
        } catch (IllegalArgumentException exception) {
            // 다른 워커가 조회 직후 먼저 삭제한 경우는 성공으로 취급한다.
            if (chatRepository.findById(mirrorChatId).isPresent()) {
                throw exception;
            }
        }
        connectionRegistry.closeByChatId(mirrorChatId);
    }

    private long requireUserId(StorageCleanupTaskEntity task) {
        Long userId = task.getUserId();
        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("MIRROR_CHAT cleanup에는 userId가 필요합니다.");
        }
        return userId;
    }

    private long parseTargetId(String target, String field) {
        try {
            long id = Long.parseLong(target);
            if (id <= 0) {
                throw new NumberFormatException();
            }
            return id;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(field + "는 양의 정수여야 합니다.", exception);
        }
    }
}
