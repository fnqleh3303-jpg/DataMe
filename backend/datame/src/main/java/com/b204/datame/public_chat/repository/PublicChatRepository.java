package com.b204.datame.public_chat.repository;

import com.b204.datame.public_chat.domain.PublicChatEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface PublicChatRepository extends JpaRepository<PublicChatEntity, Long> {
}
