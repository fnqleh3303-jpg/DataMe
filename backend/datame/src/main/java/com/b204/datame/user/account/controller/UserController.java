package com.b204.datame.user.account.controller;

import com.b204.datame._util.response.ApiResponse;
import com.b204.datame._util.security.principal.AuthenticatedUserPrincipal;
import com.b204.datame.user.account.dto.req.NicknameRequestDto;
import com.b204.datame.user.account.dto.res.UserInfoResponseDto;
import com.b204.datame.user.account.dto.res.UserSearchResponseDto;
import com.b204.datame.user.account.service.UserService;
import com.b204.datame.user.auth.oauth.RefreshTokenCookieFactory;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserController {
    private final UserService userService;
    private final RefreshTokenCookieFactory refreshTokenCookieFactory;

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<UserInfoResponseDto>> getMyInfo(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal
    ) {
        UserInfoResponseDto userInfoResponseDto = userService.getUserInfo(principal.getUserId());
        return ResponseEntity.ok(ApiResponse.success(userInfoResponseDto));
    }

    @PatchMapping(
            value = "/me",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<ApiResponse<Void>> updateMyInfo(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @Valid @RequestPart(value = "user", required = false) NicknameRequestDto requestDto,
            @RequestPart(value = "image", required = false) MultipartFile image
    ) {
        userService.updateUser(
                principal.getUserId(),
                requestDto,
                image
        );

        return ResponseEntity.ok(
                ApiResponse.success("사용자 정보가 수정되었습니다.")
        );
    }

    @DeleteMapping("/me")
    public ResponseEntity<ApiResponse<Void>> deleteMe(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal
    ) {
        userService.deleteUser(principal.getUserId());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookieFactory.expire().toString())
                .body(ApiResponse.success("회원 탈퇴에 성공했습니다."));
    }

    @DeleteMapping("/me/image")
    public ResponseEntity<ApiResponse<Void>> deleteMeImage(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal
    ) {
        userService.deleteUserImage(principal.getUserId());
        return ResponseEntity.ok(
                ApiResponse.success("프로필 이미지 삭제에 성공했습니다.")
        );
    }

    // 닉네임 및 사용자 검색 API
    @GetMapping("/search")
    public ResponseEntity<ApiResponse<List<UserSearchResponseDto>>> searchUsers(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @RequestParam String keyword
    ) {
        List<UserSearchResponseDto> res = userService.searchUsers(principal.getUserId(), keyword);
        return ResponseEntity.ok(ApiResponse.success(res));
    }

    // 사용자 팔로우 요청
    @PostMapping("{userId}/follow")
    public ResponseEntity<ApiResponse<Void>> followRequest(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @PathVariable(name="userId") Long targetUserId
    ) {
        userService.follow(principal.getUserId(), targetUserId);
        return ResponseEntity.ok(ApiResponse.success("팔로우에 성공했습니다."));
    }

    // 사용자 언팔로우 요청
    @DeleteMapping("{userId}/follow")
    public ResponseEntity<ApiResponse<Void>> unfollowRequest(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @PathVariable(name="userId") Long targetUserId
    ) {
        userService.unfollow(principal.getUserId(), targetUserId);

        return ResponseEntity.ok(ApiResponse.success("언팔로우에 성공했습니다."));
    }

    // 내가 팔로우하는 사용자 목록
    @GetMapping("/me/following")
    public ResponseEntity<ApiResponse<List<UserSearchResponseDto>>> myFollowing(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal
    ) {

        List<UserSearchResponseDto> res =
                userService.myFollowing(principal.getUserId());

        return ResponseEntity.ok(ApiResponse.success(res));
    }

    // 나를  팔로우한 사용자 목록
    @GetMapping("/me/followers")
    public ResponseEntity<ApiResponse<List<UserSearchResponseDto>>> myFollowers(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal
    ) {

        List<UserSearchResponseDto> res =
                userService.myFollowers(principal.getUserId());

        return ResponseEntity.ok(ApiResponse.success(res));
    }

    // 나를 팔로우하는 사용자 삭제
    @DeleteMapping("{userId}/follow/ban")
    public ResponseEntity<ApiResponse<Void>> followerBanRequest(
            @AuthenticationPrincipal AuthenticatedUserPrincipal principal,
            @PathVariable(name="userId") Long targetUserId
    ) {
        userService.followerBan(principal.getUserId(), targetUserId);

        return ResponseEntity.ok(ApiResponse.success("언팔로우에 성공했습니다."));
    }
}
