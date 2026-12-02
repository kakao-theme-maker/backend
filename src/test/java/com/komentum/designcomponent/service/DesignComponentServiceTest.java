package com.komentum.designcomponent.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.komentum.designcomponent.domain.DesignComponent;
import com.komentum.designcomponent.dto.CreateDesignComponentRequest;
import com.komentum.designcomponent.repository.DesignComponentRepository;
import com.komentum.global.utils.FileManager;
import com.komentum.global.exception.ResourceNotFoundException;
import com.komentum.test.data.UserDataGenerator;
import com.komentum.test.fixture.component.DesignComponentFixture;
import com.komentum.user.domain.User;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@ActiveProfiles("automated-test")
class DesignComponentServiceTest {

  @Autowired
  private DesignComponentService designComponentService;

  @Autowired
  private DesignComponentRepository designComponentRepository;

  @Autowired
  private UserDataGenerator userDataGenerator;

  @Autowired
  private EntityManager entityManager;

  @MockitoBean
  private FileManager fileManager;

  private User user;

  @BeforeEach
  void setUp() {
    designComponentRepository.deleteAll();
    userDataGenerator.deleteAllUsers();
    reset(fileManager);

    user = userDataGenerator.generateTestUser("service-test@example.com");
  }

  @AfterEach
  void tearDown() {
    designComponentRepository.deleteAll();
    userDataGenerator.deleteAllUsers();
    reset(fileManager);
  }

  @Test
  @DisplayName("다중 업로드 중 하나 실패하면 전체 롤백되고 선업로드 파일이 정리된다")
  void createDesignComponents_allOrNothing_whenOneFails() {
    CreateDesignComponentRequest request = CreateDesignComponentRequest.builder()
        .isPublic(true)
        .build();
    MockMultipartFile firstFile = new MockMultipartFile(
        "files",
        "first.png",
        MediaType.IMAGE_PNG_VALUE,
        "first-file".getBytes()
    );
    MockMultipartFile secondFile = new MockMultipartFile(
        "files",
        "second.png",
        MediaType.IMAGE_PNG_VALUE,
        "second-file".getBytes()
    );

    given(fileManager.uploadPublicFile(any(byte[].class), anyString()))
        .willReturn("https://s3.example.com/first-upload.png")
        .willThrow(new RuntimeException("forced upload failure"));

    assertThatThrownBy(
        () -> designComponentService.createDesignComponents(request, java.util.List.of(firstFile,
            secondFile), user))
        .isInstanceOf(RuntimeException.class)
        .hasMessageContaining("forced upload failure");

    assertThat(designComponentRepository.count()).isZero();
    // 첫 번째 파일 업로드에 사용된 파일명으로 정리(삭제)가 수행된다
    ArgumentCaptor<String> uploadedFileNames = ArgumentCaptor.forClass(String.class);
    verify(fileManager, times(2)).uploadPublicFile(any(byte[].class), uploadedFileNames.capture());
    verify(fileManager).deleteFile(uploadedFileNames.getAllValues().get(0));
  }

  @Test
  @Transactional
  @DisplayName("기존 참조용 원시 조회는 비활성 컴포넌트를 보존하고 신규 사용 검증은 거부한다")
  void inactiveComponents_remainAvailableToHistoricalLookups() {
    DesignComponent inactive = DesignComponentFixture.designComponent(user, "image.png");
    inactive.deactivate();
    Integer componentId = designComponentRepository.saveAndFlush(inactive).getDesignComponentId();
    entityManager.clear();

    DesignComponent retained = designComponentService.getEntityById(componentId);
    assertThat(retained.getIsActive()).isFalse();
    assertThat(designComponentService.findByIdIn(List.of(componentId)))
        .extracting(DesignComponent::getDesignComponentId).containsExactly(componentId);
    assertThat(designComponentService.findMapByIdIn(Set.of(componentId)))
        .containsKey(componentId);
    designComponentService.requireActiveComponents(List.of());
    DesignComponent active = DesignComponent.builder().build();
    assertThat(active.getIsActive()).isTrue();
    designComponentService.requireActiveComponents(List.of(active));
    assertThatThrownBy(() -> designComponentService.requireActiveComponents(
        List.of(active, retained)))
        .isInstanceOf(ResourceNotFoundException.class)
        .hasMessageContaining(componentId.toString());
  }
}
