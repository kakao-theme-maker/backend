package com.komentum.test.data.scenario;

import com.komentum.post.domain.Category;
import com.komentum.post.domain.CategoryPost;
import com.komentum.post.domain.DesignBoard;
import com.komentum.post.domain.Post;
import com.komentum.post.domain.Prefer;
import com.komentum.post.domain.ThemeBoard;
import com.komentum.post.domain.enums.PostType;
import com.komentum.seed.seeder.BookmarkSeeder;
import com.komentum.seed.seeder.BookmarkSeeder.BookmarkSeedResult;
import com.komentum.seed.seeder.CategorySeeder;
import com.komentum.seed.seeder.DesignBoardSeeder;
import com.komentum.seed.seeder.PostSeeder;
import com.komentum.seed.seeder.PreferSeeder;
import com.komentum.seed.seeder.ThemeBoardSeeder;
import com.komentum.seed.seeder.ThemeBoardSeeder.ThemeBoardSeedResult;
import com.komentum.designcomponent.domain.ComponentType;
import com.komentum.designcomponent.domain.DesignComponent;
import com.komentum.designcomponent.enums.TypeCode;
import com.komentum.designcomponent.repository.ComponentTypeRepository;
import com.komentum.post.repository.DesignBoardRepository;
import com.komentum.test.fixture.post.DesignBoardFixture;
import com.komentum.theme.core.domain.ThemeComponent;
import com.komentum.user.domain.User;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 어떤 데이터를 생성하는지 테스트에 드러나도록 하기 위한 클래스
 * 적절한 seeder 호출과 잘못된 파라미터 예외 처리에 대한 책임을 갖는다
 * */
@Component
@RequiredArgsConstructor
public class PostScenarioSupport {

  private final PostSeeder postSeeder;
  private final PreferSeeder preferSeeder;
  private final CategorySeeder categorySeeder;
  private final BookmarkSeeder bookmarkSeeder;
  private final ThemeBoardSeeder themeBoardSeeder;
  private final DesignBoardSeeder designBoardSeeder;
  private final ComponentTypeRepository componentTypeRepository;
  private final DesignBoardRepository designBoardRepository;

  public PostScenarioBuilder builder(List<User> users) {
    return new PostScenarioBuilder(users);
  }

  /**
   * PostScenarioBuilder의 결과 클래스
   * */
  public record Result(
      List<Post> posts,
      List<Prefer> prefers,
      List<Category> categories,
      List<Category> bookmarks,
      List<CategoryPost> bookmarkMappings,
      List<ThemeBoard> themeBoards,
      List<DesignBoard> designBoards
  ) {

  }

  /**
   * 게시글 관련 테스트 데이터 생성 시나리오를 조합하는 클래스
   * */
  public class PostScenarioBuilder {

    private final List<User> users;
    private final List<Post> posts = new ArrayList<>();
    private final List<Prefer> prefers = new ArrayList<>();
    private final List<Category> categories = new ArrayList<>();
    private final List<Category> bookmarks = new ArrayList<>();
    private final List<CategoryPost> bookmarkMappings = new ArrayList<>();
    private final List<ThemeBoard> themeBoards = new ArrayList<>();
    private final List<DesignBoard> designBoards = new ArrayList<>();

    public PostScenarioBuilder(List<User> users) {
      this.users = users;
    }

    /**
     * user마다 postPerUser만큼의 "ThemeBoard 성격의 Post" 생성
     * todo : 추후 ThemeBoard 생성 로직으로 대체해야함 ( 우선순위 높음 )
     * */
    @Deprecated
    @Transactional
    public PostScenarioBuilder withThemeBoardPerUser(int postPerUser) {
      if (users.isEmpty()) {
        throw new RuntimeException("user must not be empty");
      }
      posts.addAll(
          postSeeder.seedPerUser(users, postPerUser, "https://test-data.com", PostType.THEME_BOARD)
      );
      return this;
    }

    @Transactional
    public PostScenarioBuilder withThemeBoards(List<ThemeComponent> themeComponents) {
      if (users.isEmpty()) {
        throw new RuntimeException("user must not be empty");
      }
      ThemeBoardSeedResult result = themeBoardSeeder.seedData(themeComponents);
      this.posts.addAll(result.posts());
      this.themeBoards.addAll(result.themeBoards());
      return this;
    }

