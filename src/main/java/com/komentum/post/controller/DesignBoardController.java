package com.komentum.post.controller;

import com.komentum.designcomponent.enums.TypeCode;
import com.komentum.designcomponent.enums.TypeCodeGroup;
import com.komentum.post.dto.DesignBoardDownloadDto;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import com.komentum.global.dto.CustomUserDetails;
import com.komentum.post.dto.DesignBoardDto.DesignBoardCreateDto;
import com.komentum.post.dto.DesignBoardDto.DesignBoardDetailDto;
import com.komentum.post.dto.DesignBoardDto.DesignBoardPreviewDto;
import com.komentum.post.dto.DesignBoardDto.DesignBoardUpdateDto;
import com.komentum.post.facade.DesignBoardManagementFacade;
import com.komentum.post.service.enums.PostSortType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/design-boards")
@RequiredArgsConstructor
public class DesignBoardController {

  private final DesignBoardManagementFacade designBoardManagementFacade;

  /**
   * 활성 에셋이 있는 게시글의 미리보기를 게시글 단위로 페이지 조회한다.
   * 같은 게시글에 에셋·타입 연결이 여러 개 있어도 한 번만 반환한다.
   */
  @GetMapping
  @Operation(
      summary = "현재 인증된 사용자가 디자인 에셋 게시글 목록을 조회힌다",
      description = "게시글별로 활성 에셋의 타입을 노출하고, 활성 에셋이 없는 게시글은 목록에서 제외합니다. "
          + "일부 에셋이 비활성인 게시글의 대표 이미지는 ID가 가장 작은 활성 에셋의 이미지로 대체합니다.",
      parameters = {
          @Parameter(name = "page", in = ParameterIn.QUERY, description = "페이지 번호 (0부터 시작)",
              schema = @Schema(type = "integer", defaultValue = "0", minimum = "0")),
          @Parameter(name = "size", in = ParameterIn.QUERY, description = "페이지당 게시글 수",
              schema = @Schema(type = "integer", defaultValue = "20", minimum = "1"))
      })
  public ResponseEntity<List<DesignBoardPreviewDto>> findDesignBoards(
      @Parameter(description = "게시글 제목/내용 검색어")
      @RequestParam(value = "keyword", required = false) String keyword,
      @Parameter(description = "component type code")
      @RequestParam(value = "typeCode", required = false) TypeCode typeCode,
      @Parameter(
          description = "정렬 기준",
          schema = @Schema(
              allowableValues = {"CREATED_ASC", "CREATED_DESC", "PREFER_ASC", "PREFER_DESC"},
              defaultValue = "CREATED_DESC"))
      @RequestParam(value = "sortType", defaultValue = "CREATED_DESC")
      PostSortType sortType,
      @Parameter(hidden = true) @PageableDefault(size = 20) Pageable pageable) {
    return ResponseEntity.ok(
        designBoardManagementFacade.findBoardPreviews(pageable, keyword, typeCode, sortType));
  }

