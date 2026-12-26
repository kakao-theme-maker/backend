package com.komentum.user.controller;

import com.komentum.global.dto.CustomUserDetails;
import com.komentum.user.dto.FollowUserResponseDto;
import com.komentum.user.service.FollowService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class FollowController {

  private final FollowService followService;

  /**
   * 지정한 사용자의 팔로워 목록을 조회자의 팔로우 여부와 함께 반환한다.
   */
  @GetMapping("/{publicUserId}/followers")
  @Operation(summary = "특정 사용자를 팔로우하는 사용자 목록을 조회한다",
      description = "최근 팔로우 순으로 조회합니다. 페이지 크기는 최대 100입니다. "
          + "keyword를 전달하면 이름에 검색어가 포함된 사용자만 조회하며(대소문자 무시), "
          + "totalElements 등 페이징 정보도 검색 결과를 기준으로 합니다.")
  public ResponseEntity<Page<FollowUserResponseDto>> findFollowers(
      @Parameter(description = "대상 사용자의 공개 ID")
      @PathVariable("publicUserId") String publicUserId,
      @AuthenticationPrincipal CustomUserDetails userDetails,
      @Parameter(description = "이름 검색어 (부분 일치, 앞뒤 공백 무시). 없거나 비어 있으면 전체 조회")
      @RequestParam(value = "keyword", required = false) String keyword,
      @PageableDefault(size = 20) @ParameterObject Pageable pageable) {
    return ResponseEntity.ok(
        followService.findFollowers(publicUserId, userDetails.getPublicUserId(), keyword,
            pageable));
  }

  /**
   * 지정한 사용자의 팔로잉 목록을 조회자의 팔로우 여부와 함께 반환한다.
   */
  @GetMapping("/{publicUserId}/following")
  @Operation(summary = "특정 사용자가 팔로우하는 사용자 목록을 조회한다",
      description = "최근 팔로우 순으로 조회합니다. 페이지 크기는 최대 100입니다. "
          + "keyword를 전달하면 이름에 검색어가 포함된 사용자만 조회하며(대소문자 무시), "
          + "totalElements 등 페이징 정보도 검색 결과를 기준으로 합니다.")
  public ResponseEntity<Page<FollowUserResponseDto>> findFollowing(
      @Parameter(description = "대상 사용자의 공개 ID")
      @PathVariable("publicUserId") String publicUserId,
      @AuthenticationPrincipal CustomUserDetails userDetails,
      @Parameter(description = "이름 검색어 (부분 일치, 앞뒤 공백 무시). 없거나 비어 있으면 전체 조회")
      @RequestParam(value = "keyword", required = false) String keyword,
      @PageableDefault(size = 20) @ParameterObject Pageable pageable) {
    return ResponseEntity.ok(
        followService.findFollowing(publicUserId, userDetails.getPublicUserId(), keyword,
            pageable));
  }

  @PutMapping("/{publicUserId}/follow")
  @Operation(summary = "현재 인증된 사용자가 대상 사용자를 팔로우한다")
  public ResponseEntity<Void> follow(
      @Parameter(description = "팔로우할 사용자의 공개 ID")
      @PathVariable("publicUserId") String followeePublicUserId,
      @AuthenticationPrincipal CustomUserDetails userDetails) {
    followService.follow(userDetails.getUsername(), followeePublicUserId);
    return ResponseEntity.ok().build();
  }

  @DeleteMapping("/{publicUserId}/follow")
  @Operation(summary = "현재 인증된 사용자가 대상 사용자를 팔로우 해제한다")
  public ResponseEntity<Void> unfollow(
      @Parameter(description = "팔로우 해제할 사용자의 공개 ID")
      @PathVariable("publicUserId") String followeePublicUserId,
      @AuthenticationPrincipal CustomUserDetails userDetails) {
    followService.unfollow(userDetails.getUsername(), followeePublicUserId);
    return ResponseEntity.noContent().build();
  }
}
