package com.b204.datame.persona.repository;

import com.b204.datame.persona.domain.PersonaChat;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 친구 AI 대화의 MySQL 접근 경계다.
 *
 * <p>대화 생성(PERSONA-002)은 저장만 필요하므로 상속받은 {@code save}를 그대로 쓴다.
 * 목록·상세 조회 메서드는 해당 API를 구현하는 시점에 추가한다.</p>
 */
public interface PersonaChatRepository extends JpaRepository<PersonaChat, Long> {
}
