package com.b204.datame._util.cleanup.handler;

import com.b204.datame._util.cleanup.domain.StorageCleanupTaskEntity;
import com.b204.datame._util.cleanup.domain.StorageCleanupTaskType;
import com.b204.datame.persona.repository.PersonaChatRedisRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PersonaChatCleanupHandler implements StorageCleanupHandler {

    private final PersonaChatRedisRepository personaChatRedisRepository;

    @Override
    public StorageCleanupTaskType supports() {
        return StorageCleanupTaskType.PERSONA_CHAT;
    }

    @Override
    public void cleanup(StorageCleanupTaskEntity task) {
        personaChatRedisRepository.deleteChat(parsePersonaChatId(task.getTarget()));
    }

    private long parsePersonaChatId(String target) {
        try {
            long personaChatId = Long.parseLong(target);
            if (personaChatId <= 0) {
                throw new NumberFormatException();
            }
            return personaChatId;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(
                    "personaChatId는 양의 정수여야 합니다.",
                    exception
            );
        }
    }
}
