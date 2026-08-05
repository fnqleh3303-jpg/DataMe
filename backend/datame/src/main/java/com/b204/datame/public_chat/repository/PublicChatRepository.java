package com.b204.datame.public_chat.repository;

import com.b204.datame.public_chat.domain.PublicChatEntity;
import com.b204.datame.public_chat.domain.PublicChatStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PublicChatRepository extends JpaRepository<PublicChatEntity, Long> {

    List<PublicChatEntity> findAllByPersonaOwner_UserIdAndStatusOrderByPublicChatIdDesc(
            Long personaOwnerId,
            PublicChatStatus status
    );
}
