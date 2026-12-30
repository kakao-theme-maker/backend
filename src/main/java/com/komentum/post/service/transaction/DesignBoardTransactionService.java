package com.komentum.post.service.transaction;

import com.komentum.designcomponent.domain.DesignComponent;
import com.komentum.designcomponent.enums.TypeCodeGroup;
import com.komentum.global.exception.ResourceNotFoundException;
import com.komentum.post.domain.DesignBoard;
import com.komentum.post.domain.Post;
import com.komentum.post.domain.Tag;
import com.komentum.post.domain.enums.PostType;
import com.komentum.post.dto.DesignBoardDto.DesignBoardCreateDto;
import com.komentum.post.dto.DesignBoardDto.DesignBoardDetailDto;
import com.komentum.post.dto.DesignBoardDto.DesignBoardUpdateDto;
import com.komentum.post.dto.PostDto.PostCreateDto;
import com.komentum.post.dto.PostDto.PostUpdateDto;
import com.komentum.post.dto.query.DesignBoardQuery;
import com.komentum.post.facade.BoardManagementHelper;
import com.komentum.post.mapper.DesignBoardMapperSupport;
import com.komentum.post.mapper.PostDtoMapper;
import com.komentum.post.repository.DesignBoardRepository;
import com.komentum.post.repository.DesignBoardRepositorySupport;
import com.komentum.post.service.DesignBoardService;
import com.komentum.post.service.PostService;
import com.komentum.post.service.TagService;
import com.komentum.user.domain.User;
import com.komentum.user.service.UserEntityFinder;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class DesignBoardTransactionService {

  private final UserEntityFinder userEntityFinder;
  private final DesignBoardRepositorySupport designBoardRepositorySupport;
  private final DesignBoardMapperSupport designBoardMapperSupport;
  private final BoardManagementHelper helper;
  private final PostDtoMapper postDtoMapper;
  private final PostService postService;
  private final DesignBoardService designBoardService;
  private final TagService tagService;
  private final DesignBoardRepository designBoardRepository;

  /**
   * 활성 에셋이 남은 디자인 게시글의 상세 응답을 이미지·타입·태그와 함께 조립한다.
   *
   * @param typeCodeGroup 조회할 대분류. 생성·수정 응답은 null을 넘기며, 이때는 게시글 전체 대표 이미지를 쓴다
   * @param userIdentifier 사용자 식별자 (비인증 요청은 null)
   * @throws ResourceNotFoundException 게시글 연결이 없거나, 활성 에셋이 하나도 없거나,
   *     선택한 대분류에 활성 에셋이 없는 경우
   */
  @Transactional(readOnly = true)
  public DesignBoardDetailDto findDesignBoardDetail(Long postId, TypeCodeGroup typeCodeGroup,
      String userIdentifier) {
    if (!designBoardRepository.existsByPost_PostId(postId)) {
      throw new ResourceNotFoundException("Design board not found with post id: " + postId);
    }
    User client = userIdentifier == null ? null : userEntityFinder.findUserEntity(userIdentifier);
    DesignBoardQuery.Detail detail = designBoardRepositorySupport
        .findDetailByPostId(postId, typeCodeGroup, client);
    // 게시글이 있어도 선택한 대분류(null이면 전체)에 활성 에셋이 없으면 조회되지 않는다.
    if (detail == null) {
      throw new ResourceNotFoundException("Design board not found with post id: " + postId);
    }
    List<Tag> tags = tagService.findAllByPostId(postId);
    // 비활성 에셋이 섞여 있으면 게시글 전체 대표 이미지를 활성 에셋의 이미지로 바꿔야 하므로, 비활성 에셋도 함께 조회한다.
    List<DesignBoard> designBoards = designBoardService.findWithDesignComponentsByPostId(postId);
    String previewImageName = typeCodeGroup == null
        ? designBoardService.resolveVisiblePreviewImageName(
            postService.getPostByPostId(postId).getPreviewImageName(), designBoards)
        : designBoardService.resolveGroupPreviewImageName(typeCodeGroup, designBoards);
    String previewImageUrl = helper.findPreviewImageUrl(previewImageName);
    List<String> designImageUrls = designBoards.stream()
        .filter(board -> Boolean.TRUE.equals(board.getDesignComponent().getIsActive()))
        .map(DesignBoard::getDesignComponent)
        .collect(Collectors.toMap(DesignComponent::getDesignComponentId,
            Function.identity(), (first, ignored) -> first, LinkedHashMap::new))
        .values().stream()
        .map(component -> helper.findPreviewImageUrl(component.getFileName()))
        .toList();
    List<String> previewImageUrls = Stream.concat(
            Stream.ofNullable(previewImageUrl),
            designImageUrls.stream()
        )
        .filter(Objects::nonNull)
        .toList();
    // 타입과 매핑도 활성 에셋만 대상으로 조립해 이미지와 동일한 노출 정책을 적용한다.
    DesignBoardDetailDto response = designBoardMapperSupport.toDesignBoardDetailDto(
        detail,
        tags,
        previewImageUrls,
        designBoardMapperSupport.toComponentTypeDtos(designBoards));
    response.setDesignComponentMappings(
        designBoardMapperSupport.toDesignComponentMappings(designBoards));
    return response;
  }

  /**
   * 검증된 에셋별 타입 매핑과 태그를 포함하여 디자인 게시글을 생성한다.
   */
  @Transactional
  public Post saveDesignBoardAndGetPost(
      DesignBoardCreateDto createDto,
      List<DesignBoard> designBoards,
      User author,
      String previewImageName) {
    PostCreateDto postCreateDto = postDtoMapper.toPostCreateDto(createDto);
    Post savedPost = postService
        .createPost(postCreateDto, author, previewImageName, PostType.DESIGN_BOARD);
    for (DesignBoard designBoard : designBoards) {
      designBoardService.save(savedPost, designBoard);
    }
    if (createDto.getPostTags() != null) {
      tagService.createTags(savedPost, createDto.getPostTags());
    }
    return savedPost;
  }

  /**
   * 게시글과 태그 및 요청된 매핑을 한 트랜잭션에서 수정하고 이전 대표 이미지명을 반환한다.
   * 매핑 목록이 null이면 기존 연결을 유지하며 파일 저장·삭제는 호출 측에 맡긴다.
   *
   * @throws ResourceNotFoundException 게시글의 에셋 연결이 없는 경우
   */
  @Transactional
  public String updateDesignBoardAndGetOldFileName(
      Long postId,
      DesignBoardUpdateDto updateDto,
      String previewImageName,
      List<DesignBoard> requestedMappings
  ) {
    if (!designBoardRepository.existsByPost_PostId(postId)) {
      throw new ResourceNotFoundException("Design board not found with post id: " + postId);
    }
    // update post info
    PostUpdateDto postUpdateDto = postDtoMapper.toPostUpdateDto(updateDto, previewImageName);
    Post targetPost = postService.getPostByPostId(postId);
    String oldFileName = targetPost.getPreviewImageName();
    targetPost.update(postUpdateDto);
    // update tags
    if (updateDto.getPostTags() != null) {
      tagService.synchronizeTags(targetPost, updateDto.getPostTags());
    }
    // synchronize design boards
    if (requestedMappings != null) {
      designBoardService.synchronizeDesignBoards(targetPost, requestedMappings);
    }
    // retrieve old file name
    return oldFileName;
  }
}