  /**
   * 활성 에셋의 이미지·타입만 포함한 디자인 게시글 상세 응답을 반환한다.
   * 게시글이 없거나 모든 에셋이 비활성이면 404로 처리한다.
   *
   * @param userDetails 인증된 사용자 정보 (비인증 요청은 null)
   */
  @GetMapping("/{postId}")
  @Operation(
      summary = "인증 여부와 관계없이 ID=postId인 특정 디자인 에셋 게시글을 조회한다",
      description = "비활성 에셋의 이미지·타입은 제외하며, 일부만 비활성인 경우 대표 이미지는 ID가 가장 작은 활성 에셋의 이미지로 대체합니다. "
          + "게시글이 없거나 활성 에셋이 하나도 없으면 404를 반환합니다.")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "디자인 게시글 조회 성공"),
      @ApiResponse(responseCode = "404", description = "게시글이 없거나 활성 에셋이 하나도 없는 경우")
  })
  public ResponseEntity<DesignBoardDetailDto> findDesignBoardDetail(
      @PathVariable Long postId,
      @AuthenticationPrincipal CustomUserDetails userDetails
  ) {
    return ResponseEntity.ok(
        designBoardManagementFacade.findBoardDetail(postId,
            userDetails == null ? null : userDetails.getPublicUserId()));
  }

  /**
   * 게시글의 활성 에셋 이미지를 zip 파일 하나로 내려준다.
   *
   * @param typeCodeGroup 다운로드할 대분류 (생략하면 전체)
   */
  @GetMapping("/{postId}/download")
  @Operation(
      summary = "인증 여부와 관계없이 ID=postId인 디자인 에셋 게시글의 이미지를 zip으로 다운로드한다",
      description = """
          활성 에셋 이미지만 포함하며 대표 이미지는 포함하지 않습니다.
          typeCodeGroup을 지정하면 해당 대분류의 이미지만, 생략하면 전체 이미지를 내려줍니다.
          zip 내부 경로는 {typeCodeGroup}/{typeCode}_{이미지명}_{UUID}.{확장자}입니다. (typeCode는 camelCase 문자열, UUID는 요청마다 새로 생성)
          저장소에서 읽을 수 없는 파일은 서버 로그를 남기고 zip에서 제외합니다.
          읽을 수 있는 이미지가 하나도 없으면 빈 zip 대신 404를 반환합니다.
          """)
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "zip 다운로드 성공"),
      @ApiResponse(responseCode = "400", description = "지원하지 않는 typeCodeGroup을 요청한 경우"),
      @ApiResponse(responseCode = "404",
          description = "게시글이 없거나, 다운로드할 활성 에셋이 없거나, 저장소에서 읽을 수 있는 이미지가 하나도 없는 경우")
  })
  public ResponseEntity<StreamingResponseBody> downloadDesignBoardAssets(
      @PathVariable Long postId,
      @Parameter(description = "다운로드할 대분류 (생략 시 전체)")
      @RequestParam(value = "typeCodeGroup", required = false) TypeCodeGroup typeCodeGroup
  ) {
    DesignBoardDownloadDto.Result result =
        designBoardManagementFacade.downloadDesignBoardAssets(postId, typeCodeGroup);
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType("application/zip"))
        .header(HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment().filename(result.zipFileName()).build().toString())
        .body(result.body());
  }

  /**
   * 활성 에셋이 남은 디자인 게시글을 게시글 단위의 상세 페이지로 반환한다.
   *
   * @param pinnedPostId 첫 페이지 최상단에 고정할 게시글 ID
   * @param userDetails 인증된 사용자 정보 (비인증 요청은 null)
   */
  @GetMapping("/details")
  @Operation(
      summary = "인증 여부와 관계없이 디자인 에셋 게시글 상세 목록을 조회한다",
      description = """
          비활성 에셋의 이미지·타입을 제외하고, 활성 에셋이 없는 게시글은 목록에서 제외합니다.
          일부 에셋이 비활성인 게시글의 대표 이미지는 ID가 가장 작은 활성 에셋의 이미지로 대체합니다.

          [동작 방식]
          - pinnedPostId가 있는 경우
            - 활성 에셋이 남아 있는 경우 첫 페이지(page=0)에서 해당 게시글을 최상단에 고정한다.
            - pinnedPostId가 null이 아니라면, pinnedPost 작성자의 게시글만 조회한다.
            - pinnedPost는 page=0일 때만 게시된다.
          - pinnedPostId가 없는 경우
            - 일반적인 페이징 기반 조회로 동작한다.
          """)
  public ResponseEntity<List<DesignBoardDetailDto>> findDesignBoardDetails(
      @Parameter(description = "첫 번째 페이지 최상단에 고정할 게시글 ID")
      @RequestParam(value = "pinnedPostId", required = false) Long pinnedPostId,
      @PageableDefault(size = 20, sort = "createdAt") @ParameterObject Pageable pageable,
      @AuthenticationPrincipal CustomUserDetails userDetails
  ) {
    List<DesignBoardDetailDto> response = designBoardManagementFacade
        .findBoardDetails(pageable, pinnedPostId,
            userDetails == null ? null : userDetails.getUsername());
    return ResponseEntity.ok(response);
  }

  /**
   * 디자인 에셋 게시글 생성
   */
  @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @Operation(
      summary = "현재 인증된 사용자가 디자인 에셋 게시글을 작성한다",
      description = "designComponentMappings에 에셋 ID(designComponentId)와 타입 코드 목록(typeCodes)을 전달합니다. "
          + "활성 에셋만 연결할 수 있습니다. 요청에 비활성 에셋이 포함되면 404를 반환하며 게시글을 생성하지 않습니다.")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "디자인 게시글 생성 성공"),
      @ApiResponse(responseCode = "400", description = "매핑이 비어 있거나 중복되거나 지원하지 않는 타입 코드를 요청한 경우"),
      @ApiResponse(responseCode = "404", description = "요청한 에셋이 없거나 비활성 상태이거나 타입 엔티티가 없는 경우")
  })
  public ResponseEntity<DesignBoardDetailDto> createDesignBoard(
      @Valid @RequestPart("boardInfo") DesignBoardCreateDto createDto,
      @RequestPart(value = "previewImage", required = false) MultipartFile previewImage,
      @AuthenticationPrincipal CustomUserDetails userDetails
  ) {
    return ResponseEntity.ok(
        designBoardManagementFacade.createDesignBoard(createDto, previewImage,
            userDetails.getUsername()));
  }

  /**
   * 특정 ID의 디자인 에셋 게시글 수정, 없으면 예외 처리
   *
   */
  @PatchMapping(value = "/{postId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @Operation(
      summary = "현재 인증된 사용자가 자신이 소유한 ID=postId인 디자인 에셋 게시글을 수정한다",
      description = """
          현재 연결된 비활성 에셋은 유지할 수 있지만, 수정 결과에 활성 에셋이 하나 이상 있어야 합니다.
          비활성 에셋의 신규 연결이나 제거 후 재연결은 404를 반환합니다.
          designComponentMappings에는 에셋 ID(designComponentId)와 타입 코드 목록(typeCodes)을 전달합니다.
          designComponentMappings를 생략하거나 null로 보내면 기존 연결을 유지하고, 빈 목록은 400을 반환합니다.
          """)
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "디자인 게시글 수정 성공"),
      @ApiResponse(responseCode = "400", description = "매핑이 비어 있거나 중복되거나 지원하지 않는 타입 코드를 요청한 경우"),
      @ApiResponse(responseCode = "404", description = "게시글·요청 에셋·타입 엔티티가 없거나, 비활성 에셋을 새로 연결하거나, 수정 결과에 활성 에셋이 없는 경우")
  })
  public ResponseEntity<DesignBoardDetailDto> updateDesignBoard(
      @PathVariable Long postId,
      @Valid @RequestPart(value = "boardInfo") DesignBoardUpdateDto updateDto,
      @RequestPart(value = "previewImage", required = false) MultipartFile previewImage,
      @AuthenticationPrincipal CustomUserDetails userDetails
  ) {
    return ResponseEntity.ok(designBoardManagementFacade.updateDesignBoard(
        postId,
        updateDto,
        previewImage,
        userDetails.getUsername())
    );
  }

  /**
   * 특정 디자인 에셋 게시글 삭제
   */
  @DeleteMapping("/{postId}")
  @Operation(summary = "현재 인증된 사용자가 자신이 소유한 ID=postId인 디자인 에셋 게시글을 삭제한다")
  public ResponseEntity<DesignBoardDetailDto> deleteDesignBoard(
      @PathVariable Long postId) {
    designBoardManagementFacade.deleteBoardDetailWithPost(postId);
    return ResponseEntity.noContent().build();
  }
}
