package com.b204.datame.persona.dto.res;

import com.b204.datame.user.domain.UserEntity;
import com.b204.datame.user.domain.UserImageEntity;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 대화 목록·상세에서 화면에 띄울 상대방 정보다.
 *
 * <p>조회하는 사람의 반대편을 담는다. 내가 받은 대화(PERSONA-003)면 방문자, 내가 보낸
 * 대화(PERSONA-004)면 주인이다.</p>
 *
 * <p>익명 대화는 방문자를 가려야 하므로 세 필드가 모두 실제 값을 갖지 않을 수 있다. 가리는
 * 판단은 이 클래스가 하지 않는다. 어느 쪽을 익명으로 볼지는 조회 방향에 달려 있어 서비스가
 * 정하고, 여기서는 {@link #of}와 {@link #anonymous}로 결과만 만든다.</p>
 */
public record PersonaChatPartnerResponse(
        @Schema(description = "상대방 사용자 ID. 익명 방문자면 null이다.")
        Long userId,

        @Schema(description = "상대방 닉네임. 익명 방문자면 '익명'이다.")
        String nickname,

        @Schema(description = "상대방 프로필 이미지 URL. 익명이거나 등록한 이미지가 없으면 null이다.")
        String userImageUrl
) {

    /** 익명 방문자를 대신할 표시 이름이다. 실제 닉네임과 겹쳐도 userId가 null이라 구분된다. */
    private static final String ANONYMOUS_NICKNAME = "익명";
    private static final String DELETED_NICKNAME = "(알 수 없음)";

    /**
     * 실제 사용자 정보를 그대로 노출한다.
     *
     * <p>프로필 이미지는 {@code UserEntity.userImageEntity}가 지연 로딩이다. 목록처럼 여러 건을
     * 만들 때는 조회 질의에서 {@code left join fetch}로 함께 읽어야 대화 수만큼 추가 질의가
     * 나가지 않는다. 이미지를 등록하지 않은 사용자가 있으므로 outer join이어야 한다.</p>
     */
    public static PersonaChatPartnerResponse of(UserEntity user) {
        UserImageEntity image = user.getUserImageEntity();
        return new PersonaChatPartnerResponse(
                user.getUserId(),
                user.getNickname(),
                image == null ? null : image.getImagePath()
        );
    }

    /**
     * 익명 방문자를 가린 결과를 만든다.
     *
     * <p>{@code userId}까지 비운다. 닉네임만 가리고 식별자를 남기면 같은 사람이 보낸 다른 대화와
     * 대조해 익명을 벗겨낼 수 있다.</p>
     */
    public static PersonaChatPartnerResponse anonymous() {
        return new PersonaChatPartnerResponse(null, ANONYMOUS_NICKNAME, null);
    }

    public static PersonaChatPartnerResponse deletedUser() {
        return new PersonaChatPartnerResponse(null, DELETED_NICKNAME, null);
    }
}
