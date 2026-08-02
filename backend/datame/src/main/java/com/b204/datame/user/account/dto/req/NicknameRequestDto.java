package com.b204.datame.user.account.dto.req;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public class NicknameRequestDto {
    @Size(max = 40, message = "닉네임은 40자 이하여야 합니다.")
    private String nickname;
}