    @Transactional
    public PostScenarioBuilder withDesignBoardsPerUser(
        int postPerUser,
        Map<User, List<DesignComponent>> designComponentOwnerMap) {
      for (User user : users) {
        List<DesignComponent> components = designComponentOwnerMap.get(user);
        if (components == null || components.isEmpty()) {
          throw new IllegalArgumentException(
              "designComponentOwnerMap users must exists in builder's users");
        }
        for (int i = 0; i < postPerUser; i++) {
          var result = designBoardSeeder.seedWithSinglePost(user, components);
          designBoards.addAll(result.designBoards());
          posts.addAll(result.posts());
        }
      }
      return this;
    }

    /**
     * author 명의의 디자인 게시글 하나를 만들고, 에셋마다 지정한 타입 코드 하나씩 연결한다.
     *
     * @param typeCodeByComponent 에셋별 연결할 타입 코드 (순서 유지를 위해 LinkedHashMap 권장)
     * @throws IllegalArgumentException 매핑이 비어 있거나 DB에 시딩되지 않은 타입 코드가 있는 경우
     */
    @Transactional
    public PostScenarioBuilder withDesignBoardByTypeCode(User author,
        Map<DesignComponent, TypeCode> typeCodeByComponent) {
      if (typeCodeByComponent.isEmpty()) {
        throw new IllegalArgumentException("typeCodeByComponent must not be empty");
      }
      Map<TypeCode, ComponentType> componentTypes = componentTypeRepository
          .findAllByTypeCodeIn(typeCodeByComponent.values()).stream()
          .collect(Collectors.toMap(ComponentType::getTypeCode, Function.identity()));
      Post post = postSeeder.createOne(author, null, PostType.DESIGN_BOARD);
      List<DesignBoard> boards = new ArrayList<>();
      typeCodeByComponent.forEach((component, typeCode) -> {
        ComponentType componentType = componentTypes.get(typeCode);
        if (componentType == null) {
          throw new IllegalArgumentException("component type must be seeded: " + typeCode);
        }
        boards.add(DesignBoardFixture.designBoard(post, component, componentType));
      });
      posts.add(post);
      designBoards.addAll(designBoardRepository.saveAll(boards));
      return this;
    }

    /**
     * 게시글마다 preferPerPost 만큼의 prefer 생성
     */
    @Transactional
    public PostScenarioBuilder withPrefersPerPost(int preferPerPost) {
      return withPrefersPerPost(preferPerPost, 1.0);
    }

    /**
     * 게시글 중 일부(ratio)에 preferPerPost 만큼의 prefer 생성
     */
    @Transactional
    public PostScenarioBuilder withPrefersPerPost(int preferPerPost, double ratio) {
      if (users.isEmpty() || posts.isEmpty()) {
        throw new RuntimeException("user or post must not be empty");
      }
      this.prefers.addAll(preferSeeder.seedPerPost(preferPerPost, users, ratio));
      return this;
    }

    /**
     * 사용자마다 categoryPerUser 만큼의 category 생성
     * */
    @Transactional
    public PostScenarioBuilder withCategoriesPerUser(int categoryPerUser) {
      if (users.isEmpty()) {
        throw new RuntimeException("user must not be empty");
      }
      this.categories.addAll(categorySeeder.seedCategoryPerUser(categoryPerUser, users));
      return this;
    }

    /**
     * category마다 postMappingsPerCategory 만큼의 게시글을 매핑한다
     * */
    @Transactional
    public PostScenarioBuilder withPostMappingsPerCategory(int postMappingPerCategory) {
      if (posts.size() < postMappingPerCategory) {
        throw new RuntimeException("total post size must bigger than post per category count");
      }
      categorySeeder.seedPostMappingsPerCategory(postMappingPerCategory, categories, posts);
      return this;
    }

    /**
     * 사용자마다 전체 게시글 중 bookmarkRatio만큼 북마크에 게시글을 추가한다
     * @param bookmarkRatio 전체 게시글 중 북마크에 추가할 비율 ( 0 ~ 1 )
     * */
    @Transactional
    public PostScenarioBuilder withBookmarkRatio(double bookmarkRatio) {
      if (bookmarkRatio < 0 || bookmarkRatio > 1) {
        throw new IllegalArgumentException("bookmarkRatio must be between 0 and 1");
      }
      BookmarkSeedResult result = bookmarkSeeder.bookmarkByRatio(users, posts, bookmarkRatio);
      bookmarks.addAll(result.bookmarks());
      bookmarkMappings.addAll(result.bookmarkMappings());
      return this;
    }

    public Result build() {
      return new Result(posts, prefers, categories, bookmarks, bookmarkMappings,
          themeBoards, designBoards);
    }
  }
}
