package com.b204.datame.persona.service;

import com.b204.datame.persona.exception.PersonaErrorCode;
import com.b204.datame.persona.exception.PersonaException;
import com.b204.datame.profile.repository.ProfileRepository;
import com.b204.datame.profile.share.domain.ProfileShareSettingEntity;
import com.b204.datame.profile.share.repository.ProfileShareSettingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 페르소나 주인이 방문자에게 공개한 관계 ID 목록을 조립한다.
 *
 * <p>이 목록이 AI 요청의 {@code relationIds} 배열이 된다. FastAPI는 이 값으로 Qdrant의 지식·말투
 * 청크를 필터링하고, 결과가 없으면 필터를 빼고 재검색한다(종합 폴백).</p>
 *
 * <p>유효한 공개 판정은 공유 설정 화면과 반드시 같아야 한다. 설정값이 켜져 있어도 해당 관계의
 * 프로필이 없으면 공개로 보지 않는다. {@code ProfileShareSettingService}가 소유자에게 응답할 때
 * 쓰는 규칙과 동일하다. 두 곳이 어긋나면 사용자가 공개했다고 본 관계로 대화가 거부된다.</p>
 *
 * <p>반환 목록은 비어 있지 않다. 공개된 관계가 없으면 대화를 시작할 수 없으므로 예외로 끝낸다.
 * AI 계약이 이 배열에 최소 한 개를 요구하는 것과 같은 이유다.</p>
 */
@Component
@RequiredArgsConstructor
public class PersonaPublicRelationProvider {

    private final ProfileShareSettingRepository profileShareSettingRepository;
    private final ProfileRepository profileRepository;

    /**
     * 주인이 공개했고 프로필도 존재하는 관계 ID를 오름차순으로 반환한다.
     *
     * @throws PersonaException 주인의 프로필이 하나도 없거나(422), 공개된 관계가 없으면(403)
     */
    @Transactional(readOnly = true)
    public List<Long> findPublicRelationIds(Long ownerId) {
        // 분석을 한 번도 끝내지 않은 사용자와 공개를 안 한 사용자는 원인이 달라 상태 코드를 나눈다.
        Set<Long> profileRelationIds = new LinkedHashSet<>(
                profileRepository.findDistinctRelationIdsByUserId(ownerId)
        );
        if (profileRelationIds.isEmpty()) {
            throw new PersonaException(PersonaErrorCode.OWNER_PROFILE_NOT_FOUND);
        }

        // findAllByUser_UserId는 relation을 함께 가져오므로 관계 ID 접근에서 추가 조회가 발생하지 않는다.
        List<Long> publicRelationIds = profileShareSettingRepository.findAllByUser_UserId(ownerId).stream()
                .filter(ProfileShareSettingEntity::isPublic)
                .map(setting -> setting.getRelation().getId())
                // 공개 설정이 남아 있어도 프로필이 사라진 관계는 검색할 청크가 없다.
                .filter(profileRelationIds::contains)
                .distinct()
                // AI 요청 본문을 재현 가능하게 만들어 로그 비교와 테스트 픽스처 작성이 쉬워진다.
                .sorted()
                .toList();

        if (publicRelationIds.isEmpty()) {
            throw new PersonaException(PersonaErrorCode.PROFILE_NOT_PUBLIC);
        }
        return publicRelationIds;
    }
}
