package com.komentum.post.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.komentum.config.WebConfig;
import com.komentum.designcomponent.domain.DesignComponent;
import com.komentum.designcomponent.enums.TypeCode;
import com.komentum.designcomponent.repository.DesignComponentRepository;
import com.komentum.designcomponent.service.seeder.ComponentTypeSeeder;
import com.komentum.global.utils.FileManager;
import com.komentum.post.domain.Post;
import com.komentum.test.MockMvcUtils;
import com.komentum.test.config.EnableTestProfile;
import com.komentum.test.data.TestDataRemover;
import com.komentum.test.data.ZipTestUtils;
import com.komentum.test.data.scenario.DesignComponentScenarioSupport;
import com.komentum.test.data.scenario.PostScenarioSupport;
import com.komentum.test.data.scenario.UserScenarioSupport;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerAdapter;

@SpringBootTest
@EnableTestProfile
@AutoConfigureMockMvc
class DesignBoardDownloadControllerTest {

  // zip 내부 경로 규약 : {typeCodeGroup}/{typeCode}_{이미지명}_{UUID}.{확장자}
  private static final String ICON_PREFIX = "COMMON_THEME_ICON/commonIcoTheme_";
  private static final String MAINVIEW_PREFIX =
      "MAINVIEW_BACKGROUND/mainviewStylePrimaryBackgroundImage_";
  private static final String TABBAR_PREFIX = "TABBAR_BACKGROUND/tabbarStyleBackgroundImage_";

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private MockMvcUtils mockMvcUtils;

  @Autowired
  private FileManager fileManager;

  @Autowired
  private ComponentTypeSeeder componentTypeSeeder;

  @Autowired
  private DesignComponentRepository designComponentRepository;

  @Autowired
  private RequestMappingHandlerAdapter requestMappingHandlerAdapter;

  @Autowired
  private ThreadPoolTaskExecutor designDownloadExecutor;

  @Autowired
  private UserScenarioSupport userScenarioSupport;

  @Autowired
  private DesignComponentScenarioSupport designComponentScenarioSupport;

  @Autowired
  private PostScenarioSupport postScenarioSupport;

  @Autowired
  private TestDataRemover testDataRemover;

  private Post post;
  private DesignComponent iconComponent;
  private DesignComponent mainviewComponent;
  private DesignComponent tabbarComponent;

  @BeforeEach
  void setUp() {
    componentTypeSeeder.upsertComponentType();
    var userResult = userScenarioSupport.builder().withUsers(1).build();
    List<DesignComponent> components = designComponentScenarioSupport
        .builder(userResult.users()).withCountPerUser(3).build().designComponents();
    iconComponent = components.get(0);
    mainviewComponent = components.get(1);
    tabbarComponent = components.get(2);
    // 서로 다른 대분류 타입 3개를 연결한 게시글 하나
    Map<DesignComponent, TypeCode> typeCodeByComponent = new LinkedHashMap<>();
    typeCodeByComponent.put(iconComponent, TypeCode.COMMON_ICO_THEME);
    typeCodeByComponent.put(mainviewComponent, TypeCode.MAINVIEW_STYLE_PRIMARY_BACKGROUND_IMAGE);
    typeCodeByComponent.put(tabbarComponent, TypeCode.TABBAR_STYLE_BACKGROUND_IMAGE);
    post = postScenarioSupport.builder(userResult.users())
        .withDesignBoardByTypeCode(userResult.getFirstUser(), typeCodeByComponent)
        .build().posts().get(0);
    // 저장소는 파일명을 내용으로 하는 이미지를 반환
    Mockito.when(fileManager.download(anyString())).thenAnswer(invocation ->
        new ByteArrayInputStream(invocation.getArgument(0, String.class)
            .getBytes(StandardCharsets.UTF_8)));
  }

  @AfterEach
  void tearDown() {
    testDataRemover.deleteAll();
    Mockito.reset(fileManager);
  }

  private MockHttpServletRequestBuilder downloadRequest(Long postId, String typeCodeGroup) {
    // 실제 요청처럼 쿼리 스트링으로 전달한다. (RegexRequestMatcher는 쿼리 스트링까지 포함해 매칭)
    if (typeCodeGroup == null) {
      return get("/api/design-boards/{postId}/download", postId);
    }
    return get("/api/design-boards/{postId}/download?typeCodeGroup={typeCodeGroup}", postId,
        typeCodeGroup);
  }

  /**
   * UUID는 요청마다 달라지므로, {접두사}{이미지명}_{UUID}{확장자} 형식에 맞는 엔트리의 내용을 찾는다.
   * 해당 엔트리가 없으면 null을 반환한다.
   */
  private static String contentOf(Map<String, String> entries, String prefix,
      DesignComponent component) {
    String fileName = component.getFileName();
    int extensionIndex = fileName.lastIndexOf('.');
    Pattern pattern = Pattern.compile(Pattern.quote(prefix + fileName.substring(0, extensionIndex))
        + "_[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"
        + Pattern.quote(fileName.substring(extensionIndex)));
    return entries.entrySet().stream()
        .filter(entry -> pattern.matcher(entry.getKey()).matches())
        .map(Map.Entry::getValue)
        .findFirst()
        .orElse(null);
  }

