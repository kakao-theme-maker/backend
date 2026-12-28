package com.komentum.user.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.core.type.TypeReference;
import com.komentum.test.MockMvcUtils;
import com.komentum.test.config.EnableTestProfile;
import com.komentum.test.data.TestDataRemover;
import com.komentum.test.data.scenario.UserScenarioSupport;
import com.komentum.test.data.scenario.UserScenarioSupport.UserScenarioResult;
import com.komentum.test.dto.MockMvcRequestDto;
import com.komentum.test.dto.TestClientDto;
import com.komentum.user.domain.User;
import com.komentum.user.repository.FollowRepository;
import com.komentum.user.repository.UserRepository;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@EnableTestProfile
@AutoConfigureMockMvc
class FollowControllerTest {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private MockMvcUtils mockMvcUtils;

  @Autowired
  private UserScenarioSupport userScenarioSupport;

  @Autowired
  private TestDataRemover testDataRemover;

  @Autowired
  private FollowRepository followRepository;

  @Autowired
  private UserRepository userRepository;

  private UserScenarioResult userScenarioResult;

  @BeforeEach
  void setUp() {
    userScenarioResult = userScenarioSupport.builder()
        .withUsers(4)
        .build();
  }

  @AfterEach
  void tearDown() {
    testDataRemover.deleteAll();
  }

  @Test
  @DisplayName("사용자를 팔로우하고 중복 요청 시 기존 관계를 유지한다")
  void follow_successAndDuplicateMaintainsRelationship() throws Exception {
    User follower = userScenarioResult.users().get(0);
    User followee = userScenarioResult.users().get(1);

    follow(follower, followee.getPublicUserId(), 200);
    follow(follower, followee.getPublicUserId(), 200);

    assertThat(followRepository.existsByFollowerAndFollowee(follower, followee)).isTrue();
    assertThat(followRepository.count()).isEqualTo(1);
  }

  @Test
  @DisplayName("팔로우를 해제하고 관계가 없어도 해제 상태를 유지한다")
  void unfollow_successAndMissingRelationshipMaintainsState() throws Exception {
    User follower = userScenarioResult.users().get(0);
    User followee = userScenarioResult.users().get(1);
    follow(follower, followee.getPublicUserId(), 200);

    unfollow(follower, followee.getPublicUserId(), 204);
    unfollow(follower, followee.getPublicUserId(), 204);

    assertThat(followRepository.count()).isZero();
  }

  @Test
  @DisplayName("자기 자신은 팔로우할 수 없다")
  void follow_self_returnsBadRequest() throws Exception {
    User user = userScenarioResult.getFirstUser();

    follow(user, user.getPublicUserId(), 400);

    assertThat(followRepository.count()).isZero();
  }

  @Test
  @DisplayName("존재하지 않는 사용자는 팔로우하거나 팔로우 해제할 수 없다")
  void followAndUnfollow_missingUser_returnsNotFound() throws Exception {
    User follower = userScenarioResult.getFirstUser();
    String missingPublicUserId = UUID.randomUUID().toString();

    follow(follower, missingPublicUserId, 404);
    unfollow(follower, missingPublicUserId, 404);

    assertThat(followRepository.count()).isZero();
  }

