package com.komentum.user.repository;

import com.komentum.user.domain.Follow;
import com.komentum.user.domain.User;
import java.util.Collection;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface FollowRepository extends JpaRepository<Follow, Long> {

  boolean existsByFollowerAndFollowee(User follower, User followee);

  /**
   * 주어진 공개 ID의 사용자가 대상 사용자를 팔로우하는지 확인한다.
   */
  boolean existsByFollower_PublicUserIdAndFollowee(String followerPublicUserId, User followee);

  long deleteByFollowerAndFollowee(User follower, User followee);

  int countByFollowee_PublicUserId(String publicUserId);

  int countByFollower_PublicUserId(String publicUserId);

  @EntityGraph(attributePaths = "follower")
  Page<Follow> findByFollowee(User followee, Pageable pageable);

  @EntityGraph(attributePaths = "followee")
  Page<Follow> findByFollower(User follower, Pageable pageable);

  /**
   * 대상 사용자의 팔로워 중 이름에 검색어가 포함된 관계만 조회한다. (대소문자 무시)
   */
  @EntityGraph(attributePaths = "follower")
  Page<Follow> findByFolloweeAndFollower_NameContainingIgnoreCase(User followee, String keyword,
      Pageable pageable);

  /**
   * 대상 사용자의 팔로잉 중 이름에 검색어가 포함된 관계만 조회한다. (대소문자 무시)
   */
  @EntityGraph(attributePaths = "followee")
  Page<Follow> findByFollowerAndFollowee_NameContainingIgnoreCase(User follower, String keyword,
      Pageable pageable);

  /**
   * 후보 사용자 중 조회자가 팔로우하고 있는 사용자의 ID만 조회한다.
   *
   * @param followerPublicUserId 조회자의 공개 ID
   * @param followees 팔로우 여부를 확인할 사용자 목록
   */
  @Query("select f.followee.userId from Follow f "
      + "where f.follower.publicUserId = :followerPublicUserId and f.followee in :followees")
  Set<Long> findFollowedUserIds(
      @Param("followerPublicUserId") String followerPublicUserId,
      @Param("followees") Collection<User> followees);
}
