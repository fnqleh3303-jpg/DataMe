package com.b204.datame.user.account.event;

/** 다른 사용자를 새로 팔로우한 결과를 알림 도메인에 전달한다. */
public record FollowCreatedEvent(
        Long followId,
        Long followerUserId,
        Long targetUserId,
        String followerNickname
) {
}
