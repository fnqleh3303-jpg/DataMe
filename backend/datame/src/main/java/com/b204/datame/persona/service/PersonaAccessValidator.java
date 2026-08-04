package com.b204.datame.persona.service;

import com.b204.datame.persona.exception.PersonaErrorCode;
import com.b204.datame.persona.exception.PersonaException;
import com.b204.datame.user.domain.UserEntity;
import com.b204.datame.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 방문자가 특정 사용자의 페르소나와 대화할 수 있는지 검증한다.
 *
 * <p>공개 설정 검증은 {@link PersonaPublicRelationProvider}가 공개 관계 목록을 만들면서 함께
 * 수행한다. 이 클래스는 대화 상대 자체가 유효한지만 판단한다.</p>
 *
 * <p>차단 검증은 아직 없다. 차단 기능이 develop에 들어오면 사용자 조회 직후에 방문자가 주인에게
 * 차단되었는지 확인하는 단계를 추가한다. 존재하지 않는 사용자와 차단한 사용자를 구분해 노출하지
 * 않으려면 두 경우를 같은 404로 묶는 편이 안전하다.</p>
 */
@Component
@RequiredArgsConstructor
public class PersonaAccessValidator {

    private final UserRepository userRepository;

    /**
     * 대화 상대를 검증하고 저장에 필요한 주인 엔티티를 함께 반환한다.
     *
     * <p>검증만 하고 서비스가 다시 조회하면 같은 행을 두 번 읽는다. 검증 과정에서 이미 읽은
     * 엔티티를 그대로 넘겨 조회를 한 번으로 줄인다.</p>
     *
     * @param ownerId   페르소나 주인의 식별자
     * @param visitorId 인증된 방문자의 식별자
     * @throws PersonaException 식별자가 양수가 아니거나(400), 자기 자신이거나(400),
     *                          대상 사용자가 없으면(404)
     */
    @Transactional(readOnly = true)
    public UserEntity validateAndLoadOwner(Long ownerId, Long visitorId) {
        if (ownerId == null || ownerId <= 0) {
            throw new PersonaException(PersonaErrorCode.INVALID_OWNER_ID);
        }

        // 방문자는 인증된 사용자이므로 반드시 존재한다. 조회 전에 비교해 불필요한 질의를 막는다.
        if (ownerId.equals(visitorId)) {
            throw new PersonaException(PersonaErrorCode.SELF_CHAT_NOT_ALLOWED);
        }

        return userRepository.findById(ownerId)
                .orElseThrow(() -> new PersonaException(PersonaErrorCode.OWNER_NOT_FOUND));
    }
}
