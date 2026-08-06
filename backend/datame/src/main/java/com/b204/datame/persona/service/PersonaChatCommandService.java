package com.b204.datame.persona.service;

import com.b204.datame.persona.domain.PersonaChat;
import com.b204.datame.persona.dto.req.PersonaChatCreateRequest;
import com.b204.datame.persona.dto.res.PersonaChatCreatedResponse;
import com.b204.datame.persona.event.PersonaChatStartedEvent;
import com.b204.datame.persona.exception.PersonaErrorCode;
import com.b204.datame.persona.exception.PersonaException;
import com.b204.datame.persona.repository.PersonaChatRepository;
import com.b204.datame.user.Exception.UserErrorCode;
import com.b204.datame.user.Exception.UserException;
import com.b204.datame.user.domain.UserEntity;
import com.b204.datame.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * PERSONA-002의 애플리케이션 흐름을 조율한다.
 *
 * <p>Controller는 인증 사용자와 HTTP 입력만 전달하고, 이 서비스가 관계 설명 정규화, 접근 검증,
 * 제목 생성, 저장을 담당한다.</p>
 *
 * <p>대화 생성 단계에서는 AI를 호출하지 않는다. 방문자는 대화를 만든 뒤 PERSONA-006으로
 * 첫 질문을 보내고, 그 시점에 공개 관계 목록과 주인 프로필을 다시 조립해 FastAPI로 전달한다.</p>
 */
@Service
@RequiredArgsConstructor
public class PersonaChatCommandService {

    private static final int MAX_RELATION_NAME_LENGTH = 100;

    // 한글 음절의 종성 유무로 목적격 조사를 고른다. "팀장님과의 대화", "대학 동기와의 대화"처럼 읽힌다.
    private static final char HANGUL_SYLLABLE_FIRST = '가';
    private static final char HANGUL_SYLLABLE_LAST = '힣';
    private static final int JONGSEONG_COUNT = 28;
    private static final String TITLE_SUFFIX_AFTER_JONGSEONG = "과의 대화";
    private static final String TITLE_SUFFIX_AFTER_VOWEL = "와의 대화";

    private final PersonaChatRepository personaChatRepository;
    private final PersonaAccessValidator accessValidator;
    private final PersonaPublicRelationProvider publicRelationProvider;
    private final UserRepository userRepository;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * 방문자와 주인 사이의 새 대화를 만든다.
     *
     * <p>검증을 모두 통과한 뒤에만 행이 생성된다. 중간에 실패하면 트랜잭션이 롤백되어
     * 절반만 만들어진 대화가 남지 않는다.</p>
     */
    @Transactional
    public PersonaChatCreatedResponse createChat(Long visitorId, PersonaChatCreateRequest request) {
        // DB를 읽기 전에 형식을 확정한다. 형식이 틀린 요청이 조회 비용을 쓰지 않는다.
        String relationName = normalizeRelationName(request.relationName());

        UserEntity owner = accessValidator.validateAndLoadOwner(request.ownerId(), visitorId);

        // 공개된 관계가 하나도 없으면 AI가 검색할 대상이 없어 대화를 시작할 수 없다.
        // 목록 자체는 저장하지 않는다. 공개 설정이 대화 도중 바뀔 수 있어 AI 호출 시점에 다시 읽는다.
        publicRelationProvider.findPublicRelationIds(owner.getUserId());

        UserEntity visitor = findVisitor(visitorId);

        PersonaChat personaChat = PersonaChat.create(
                owner,
                visitor,
                relationName,
                resolveIsCustom(request.isCustom()),
                request.isAnonymous(),
                buildTitle(relationName),
                true,
                true
        );
        PersonaChat savedChat = personaChatRepository.save(personaChat);
        eventPublisher.publishEvent(new PersonaChatStartedEvent(
                savedChat.getPersonaChatId(),
                owner.getUserId(),
                visitor.getUserId(),
                visitor.getName(),
                savedChat.isAnonymous()
        ));
        return PersonaChatCreatedResponse.from(savedChat);
    }

    /**
     * 관계 설명의 공백을 정리한다.
     *
     * <p>줄바꿈과 연속 공백을 한 칸으로 모은다. 제목에 그대로 쓰이고 AI 프롬프트로도 전달되므로
     * 한 줄 문장으로 맞춰둔다.</p>
     */
    private String normalizeRelationName(String rawRelationName) {
        if (rawRelationName == null) {
            throw new PersonaException(PersonaErrorCode.INVALID_RELATION_NAME);
        }

        String relationName = rawRelationName.replaceAll("\\s+", " ").strip();
        if (relationName.isEmpty()) {
            throw new PersonaException(PersonaErrorCode.INVALID_RELATION_NAME);
        }
        // 이모지처럼 두 칸을 차지하는 문자를 한 글자로 세어 사용자가 센 길이와 맞춘다.
        if (relationName.codePointCount(0, relationName.length()) > MAX_RELATION_NAME_LENGTH) {
            throw new PersonaException(PersonaErrorCode.INVALID_RELATION_NAME);
        }
        return relationName;
    }

    /** 프리셋 API가 없는 동안 값이 오지 않으면 방문자가 직접 입력한 것으로 본다. */
    private boolean resolveIsCustom(Boolean isCustom) {
        return isCustom == null || isCustom;
    }

    /** 관계 설명 뒤에 조사를 붙여 목록에 표시할 제목을 만든다. */
    private String buildTitle(String relationName) {
        char lastCharacter = relationName.charAt(relationName.length() - 1);
        return relationName + (hasJongseong(lastCharacter)
                ? TITLE_SUFFIX_AFTER_JONGSEONG
                : TITLE_SUFFIX_AFTER_VOWEL);
    }

    /**
     * 한글 음절에 종성이 있는지 판단한다.
     *
     * <p>한글이 아닌 문자로 끝나면 종성이 없는 것으로 보아 "와의"를 붙인다.</p>
     */
    private boolean hasJongseong(char character) {
        if (character < HANGUL_SYLLABLE_FIRST || character > HANGUL_SYLLABLE_LAST) {
            return false;
        }
        return (character - HANGUL_SYLLABLE_FIRST) % JONGSEONG_COUNT != 0;
    }

    /**
     * 방문자 엔티티를 읽는다.
     *
     * <p>인증된 사용자이지만 탈퇴한 계정의 토큰이 만료 전까지 남을 수 있다. 확인 없이 저장하면
     * 외래 키 위반으로 500이 되므로 여기서 404로 끝낸다.</p>
     */
    private UserEntity findVisitor(Long visitorId) {
        return userRepository.findById(visitorId)
                .orElseThrow(() -> new UserException(UserErrorCode.NOT_EXISTS_USER));
    }
}
