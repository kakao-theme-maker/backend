package com.komentum.designcomponent.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Arrays;
import java.util.List;
import lombok.Getter;

@Getter
public enum TypeCode {

  // mainview background
  MAINVIEW_STYLE_PRIMARY_BACKGROUND_IMAGE("mainviewStylePrimaryBackgroundImage",
      TypeCodeGroup.MAINVIEW_BACKGROUND),

  // tabbar background
  TABBAR_STYLE_BACKGROUND_IMAGE("tabbarStyleBackgroundImage",
      TypeCodeGroup.TABBAR_BACKGROUND),

  // tabbar icon
  TABBAR_STYLE_FRIENDS_NORMAL_ICON_IMAGE("tabbarStyleFriendsNormalIconImage",
      TypeCodeGroup.TABBAR_ICON),
  TABBAR_STYLE_FRIENDS_SELECTED_ICON_IMAGE("tabbarStyleFriendsSelectedIconImage",
      TypeCodeGroup.TABBAR_ICON),
  TABBAR_STYLE_CHATS_NORMAL_ICON_IMAGE("tabbarStyleChatsNormalIconImage",
      TypeCodeGroup.TABBAR_ICON),
  TABBAR_STYLE_CHATS_SELECTED_ICON_IMAGE("tabbarStyleChatsSelectedIconImage",
      TypeCodeGroup.TABBAR_ICON),
  TABBAR_STYLE_OPEN_CHATS_NORMAL_ICON_IMAGE("tabbarStyleOpenChatsNormalIconImage",
      TypeCodeGroup.TABBAR_ICON),
  TABBAR_STYLE_OPEN_CHATS_SELECTED_ICON_IMAGE("tabbarStyleOpenChatsSelectedIconImage",
      TypeCodeGroup.TABBAR_ICON),
  TABBAR_STYLE_SHOPPING_NORMAL_ICON_IMAGE("tabbarStyleShoppingNormalIconImage",
      TypeCodeGroup.TABBAR_ICON),
  TABBAR_STYLE_SHOPPING_SELECTED_ICON_IMAGE("tabbarStyleShoppingSelectedIconImage",
      TypeCodeGroup.TABBAR_ICON),
  TABBAR_STYLE_MORE_NORMAL_ICON_IMAGE("tabbarStyleMoreNormalIconImage",
      TypeCodeGroup.TABBAR_ICON),
  TABBAR_STYLE_MORE_SELECTED_ICON_IMAGE("tabbarStyleMoreSelectedIconImage",
      TypeCodeGroup.TABBAR_ICON),

  // passcode background
  PASSCODE_BACKGROUND_IMAGE("passcodeBackgroundImage",
      TypeCodeGroup.PASSCODE_BACKGROUND),

  // passcode bullet
  PASSCODE_STYLE_BULLET_FIRST_IMAGE("passcodeStyleBulletFirstImage",
      TypeCodeGroup.PASSCODE_BULLET),
  PASSCODE_STYLE_BULLET_SECOND_IMAGE("passcodeStyleBulletSecondImage",
      TypeCodeGroup.PASSCODE_BULLET),
  PASSCODE_STYLE_BULLET_THIRD_IMAGE("passcodeStyleBulletThirdImage",
      TypeCodeGroup.PASSCODE_BULLET),
  PASSCODE_STYLE_BULLET_FOURTH_IMAGE("passcodeStyleBulletFourthImage",
      TypeCodeGroup.PASSCODE_BULLET),
  PASSCODE_STYLE_BULLET_SELECTED_FIRST_IMAGE("passcodeStyleBulletSelectedFirstImage",
      TypeCodeGroup.PASSCODE_BULLET),
  PASSCODE_STYLE_BULLET_SELECTED_SECOND_IMAGE("passcodeStyleBulletSelectedSecondImage",
      TypeCodeGroup.PASSCODE_BULLET),
  PASSCODE_STYLE_BULLET_SELECTED_THIRD_IMAGE("passcodeStyleBulletSelectedThirdImage",
      TypeCodeGroup.PASSCODE_BULLET),
  PASSCODE_STYLE_BULLET_SELECTED_FOURTH_IMAGE("passcodeStyleBulletSelectedFourthImage",
      TypeCodeGroup.PASSCODE_BULLET),

