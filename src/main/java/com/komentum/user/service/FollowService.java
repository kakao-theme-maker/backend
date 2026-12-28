package com.komentum.user.service;

import com.komentum.global.utils.StringUtils;
import com.komentum.user.domain.Follow;
import com.komentum.user.domain.User;
import com.komentum.user.dto.FollowUserResponseDto;
import com.komentum.user.repository.FollowRepository;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class FollowService {

  private static final int MAX_PAGE_SIZE = 100;
  private static final Sort RECENT_FOLLOW_FIRST =
      Sort.by(Sort.Direction.DESC, "followedAt", "followId");

  private final FollowRepository followRepository;
  private final UserEntityFinder userEntityFinder;

  public void follow(String followerPublicUserId, String followeePublicUserId) {
    User follower = userEntityFinder.findUserEntity(followerPublicUserId);
    User followee = userEntityFinder.findUserEntity(followeePublicUserId);

    if (follower.getUserId().equals(followee.getUserId())) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Users cannot follow themselves");
    }
    if (followRepository.existsByFollowerAndFollowee(follower, followee)) {
      return;
    }

    try {
      followRepository.saveAndFlush(new Follow(follower, followee));
    } catch (DataIntegrityViolationException e) {
      if (!followRepository.existsByFollowerAndFollowee(follower, followee)) {
        throw e;
      }
    }
  }

  @Transactional
  public void unfollow(String followerPublicUserId, String followeePublicUserId) {
    User follower = userEntityFinder.findUserEntity(followerPublicUserId);
    User followee = userEntityFinder.findUserEntity(followeePublicUserId);
    followRepository.deleteByFollowerAndFollowee(follower, followee);
  }

  /**
   * 대상 사용자를 팔로우하는 사용자 목록을 최근 팔로우 순으로 조회한다.
   *
   * @param publicUserId 대상 사용자의 공개 ID
   * @param viewerPublicUserId 팔로우 여부의 기준이 되는 조회자의 공개 ID
   * @param keyword 이름 검색어 (null 또는 공백이면 전체 조회)
   * @param pageable 페이지 번호와 크기 (정렬은 무시한다)
   * @throws com.komentum.global.exception.ResourceNotFoundException 대상 사용자가 없는 경우
   */
  public Page<FollowUserResponseDto> findFollowers(String publicUserId, String viewerPublicUserId,
      String keyword, Pageable pageable) {
    User user = userEntityFinder.findUserEntity(publicUserId);
    Pageable followPageable = toFollowPageable(pageable);
    String normalizedKeyword = StringUtils.normalizeKeyword(keyword);
    Page<Follow> follows = normalizedKeyword != null
        ? followRepository.findByFolloweeAndFollower_NameContainingIgnoreCase(
        user, normalizedKeyword, followPageable)
        : followRepository.findByFollowee(user, followPageable);
    return toResponsePage(follows, Follow::getFollower, viewerPublicUserId);
  }

  /**
   * 대상 사용자가 팔로우하는 사용자 목록을 최근 팔로우 순으로 조회한다.
   *
   * @param publicUserId 대상 사용자의 공개 ID
   * @param viewerPublicUserId 팔로우 여부의 기준이 되는 조회자의 공개 ID
   * @param keyword 이름 검색어 (null 또는 공백이면 전체 조회)
   * @param pageable 페이지 번호와 크기 (정렬은 무시한다)
   * @throws com.komentum.global.exception.ResourceNotFoundException 대상 사용자가 없는 경우
   */
  public Page<FollowUserResponseDto> findFollowing(String publicUserId, String viewerPublicUserId,
      String keyword, Pageable pageable) {
    User user = userEntityFinder.findUserEntity(publicUserId);
    Pageable followPageable = toFollowPageable(pageable);
    String normalizedKeyword = StringUtils.normalizeKeyword(keyword);
    Page<Follow> follows = normalizedKeyword != null
        ? followRepository.findByFollowerAndFollowee_NameContainingIgnoreCase(
        user, normalizedKeyword, followPageable)
        : followRepository.findByFollower(user, followPageable);
    return toResponsePage(follows, Follow::getFollowee, viewerPublicUserId);
  }

  private Pageable toFollowPageable(Pageable pageable) {
    return PageRequest.of(pageable.getPageNumber(),
        Math.min(pageable.getPageSize(), MAX_PAGE_SIZE), RECENT_FOLLOW_FIRST);
  }

  private Page<FollowUserResponseDto> toResponsePage(Page<Follow> follows,
      Function<Follow, User> userExtractor, String viewerPublicUserId) {
    List<User> users = follows.getContent().stream().map(userExtractor).toList();
    Set<Long> followedUserIds = users.isEmpty()
        ? Set.of()
        : followRepository.findFollowedUserIds(viewerPublicUserId, users);
    return follows.map(follow -> {
      User user = userExtractor.apply(follow);
      return FollowUserResponseDto.from(user, followedUserIds.contains(user.getUserId()));
    });
  }
}