  private Map<String, String> downloadAndReadZip(String typeCodeGroup) throws Exception {
    MvcResult result = mockMvcUtils.performAsyncRequest(mockMvc,
        downloadRequest(post.getPostId(), typeCodeGroup));
    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(result.getResponse().getContentType()).isEqualTo("application/zip");
    return ZipTestUtils.readEntries(result.getResponse().getContentAsByteArray());
  }

  @Test
  @DisplayName("비로그인 사용자가 대분류 없이 요청하면 게시글의 활성 에셋 전체를 zip으로 받는다")
  void download_withoutGroup_returnsAllImages() throws Exception {
    Map<String, String> entries = downloadAndReadZip(null);

    assertThat(entries).hasSize(3);
    assertThat(contentOf(entries, ICON_PREFIX, iconComponent))
        .isEqualTo(iconComponent.getFileName());
    assertThat(contentOf(entries, MAINVIEW_PREFIX, mainviewComponent))
        .isEqualTo(mainviewComponent.getFileName());
    assertThat(contentOf(entries, TABBAR_PREFIX, tabbarComponent))
        .isEqualTo(tabbarComponent.getFileName());
  }

  @Test
  @DisplayName("응답은 attachment 헤더와 게시글 ID가 포함된 zip 파일명을 갖는다")
  void download_setsAttachmentFileName() throws Exception {
    MvcResult all = mockMvcUtils.performAsyncRequest(mockMvc,
        downloadRequest(post.getPostId(), null));
    MvcResult grouped = mockMvcUtils.performAsyncRequest(mockMvc,
        downloadRequest(post.getPostId(), "TABBAR_BACKGROUND"));

    assertThat(all.getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION))
        .contains("attachment").contains("design-board-" + post.getPostId() + ".zip");
    assertThat(grouped.getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION))
        .contains("design-board-" + post.getPostId() + "-TABBAR_BACKGROUND.zip");
  }

  @Test
  @DisplayName("대분류를 지정하면 해당 대분류의 이미지만 zip에 담긴다")
  void download_withGroup_returnsOnlyThatGroup() throws Exception {
    Map<String, String> entries = downloadAndReadZip("TABBAR_BACKGROUND");

    assertThat(entries).hasSize(1);
    assertThat(contentOf(entries, TABBAR_PREFIX, tabbarComponent))
        .isEqualTo(tabbarComponent.getFileName());
  }

  @Test
  @DisplayName("비활성 에셋은 zip에서 제외된다")
  void download_excludesInactiveComponent() throws Exception {
    iconComponent.deactivate();
    designComponentRepository.saveAndFlush(iconComponent);

    Map<String, String> entries = downloadAndReadZip(null);

    assertThat(entries).hasSize(2);
    assertThat(contentOf(entries, ICON_PREFIX, iconComponent)).isNull();
  }

  @Test
  @DisplayName("저장소에서 예외가 발생하거나 파일이 없는 이미지는 건너뛰고 나머지를 zip에 담는다")
  void download_skipsUnreadableImages() throws Exception {
    Mockito.when(fileManager.download(iconComponent.getFileName()))
        .thenThrow(new UncheckedIOException(new IOException("not found")));
    Mockito.when(fileManager.download(mainviewComponent.getFileName())).thenReturn(null);

    Map<String, String> entries = downloadAndReadZip(null);

    assertThat(entries).hasSize(1);
    assertThat(contentOf(entries, TABBAR_PREFIX, tabbarComponent))
        .isEqualTo(tabbarComponent.getFileName());
  }

  @Test
  @DisplayName("저장소에서 읽을 수 있는 이미지가 하나도 없으면 빈 zip 대신 404를 반환한다")
  void download_withNoReadableImage_returns404() throws Exception {
    Mockito.when(fileManager.download(anyString())).thenReturn(null);

    mockMvc.perform(downloadRequest(post.getPostId(), null))
        .andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("비동기 스트리밍은 전용 스레드 풀과 명시한 타임아웃을 사용한다")
  void asyncSupport_usesDedicatedExecutorAndTimeout() {
    assertThat(ReflectionTestUtils.getField(requestMappingHandlerAdapter, "taskExecutor"))
        .isSameAs(designDownloadExecutor);
    assertThat(ReflectionTestUtils.getField(requestMappingHandlerAdapter, "asyncRequestTimeout"))
        .isEqualTo(WebConfig.ASYNC_REQUEST_TIMEOUT_MILLIS);
  }

  @Test
  @DisplayName("지원하지 않는 대분류를 요청하면 400을 반환한다")
  void download_withUnknownGroup_returns400() throws Exception {
    mockMvc.perform(downloadRequest(post.getPostId(), "NOT_A_GROUP"))
        .andExpect(status().isBadRequest());
  }

  @Test
  @DisplayName("해당 대분류에 이미지가 없으면 404를 반환한다")
  void download_withEmptyGroup_returns404() throws Exception {
    mockMvc.perform(downloadRequest(post.getPostId(), "PASSCODE_BACKGROUND"))
        .andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("존재하지 않는 게시글이면 404를 반환한다")
  void download_withUnknownPost_returns404() throws Exception {
    mockMvc.perform(downloadRequest(Long.MAX_VALUE, null))
        .andExpect(status().isNotFound());
  }
}
