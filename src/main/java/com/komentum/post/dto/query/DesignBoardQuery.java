package com.komentum.post.dto.query;

import com.querydsl.core.annotations.QueryProjection;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;

public class DesignBoardQuery {

  @Getter
  @NoArgsConstructor
  public static class Detail {

    private Long postId;
    private String title;
    private String content;
    private String postPreviewImageName;
    private String userEmail;
    private String userName;
    private LocalDateTime createdAt;
    private Long prefers;
    private Long comments;
    private boolean liked;
    private boolean bookmarked;
    private boolean following;
    private String profileImage;
    private String authorPublicId;

    @QueryProjection
    public Detail(
        Long postId,
        String title,
        String content,
        String postPreviewImageName,
        String userEmail,
        String userName,
        LocalDateTime createdAt,
        Long prefers,
        Long comments,
        boolean liked,
        boolean bookmarked,
        boolean following,
        String profileImage,
        String authorPublicId) {
      this.postId = postId;
      this.title = title;
      this.content = content;
      this.postPreviewImageName = postPreviewImageName;
      this.userEmail = userEmail;
      this.userName = userName;
      this.createdAt = createdAt;
      this.prefers = prefers;
      this.comments = comments;
      this.liked = liked;
      this.bookmarked = bookmarked;
      this.following = following;
      this.profileImage = profileImage;
      this.authorPublicId = authorPublicId;
    }
  }

  @Getter
  public static class Preview {

    private final Long postId;
    private final String title;
    private final String previewImageName;
    private final String userEmail;
    private final LocalDateTime createdAt;
    private final Long prefers;

    @QueryProjection
    public Preview(Long postId, String title, String previewImageName,
        String userEmail, LocalDateTime createdAt, Long prefers) {
      this.postId = postId;
      this.title = title;
      this.previewImageName = previewImageName;
      this.userEmail = userEmail;
      this.createdAt = createdAt;
      this.prefers = prefers;
    }
  }
}
