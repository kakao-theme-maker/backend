package com.komentum.post.dto;

import com.komentum.post.dto.TagDto.TagCreateDto;
import com.komentum.post.dto.TagDto.TagResponse;
import com.komentum.post.dto.TagDto.TagUpdateDto;
import com.komentum.theme.core.dto.ThemeDesignAssetDto;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

// TODO: 태그 기능 필요 시 추후 태그 부분 주석 제거하기
public class ThemeBoardDto {

  @Data
  @Builder
  @NoArgsConstructor
  @AllArgsConstructor
  @Schema(description = "테마 게시글 상세정보 응답 DTO")
  public static class ThemeBoardDetailDto {

    @Schema(description = "게시글 ID")
    private Long postId;

    @Schema(description = "게시글 제목")
    private String title;

    @Schema(description = "게시글 내용")
    private String content;

    @Schema(description = "테마 데이터 ID")
    private Integer themeComponentId;

    @Schema(description = "작성자 이메일")
    private String userEmail;

    @Schema(description = "작성자 이름")
    private String userName;

    @Schema(description = "게시글 작성자 공개 식별자")
    private String authorPublicId;

    @Schema(description = "게시글 생성일")
    private String createdAt;

    @Schema(description = "게시글 대표 이미지 URL", example = "https://sample.com")
    private List<String> previewImageUrl;

    @Schema(description = "게시글 좋아요 수")
    private Long prefers;

    @Schema(description = "댓글 수")
    private Long comments;

    @Schema(description = "태그 목록")
    private List<TagResponse> tags;

    @Schema(description = "현재 사용자의 좋아요 여부 (비인증 사용자는 false)")
    private boolean liked;

    @Schema(description = "현재 사용자의 북마크 저장 여부 (비인증 사용자는 false)")
    private boolean bookmarked;

    @Schema(description = "현재 사용자의 게시글 작성자 팔로우 여부 (비인증 사용자는 false)")
    private boolean following;

    @Schema(description = "사용자 프로필 이미지")
    private String profileImage;

    @Schema(description = "테마에 사용된 에셋 정보")
    private List<ThemeDesignAssetDto> themeDesignAssetDtoList;
  }

  @Data
  @Builder
  @NoArgsConstructor
  @AllArgsConstructor
  @Schema(description = "테마 게시글 간략정보 응답 DTO")
  public static class ThemeBoardPreviewDto {

    @Schema(description = "게시글 ID")
    private Long postId;

    @Schema(description = "테마 데이터 ID")
    private Integer themeComponentId;

    @Schema(description = "게시글 제목")
    private String title;

    @Schema(description = "게시글 대표 이미지 URL", example = "https://sample.com")
    private String previewImageUrl;

    @Schema(description = "게시글 작성자 이메일")
    private String userEmail;

    @Schema(description = "게시글 생성일")
    private String createdAt;

    @Schema(description = "게시글 좋아요 수")
    private Long prefers;
  }

  @Data
  @Builder
  @NoArgsConstructor
  @AllArgsConstructor
  @Schema(
      description = """
          테마 게시글 생성 요청 DTO
          
          - title (String, not null) : 새로운 게시글 제목
          - content (String, not null) : 새로운 게시글 내용
          - publicFlag (String, optional) : 게시글 공개 여부 (null 허용)
          - themeComponentId (String, optional) : 게시글을 생성할 theme component ID
          
          - post_tags (List<TagCreateDto>, optional) : 생성할 게시글 태그 목록 (전체 덮어쓰기)
            - TagCreateDto 구조:
              - tag_name (String, not null) : 생성할 태그 이름
          """
  )
  public static class ThemeBoardCreateDto {

    @Schema(description = "게시글 ID")
    @Size(max = 100, message = "title must be at most 100 characters")
    String title;

    @Schema(description = "게시글 내용")
    @Size(max = 2000, message = "content must be at most 2000 characters")
    String content;

    @Schema(description = "생성할 게시글의 태그 목록")
    List<TagCreateDto> postTags;

    @Schema(description = "테마 데이터 ID")
    int themeComponentId;

    @Schema(description = "게시글 공개여부")
    boolean publicFlag;
  }

  @Data
  @Builder
  @NoArgsConstructor
  @AllArgsConstructor
  @Schema(
      description = """
          테마 게시글 수정 요청 DTO
          
          - title (String, optional) : 새로운 게시글 제목 (null 허용)
          - content (String, optional) : 새로운 게시글 내용 (null 허용)
          - publicFlag (String, optional) : 게시글 공개 여부 (null 허용)
          
          - post_tags (List<TagUpdateDto>, optional) : 게시글 태그 목록 (전체 덮어쓰기)
            - TagUpdateDto 구조:
              - tag_name (String, not null) : 생성할 태그 이름
          """
  )
  public static class ThemeBoardUpdateDto {

    @Schema(description = "게시글 제목")
    @Size(max = 100, message = "title must be at most 100 characters")
    String title;

    @Schema(description = "게시글 내용")
    @Size(max = 2000, message = "content must be at most 2000 characters")
    String content;

    @Schema(description = "게시글의 태그 목록 ( 요청으로 받는 tag 목록으로 덮어쓰기 진행 )")
    List<TagUpdateDto> postTags;

    @Schema(description = "게시글 공개여부")
    boolean publicFlag;
  }
}
