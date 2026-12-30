package com.komentum.post.mapper;

import com.komentum.global.utils.DateUtils;
import com.komentum.designcomponent.domain.ComponentType;
import com.komentum.designcomponent.domain.DesignComponent;
import com.komentum.designcomponent.enums.TypeCode;
import com.komentum.post.domain.DesignBoard;
import com.komentum.post.domain.Tag;
import com.komentum.post.dto.BoardComponentTypeDto;
import com.komentum.post.dto.DesignBoardDto.DesignBoardAssetDto;
import com.komentum.post.dto.DesignBoardDto.DesignBoardDetailDto;
import com.komentum.post.dto.DesignBoardDto.DesignBoardPreviewDto;
import com.komentum.post.dto.DesignBoardDto.DesignComponentMappingDto;
import com.komentum.post.dto.TagDto.TagResponse;
import com.komentum.post.dto.query.DesignBoardQuery;
import com.komentum.post.facade.BoardManagementHelper;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class DesignBoardMapperSupport {

  /**
   * 활성 에셋의 타입만 모아 TypeCode 기준으로 중복을 제거한다.
   * 입력 연결과 타입을 순회하며 처음 발견한 순서를 유지한다.
   */
  public List<BoardComponentTypeDto> toComponentTypeDtos(List<DesignBoard> designBoards) {
    Map<TypeCode, BoardComponentTypeDto> componentTypeMap = new LinkedHashMap<>();
    for (DesignBoard designBoard : designBoards) {
      if (!Boolean.TRUE.equals(designBoard.getDesignComponent().getIsActive())) {
        continue;
      }
      ComponentType componentType = designBoard.getComponentType();
      componentTypeMap.putIfAbsent(componentType.getTypeCode(),
          BoardComponentTypeDto.from(componentType));
    }
    return List.copyOf(componentTypeMap.values());
  }

  /**
   * 활성 에셋의 게시글 매핑을 에셋별 타입 코드 목록으로 묶어 반환한다.
   */
  public List<DesignComponentMappingDto> toDesignComponentMappings(List<DesignBoard> designBoards) {
    Map<Integer, List<TypeCode>> mappings = new LinkedHashMap<>();
    for (DesignBoard designBoard : designBoards) {
      if (!Boolean.TRUE.equals(designBoard.getDesignComponent().getIsActive())) {
        continue;
      }
      Integer designComponentId = designBoard.getDesignComponent().getDesignComponentId();
      mappings.computeIfAbsent(designComponentId, id -> new ArrayList<>())
          .add(designBoard.getComponentType().getTypeCode());
    }
    return mappings.entrySet().stream()
        .map(entry -> DesignComponentMappingDto.builder()
            .designComponentId(entry.getKey())
            .typeCodes(List.copyOf(entry.getValue()))
            .build())
        .toList();
  }

  /**
   * 에셋마다 이미지 URL과 타입 코드 목록을 하나로 묶어 반환한다. 입력 순서를 유지한다.
   */
  private List<DesignBoardAssetDto> toAssetDtos(List<DesignBoard> designBoards,
      BoardManagementHelper helper) {
    Map<Integer, DesignBoardAssetDto> assets = new LinkedHashMap<>();
    for (DesignBoard designBoard : designBoards) {
      DesignComponent component = designBoard.getDesignComponent();
      assets.computeIfAbsent(component.getDesignComponentId(), id -> new DesignBoardAssetDto(id,
              helper.findPreviewImageUrl(component.getFileName()), new ArrayList<>()))
          .getTypeCodes().add(designBoard.getComponentType().getTypeCode());
    }
    return List.copyOf(assets.values());
  }

  /**
   * 게시글 정보에 타입 목록과 선택한 대분류의 에셋 목록을 합쳐 목록 응답을 만든다.
   * 첫 번째 에셋의 이미지를 대표 이미지(previewImageUrl)로 쓴다.
   *
   * @param componentTypes 대분류와 관계없이 모든 활성 에셋의 타입
   * @param groupBoards 선택한 대분류의 활성 에셋 연결 (에셋 ID 순서)
   */
  public DesignBoardPreviewDto toDesignBoardPreviewDto(
      DesignBoardQuery.Preview preview,
      BoardManagementHelper helper,
      List<BoardComponentTypeDto> componentTypes,
      List<DesignBoard> groupBoards
  ) {
    List<DesignBoardAssetDto> groupAssets = toAssetDtos(groupBoards, helper);
    return DesignBoardPreviewDto.builder()
        .postId(preview.getPostId())
        .title(preview.getTitle())
        .previewImageUrl(groupAssets.isEmpty() ? null : groupAssets.get(0).getImageUrl())
        .userEmail(preview.getUserEmail())
        .createdAt(DateUtils.convertToDateString(preview.getCreatedAt()))
        .prefers(preview.getPrefers())
        .componentTypes(componentTypes)
        .groupAssets(groupAssets)
        .build();
  }

  public DesignBoardDetailDto toDesignBoardDetailDto(
      DesignBoardQuery.Detail detail,
      List<Tag> tags,
      List<String> previewImageList,
      List<BoardComponentTypeDto> componentTypes
  ) {
    return DesignBoardDetailDto.builder()
        .postId(detail.getPostId())
        .title(detail.getTitle())
        .content(detail.getContent())
        .userEmail(detail.getUserEmail())
        .userName(detail.getUserName())
        .authorPublicId(detail.getAuthorPublicId())
        .createdAt(DateUtils.convertToDateString(detail.getCreatedAt()))
        .previewImageUrl(previewImageList)
        .prefers(detail.getPrefers())
        .comments(detail.getComments())
        .tags(tags.stream().map(TagResponse::from).toList())
        .liked(detail.isLiked())
        .bookmarked(detail.isBookmarked())
        .following(detail.isFollowing())
        .profileImage(detail.getProfileImage())
        .componentTypes(componentTypes)
        .build();
  }
}
