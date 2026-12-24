package com.komentum.user.service;

import com.komentum.global.exception.ResourceNotFoundException;
import com.komentum.global.security.UserRole;
import com.komentum.global.utils.FileManager;
import com.komentum.post.facade.BoardManagementHelper;
import com.komentum.post.service.PostService;
import com.komentum.user.domain.User;
import com.komentum.user.dto.UserBirthUpdateDto;
import com.komentum.user.dto.UserGenderUpdateDto;
import com.komentum.user.dto.UserProfileUpdateDto;
import com.komentum.user.dto.UserPublicResponseDto;
import com.komentum.user.dto.UserResponseDto;
import com.komentum.user.repository.FollowRepository;
import com.komentum.user.repository.UserRepository;
import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

@Slf4j
@Service
public class UserService implements UserEntityFinder {

  private final UserRepository userRepository;
  private final FollowRepository followRepository;
  private final PostService postService;
  private final BoardManagementHelper boardManagementHelper;
  private final FileManager fileManager;

  public UserService(UserRepository userRepository,
      FollowRepository followRepository,
      PostService postService,
      BoardManagementHelper boardManagementHelper,
      FileManager fileManager) {
    this.userRepository = userRepository;
    this.followRepository = followRepository;
    this.postService = postService;
    this.boardManagementHelper = boardManagementHelper;
    this.fileManager = fileManager;
  }

  public UserResponseDto getUserByPublicId(String publicUserId) {
    User user = findUserEntityByPublicId(publicUserId);
    //팔로워 수
    int followers = followRepository.countByFollowee_PublicUserId(publicUserId);
    //팔로잉 수
    int following = followRepository.countByFollower_PublicUserId(publicUserId);
    //업로드 수
    int uploads = postService.countPost(publicUserId);
    return UserResponseDto.from(user, followers, following, uploads, user.getProfileImgUrl());
  }

  /**
   * 사용자의 공개 프로필과 조회자의 팔로우 여부를 조회한다. 게스트의 팔로우 여부는 항상 false다.
   *
   * @param publicUserId 조회 대상의 공개 ID
   * @param viewerPublicUserId 조회자의 공개 ID
   * @param viewerRole 조회자의 역할
   * @return 공개 프로필과 조회자의 팔로우 여부
   * @throws RuntimeException 해당 공개 ID의 사용자가 없는 경우
   */
  public UserPublicResponseDto getPublicUserByPublicId(String publicUserId,
      String viewerPublicUserId, UserRole viewerRole) {
    User user = findUserEntityByPublicId(publicUserId);
    int followers = followRepository.countByFollowee_PublicUserId(publicUserId);
    int following = followRepository.countByFollower_PublicUserId(publicUserId);
    int uploads = postService.countPost(publicUserId);
    boolean followedByMe = viewerRole != UserRole.GUEST
        && followRepository.existsByFollower_PublicUserIdAndFollowee(viewerPublicUserId, user);
    return UserPublicResponseDto.from(user, followers, following, uploads,
        user.getProfileImgUrl(), followedByMe);
  }

  public User findUserEntity(String PublicUserId) {
    return userRepository.findByPublicUserId(PublicUserId)
        .orElseThrow(() -> new ResourceNotFoundException("user not found"));
  }

  public User findUserEntityByEmail(String userEmail) {
    return userRepository.findByUserEmail(userEmail)
        .orElseThrow(() -> new RuntimeException("user not found"));
  }

  public User findUserEntityByPublicId(String PublicUserId) {
    return userRepository.findByPublicUserId(PublicUserId)
        .orElseThrow(() -> new RuntimeException("user not found"));
  }

  // 유저 프로필 수정
  @Transactional
  public UserResponseDto updateUserProfile(String publicUserId, UserProfileUpdateDto updateDto) {
    User user = findUserEntityByPublicId(publicUserId);
    if (updateDto.getName() != null) {
      user.setName(updateDto.getName());
    }
    if (updateDto.getIntroduce() != null) {
      user.setIntroduce(updateDto.getIntroduce());
    }
    return getUserByPublicId(publicUserId);
  }

  // 유저 프로필 이미지 수정
  @Transactional
  public UserResponseDto updateUserProfileImage(String publicUserId, MultipartFile profileImage) {
    User user = findUserEntityByPublicId(publicUserId);
    String oldImageFileName = resolveDeletableProfileImageName(user);

    // 새 이미지 업로드
    String newImageFileName = boardManagementHelper.savePreviewImageIfPresent(User.class,
        profileImage);

    try {
      String newImageUrl = boardManagementHelper.findPreviewImageUrl(newImageFileName);
      user.setProfileImgUrl(newImageUrl);
      user.setProfileImgName(newImageFileName);
      UserResponseDto response = getUserByPublicId(publicUserId);
      registerProfileImageCleanup(oldImageFileName, newImageFileName);
      return response;
    } catch (Exception e) {
      // DB 업데이트 실패 시 새로 업로드한 파일 삭제
      boardManagementHelper.deleteFileSilently(newImageFileName, "프로필 이미지 수정 실패로 인한 파일 롤백 실패");
      throw e;
    }
  }

  private void registerProfileImageCleanup(String oldImageFileName, String newImageFileName) {
    if (!TransactionSynchronizationManager.isSynchronizationActive()) {
      throw new IllegalStateException(
          "Profile image update requires an active transaction synchronization");
    }
    TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
      @Override
      public void afterCommit() {
        deleteOldProfileImage(oldImageFileName);
      }

      @Override
      public void afterCompletion(int status) {
        if (status == TransactionSynchronization.STATUS_ROLLED_BACK) {
          boardManagementHelper.deleteFileSilently(newImageFileName, "프로필 이미지 수정 실패로 인한 파일 롤백 실패");
        }
      }
    });
  }

  private void deleteOldProfileImage(String oldImageFileName) {
    if (oldImageFileName == null) {
      return;
    }
    boardManagementHelper.deleteFileSilently(oldImageFileName, "프로필 이미지 수정 시 기존 이미지 삭제 실패");
  }

  // 유저 성별 수정
  @Transactional
  public UserResponseDto updateUserGender(String publicUserId, UserGenderUpdateDto updateDto) {
    User user = findUserEntityByPublicId(publicUserId);
    user.setGender(updateDto.getGender());
    return getUserByPublicId(publicUserId);
  }

  // 유저 생년월일 수정
  @Transactional
  public UserResponseDto updateUserBirth(String publicUserId, UserBirthUpdateDto updateDto) {
    User user = findUserEntityByPublicId(publicUserId);
    user.setBirth(updateDto.getBirth());
    return getUserByPublicId(publicUserId);
  }

  private String resolveDeletableProfileImageName(User user) {
    if (user.getProfileImgName() != null) {
      return user.getProfileImgName();
    }
    String profileImgUrl = user.getProfileImgUrl();
    if (profileImgUrl == null) {
      return null;
    }
    try {
      return fileManager.convertUrlToFileName(profileImgUrl);
    } catch (IllegalArgumentException e) {
      return null;
    }
  }
}