  // passcode keypad
  PASSCODE_STYLE_KEYPAD_PRESSED_IMAGE("passcodeStyleKeypadPressedImage",
      TypeCodeGroup.PASSCODE_KEYPAD),

  // chat room background
  CHAT_ROOM_BACKGROUND_IMAGE("chatRoomBackgroundImage",
      TypeCodeGroup.CHATROOM_BACKGROUND),

  // chatroom bubble
  MESSAGE_CELL_STYLE_SEND_BACKGROUND_IMAGE("messageCellStyleSendBackgroundImage",
      TypeCodeGroup.CHATROOM_BUBBLE),
  MESSAGE_CELL_STYLE_SEND_GROUP_BACKGROUND_IMAGE("messageCellStyleSendGroupBackgroundImage",
      TypeCodeGroup.CHATROOM_BUBBLE),
  MESSAGE_CELL_STYLE_RECEIVE_BACKGROUND_IMAGE("messageCellStyleReceiveBackgroundImage",
      TypeCodeGroup.CHATROOM_BUBBLE),
  MESSAGE_CELL_STYLE_RECEIVE_GROUP_BACKGROUND_IMAGE("messageCellStyleReceiveGroupBackgroundImage",
      TypeCodeGroup.CHATROOM_BUBBLE),

  // default profile
  DEFAULT_PROFILE_STYLE_PROFILE_IMAGE("defaultProfileStyleProfileImage",
      TypeCodeGroup.DEFAULT_PROFILE),

  // service button
  BUTTON_STYLE_ADD_FRIEND_IMAGE("buttonStyleAddFriendImage",
      TypeCodeGroup.SERVICE_BUTTON),

  // common theme icon
  COMMON_ICO_THEME("commonIcoTheme",
      TypeCodeGroup.COMMON_THEME_ICON);

  private final String typeCode;
  private final TypeCodeGroup typeCodeGroup;

  TypeCode(String typeCode, TypeCodeGroup typeCodeGroup) {
    this.typeCode = typeCode;
    this.typeCodeGroup = typeCodeGroup;
  }

  /**
   * 요청, 응답 모두 typeCode String을 사용한다
   * 사유 : FE, BE가 공유하는 문서의 typeCode key 값이 서버 내 typeCode String이기 때문
   * */
  @JsonValue
  public String getTypeCode() {
    return typeCode;
  }

  /**
   * 화면 영역 전체를 채우는 배경 이미지(메인뷰, 탭바, 잠금화면, 채팅방 배경)인지 확인한다. 배경 이미지는 투명 여백 없이 영역을 채워야 하므로
   * 플랫폼별 리사이즈 시 아이콘과 다른 방식(iOS: 중앙 크롭, Android: 비율 유지 축소)을 사용한다.
   */
  public boolean isBackgroundImage() {
    return switch (typeCodeGroup) {
      case MAINVIEW_BACKGROUND, TABBAR_BACKGROUND, PASSCODE_BACKGROUND, CHATROOM_BACKGROUND -> true;
      default -> false;
    };
  }

  /**
   * 공유 타입 코드 문자열과 일치하는 TypeCode를 반환한다.
   *
   * @throws IllegalArgumentException 일치하는 타입 코드가 없는 경우
   */
  @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
  public static TypeCode from(String typeCodeString) {
    return Arrays.stream(values())
        .filter(typeCode -> typeCode.typeCode.equals(typeCodeString))
        .findFirst()
        .orElseThrow(
            () -> new IllegalArgumentException("Unsupported type code : " + typeCodeString));
  }

  /**
   * 대분류에 속한 타입 코드를 모두 반환한다.
   */
  public static List<TypeCode> ofGroup(TypeCodeGroup typeCodeGroup) {
    return Arrays.stream(values())
        .filter(typeCode -> typeCode.typeCodeGroup == typeCodeGroup)
        .toList();
  }
}