  @Test
  @DisplayName("팔로워 목록은 최근 팔로우 순으로 이름, 프로필 이미지, 조회자의 팔로우 여부를 반환한다")
  void findFollowers_returnsRecentFirstWithViewerFollowState() throws Exception {
    User target = userScenarioResult.users().get(0);
    User viewer = userScenarioResult.users().get(1);
    User other = userScenarioResult.users().get(2);
    other.setProfileImgUrl("https://profile-image.com/other.png");
    userRepository.save(other);
    follow(viewer, target.getPublicUserId(), 200);
    follow(other, target.getPublicUserId(), 200);
    follow(viewer, other.getPublicUserId(), 200);

    findList(viewer, target.getPublicUserId(), "followers", "")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(2))
        .andExpect(jsonPath("$.content[0].publicUserId").value(other.getPublicUserId()))
        .andExpect(jsonPath("$.content[0].name").value(other.getName()))
        .andExpect(jsonPath("$.content[0].profileImage").value(other.getProfileImgUrl()))
        .andExpect(jsonPath("$.content[0].isFollowing").value(true))
        .andExpect(jsonPath("$.content[1].publicUserId").value(viewer.getPublicUserId()))
        .andExpect(jsonPath("$.content[1].isFollowing").value(false));
  }

  @Test
  @DisplayName("팔로잉 목록은 대상이 팔로우한 사용자만 페이지 단위로 반환한다")
  void findFollowing_returnsPagedFollowees() throws Exception {
    User target = userScenarioResult.users().get(0);
    User first = userScenarioResult.users().get(1);
    User second = userScenarioResult.users().get(2);
    follow(target, first.getPublicUserId(), 200);
    follow(target, second.getPublicUserId(), 200);
    follow(first, target.getPublicUserId(), 200);

    findList(target, target.getPublicUserId(), "following", "?page=1&size=1&sort=unknown")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(2))
        .andExpect(jsonPath("$.last").value(true))
        .andExpect(jsonPath("$.content.length()").value(1))
        .andExpect(jsonPath("$.content[0].publicUserId").value(first.getPublicUserId()))
        .andExpect(jsonPath("$.content[0].isFollowing").value(true));
  }

  @Test
  @DisplayName("팔로우 관계가 없으면 빈 목록을 반환한다")
  void findFollowList_withoutRelationship_returnsEmptyPage() throws Exception {
    User user = userScenarioResult.getFirstUser();

    for (String type : new String[]{"followers", "following"}) {
      findList(user, user.getPublicUserId(), type, "")
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.totalElements").value(0))
          .andExpect(jsonPath("$.content").isEmpty());
    }
  }

  @Test
  @DisplayName("존재하지 않는 사용자의 팔로우 목록은 404, 비로그인 요청은 401을 반환한다")
  void findFollowList_missingUserOrAnonymous_isRejected() throws Exception {
    User user = userScenarioResult.getFirstUser();

    for (String type : new String[]{"followers", "following"}) {
      findList(user, UUID.randomUUID().toString(), type, "")
          .andExpect(status().isNotFound());
      mockMvc.perform(get("/api/users/{publicUserId}/" + type, user.getPublicUserId()))
          .andExpect(status().isUnauthorized());
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {"followers", "following"})
  @DisplayName("이름 검색은 부분 일치한 사용자만 최근 팔로우 순으로 페이징하고 전체 개수도 검색 결과를 따른다")
  void findFollowList_withKeyword_filtersBeforePaging(String type) throws Exception {
    User target = userScenarioResult.users().get(0);
    User older = rename(userScenarioResult.users().get(1), "Kim Minsu");
    User unmatched = rename(userScenarioResult.users().get(2), "이영희");
    User newer = rename(userScenarioResult.users().get(3), "minsu Park");
    for (User user : new User[]{older, newer, unmatched}) {
      connect(target, user, type);
    }

    findList(target, target.getPublicUserId(), type, "?size=1", " MINSU ")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(2))
        .andExpect(jsonPath("$.totalPages").value(2))
        .andExpect(jsonPath("$.content.length()").value(1))
        .andExpect(jsonPath("$.content[0].publicUserId").value(newer.getPublicUserId()));
    findList(target, target.getPublicUserId(), type, "?page=1&size=1", "minsu")
        .andExpect(jsonPath("$.content[0].publicUserId").value(older.getPublicUserId()));
  }

  @ParameterizedTest
  @ValueSource(strings = {"followers", "following"})
  @DisplayName("검색어가 비어 있으면 전체를, 일치가 없거나 LIKE 특수문자뿐이면 빈 목록을 반환한다")
  void findFollowList_blankOrUnmatchedKeyword(String type) throws Exception {
    User target = userScenarioResult.users().get(0);
    connect(target, userScenarioResult.users().get(1), type);
    connect(target, userScenarioResult.users().get(2), type);

    for (String blank : new String[]{"", "   "}) {
      findList(target, target.getPublicUserId(), type, "", blank)
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.totalElements").value(2));
    }
    for (String unmatched : new String[]{"없는이름", "%", "_"}) {
      findList(target, target.getPublicUserId(), type, "", unmatched)
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.totalElements").value(0))
          .andExpect(jsonPath("$.content").isEmpty());
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {"followers", "following"})
  @DisplayName("이름 검색어 앞뒤의 전각 공백은 제거하고, 전각 공백뿐이면 전체 목록을 반환한다")
  void findFollowList_ideographicSpaceKeyword_isStripped(String type) throws Exception {
    User target = userScenarioResult.users().get(0);
    User matched = rename(userScenarioResult.users().get(1), "김민수");
    connect(target, matched, type);
    connect(target, rename(userScenarioResult.users().get(2), "이영희"), type);

    for (String keyword : new String[]{"민수", "\u3000민수\u3000"}) {
      findList(target, target.getPublicUserId(), type, "", keyword)
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.totalElements").value(1))
          .andExpect(jsonPath("$.content[0].publicUserId").value(matched.getPublicUserId()));
    }
    findList(target, target.getPublicUserId(), type, "", "\u3000")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(2));
  }

  private User rename(User user, String name) {
    user.setName(name);
    return userRepository.save(user);
  }

  /** 대상의 팔로워 또는 팔로잉 목록에 상대 사용자가 나타나도록 팔로우한다. */
  private void connect(User target, User other, String type) throws Exception {
    if (type.equals("followers")) {
      follow(other, target.getPublicUserId(), 200);
    } else {
      follow(target, other.getPublicUserId(), 200);
    }
  }

  private ResultActions findList(User viewer, String publicUserId, String type, String query,
      String keyword) throws Exception {
    return mockMvc.perform(mockMvcUtils.addAuthentication(
        get("/api/users/" + publicUserId + "/" + type + query).param("keyword", keyword),
        TestClientDto.fromEntity(viewer)));
  }

  private ResultActions findList(User viewer, String publicUserId, String type, String query)
      throws Exception {
    return mockMvc.perform(mockMvcUtils.addAuthentication(
        get("/api/users/" + publicUserId + "/" + type + query),
        TestClientDto.fromEntity(viewer)));
  }

  private void follow(User follower, String followeePublicUserId, int statusCode)
      throws Exception {
    mockMvcUtils.doAuthRequest(
        MockMvcRequestDto.<Void, Void>builder()
            .mockMvc(mockMvc)
            .path(String.format("/api/users/%s/follow", followeePublicUserId))
            .httpMethod(HttpMethod.PUT)
            .clientDto(TestClientDto.fromEntity(follower))
            .statusCode(statusCode)
            .responseType(new TypeReference<>() {
            })
            .build()
    );
  }

  private void unfollow(User follower, String followeePublicUserId, int statusCode)
      throws Exception {
    mockMvcUtils.doAuthRequest(
        MockMvcRequestDto.<Void, Void>builder()
            .mockMvc(mockMvc)
            .path(String.format("/api/users/%s/follow", followeePublicUserId))
            .httpMethod(HttpMethod.DELETE)
            .clientDto(TestClientDto.fromEntity(follower))
            .statusCode(statusCode)
            .responseType(new TypeReference<>() {
            })
            .build()
    );
  }
}
