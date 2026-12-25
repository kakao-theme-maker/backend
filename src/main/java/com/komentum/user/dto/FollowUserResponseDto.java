package com.komentum.user.dto;

import com.komentum.user.domain.User;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "팔로워·팔로잉 목록의 사용자 항목")
public class FollowUserResponseDto {

  @Schema(description = "사용자 공개 ID", example = "UUID")
  private String publicUserId;

  @Schema(description = "사용자 이름", example = "홍길동")
  private String name;

  @Schema(description = "사용자 프로필 이미지 주소", example = "https://profile-image.com")
  private String profileImage;

  @Schema(description = "현재 인증된 사용자가 이 사용자를 팔로우하는지 여부", example = "false")
  private Boolean isFollowing;

  /**
   * 목록에 노출할 사용자와 조회자의 팔로우 여부로 응답을 생성한다.
   */
  public static FollowUserResponseDto from(User user, boolean isFollowing) {
    return FollowUserResponseDto.builder()
        .publicUserId(user.getPublicUserId())
        .name(user.getName())
        .profileImage(user.getProfileImgUrl())
        .isFollowing(isFollowing)
        .build();
  }
}
