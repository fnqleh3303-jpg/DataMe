package com.b204.datame.public_chat.repository;

import com.b204.datame.public_chat.domain.PublicChatMessageEntity;
import com.b204.datame.public_chat.domain.PublicChatStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PublicChatMessageRepository extends JpaRepository<PublicChatMessageEntity, Long> {

    @Query("""
            select message
            from PublicChatMessageEntity message
            where message.publicChat.publicChatId = :publicChatId
              and message.publicChat.personaOwner.userId = :personaOwnerId
              and message.publicChat.status = :status
            order by message.sequence asc
            """)
    List<PublicChatMessageEntity> findPublicMessages(
            @Param("personaOwnerId") Long personaOwnerId,
            @Param("publicChatId") Long publicChatId,
            @Param("status") PublicChatStatus status
    );
}
