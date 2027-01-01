package com.komentum.post.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.komentum.designcomponent.domain.DesignComponent;
import com.komentum.designcomponent.enums.TypeCode;
import com.komentum.designcomponent.enums.TypeCodeGroup;
import com.komentum.global.exception.ResourceNotFoundException;
import com.komentum.post.domain.DesignBoard;
import com.komentum.post.dto.DesignBoardDownloadDto;
import com.komentum.post.repository.DesignBoardRepository;
import com.komentum.post.repository.DesignBoardRepositorySupport;
import com.komentum.test.fixture.component.ComponentTypeFixture;
import com.komentum.test.fixture.component.DesignComponentFixture;
import com.komentum.test.fixture.post.DesignBoardFixture;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DesignBoardServiceTest {

  private static final Long POST_ID = 1L;
  private static final String UUID_REGEX =
      "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";

  @Mock
  private DesignBoardRepository designBoardRepository;

  @Mock
  private DesignBoardRepositorySupport designBoardRepositorySupport;

  @Mock
  private JPAQueryFactory queryFactory;

  @InjectMocks
  private DesignBoardService designBoardService;

  private DesignBoard board(DesignComponent component, TypeCode typeCode) {
    return DesignBoardFixture.designBoard(null, component,
        ComponentTypeFixture.componentType(typeCode));
  }

  private DesignBoard board(int componentId, String fileName, TypeCode typeCode) {
    return board(DesignComponentFixture.designComponent(componentId, fileName), typeCode);
  }

  private void givenBoards(DesignBoard... boards) {
    when(designBoardRepository.findWithDesignComponentByPost_PostIdIn(List.of(POST_ID)))
        .thenReturn(List.of(boards));
  }

  private List<String> entryPaths(TypeCodeGroup typeCodeGroup) {
    return designBoardService.findDownloadEntries(POST_ID, typeCodeGroup).stream()
        .map(DesignBoardDownloadDto.Entry::entryPath)
        .toList();
  }

  /**
   * UUID는 호출마다 달라지므로, {앞부분}_{UUID}{확장자} 형식의 정규식을 만든다.
   */
  private static String uuidPath(String prefix, String extension) {
    return Pattern.quote(prefix) + "_" + UUID_REGEX + Pattern.quote(extension);
  }

  private static void assertPaths(List<String> actual, String... expectedRegexes) {
    assertThat(actual).hasSize(expectedRegexes.length);
    for (int i = 0; i < expectedRegexes.length; i++) {
      assertThat(actual.get(i)).matches(expectedRegexes[i]);
    }
  }

  @Test
  @DisplayName("경로 구분자가 섞인 파일명은 파일명만 남기고 UUID는 확장자 앞에 붙는다")
  void findDownloadEntries_normalizesPathSeparatorsAndKeepsExtension() {
    givenBoards(
        board(1, "folder\\sub/abc.png", TypeCode.COMMON_ICO_THEME),
        board(2, "C:\\tmp\\def.jpg", TypeCode.TABBAR_STYLE_BACKGROUND_IMAGE),
        board(3, "noExtension", TypeCode.PASSCODE_BACKGROUND_IMAGE));

    assertPaths(entryPaths(null),
        uuidPath("COMMON_THEME_ICON/commonIcoTheme_abc", ".png"),
        uuidPath("TABBAR_BACKGROUND/tabbarStyleBackgroundImage_def", ".jpg"),
        uuidPath("PASSCODE_BACKGROUND/passcodeBackgroundImage_noExtension", ""));
  }

  @Test
  @DisplayName("같은 타입에 같은 이미지가 여러 개여도 UUID로 경로가 겹치지 않는다")
  void findDownloadEntries_sameTypeSameFileName_hasUniquePaths() {
    givenBoards(
        board(1, "same.png", TypeCode.TABBAR_STYLE_BACKGROUND_IMAGE),
        board(2, "same.png", TypeCode.TABBAR_STYLE_BACKGROUND_IMAGE));

    List<String> paths = entryPaths(null);

    assertPaths(paths,
        uuidPath("TABBAR_BACKGROUND/tabbarStyleBackgroundImage_same", ".png"),
        uuidPath("TABBAR_BACKGROUND/tabbarStyleBackgroundImage_same", ".png"));
    assertThat(paths).doesNotHaveDuplicates();
  }

  @Test
  @DisplayName("같은 에셋이 여러 타입에 연결되면 타입별로 각각 포함한다")
  void findDownloadEntries_sameComponentMultipleTypes_includedPerType() {
    DesignComponent component = DesignComponentFixture.designComponent(1, "icon.png");
    givenBoards(
        board(component, TypeCode.TABBAR_STYLE_FRIENDS_NORMAL_ICON_IMAGE),
        board(component, TypeCode.TABBAR_STYLE_FRIENDS_SELECTED_ICON_IMAGE));

    assertPaths(entryPaths(null),
        uuidPath("TABBAR_ICON/tabbarStyleFriendsNormalIconImage_icon", ".png"),
        uuidPath("TABBAR_ICON/tabbarStyleFriendsSelectedIconImage_icon", ".png"));
  }

  @Test
  @DisplayName("비활성 에셋과 파일명이 null이거나 공백인 에셋은 제외한다")
  void findDownloadEntries_excludesInactiveNullAndBlankFileNames() {
    DesignComponent inactive = DesignComponentFixture.designComponent(1, "inactive.png");
    inactive.deactivate();
    givenBoards(
        board(inactive, TypeCode.COMMON_ICO_THEME),
        board(2, null, TypeCode.COMMON_ICO_THEME),
        board(3, "   ", TypeCode.COMMON_ICO_THEME),
        board(4, "valid.png", TypeCode.COMMON_ICO_THEME));

    assertPaths(entryPaths(null), uuidPath("COMMON_THEME_ICON/commonIcoTheme_valid", ".png"));
  }

  @Test
  @DisplayName("대분류를 지정하면 해당 대분류의 이미지만 포함한다")
  void findDownloadEntries_filtersByTypeCodeGroup() {
    givenBoards(
        board(1, "icon.png", TypeCode.COMMON_ICO_THEME),
        board(2, "tabbar.png", TypeCode.TABBAR_STYLE_BACKGROUND_IMAGE));

    assertPaths(entryPaths(TypeCodeGroup.TABBAR_BACKGROUND),
        uuidPath("TABBAR_BACKGROUND/tabbarStyleBackgroundImage_tabbar", ".png"));
  }

  @Test
  @DisplayName("다운로드할 에셋이 하나도 없으면 ResourceNotFoundException이 발생한다")
  void findDownloadEntries_nothingDownloadable_throwsNotFound() {
    DesignComponent inactive = DesignComponentFixture.designComponent(1, "inactive.png");
    inactive.deactivate();
    givenBoards(board(inactive, TypeCode.COMMON_ICO_THEME));

    assertThatThrownBy(() -> designBoardService.findDownloadEntries(POST_ID, null))
        .isInstanceOf(ResourceNotFoundException.class);
  }

  @Test
  @DisplayName("선택한 대분류의 활성 에셋만 ID 순서로 고르고, 첫 번째 에셋의 파일을 대표 이미지로 사용한다")
  void filterActiveGroupBoards_sortsActiveGroupAssetsById() {
    DesignComponent inactive = DesignComponentFixture.designComponent(2, "inactive.png");
    inactive.deactivate();
    List<DesignBoard> boards = List.of(
        board(4, "larger-id.png", TypeCode.TABBAR_STYLE_CHATS_NORMAL_ICON_IMAGE),
        board(3, "expected.png", TypeCode.TABBAR_STYLE_FRIENDS_NORMAL_ICON_IMAGE),
        board(inactive, TypeCode.TABBAR_STYLE_FRIENDS_NORMAL_ICON_IMAGE),
        board(1, "other-group.png", TypeCode.TABBAR_STYLE_BACKGROUND_IMAGE));

    assertThat(designBoardService.filterActiveGroupBoards(TypeCodeGroup.TABBAR_ICON, boards))
        .extracting(board -> board.getDesignComponent().getDesignComponentId())
        .containsExactly(3, 4);
    assertThat(designBoardService.resolveGroupPreviewImageName(TypeCodeGroup.TABBAR_ICON, boards))
        .isEqualTo("expected.png");
  }

  @Test
  @DisplayName("게시글 ID가 null이면 IllegalArgumentException이 발생한다")
  void findDownloadEntries_nullPostId_throwsIllegalArgument() {
    assertThatThrownBy(() -> designBoardService.findDownloadEntries(null, null))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
