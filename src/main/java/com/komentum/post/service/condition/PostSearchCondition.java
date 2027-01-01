package com.komentum.post.service.condition;

import com.komentum.designcomponent.enums.TypeCode;
import com.komentum.designcomponent.enums.TypeCodeGroup;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class PostSearchCondition {

  private String authorPublicId;
  private String keyword;
  private TypeCode typeCode;
  private TypeCodeGroup typeCodeGroup;
  private List<Long> pinnedPostIds = new ArrayList<>();

  public PostSearchCondition withAuthorPublicId(String authorPublicId) {
    this.authorPublicId = authorPublicId;
    return this;
  }

  public PostSearchCondition withKeyword(String keyword) {
    this.keyword = keyword == null || keyword.isBlank() ? null : keyword.trim();
    return this;
  }

  public PostSearchCondition withTypeCode(TypeCode typeCode) {
    this.typeCode = typeCode;
    return this;
  }

  /**
   * 조회할 대분류를 지정한다. 정렬에만 쓰는 typeCode와 달리, 이 대분류의 활성 에셋이 없는 게시글은 결과에서 제외한다.
   */
  public PostSearchCondition withTypeCodeGroup(TypeCodeGroup typeCodeGroup) {
    this.typeCodeGroup = typeCodeGroup;
    return this;
  }

  public PostSearchCondition withPinnedPostIds(List<Long> pinnedPostIds) {
    this.pinnedPostIds = pinnedPostIds;
    return this;
  }
}
