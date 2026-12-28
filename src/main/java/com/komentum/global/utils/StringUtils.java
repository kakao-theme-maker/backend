package com.komentum.global.utils;

public class StringUtils {

  /**
   * 검색어의 앞뒤 공백(전각 공백 포함)을 제거한다.
   *
   * @return 정리한 검색어, 검색어가 null이거나 남는 문자가 없으면 null
   */
  public static String normalizeKeyword(String keyword) {
    if (keyword == null) {
      return null;
    }
    String strippedKeyword = keyword.strip();
    return strippedKeyword.isEmpty() ? null : strippedKeyword;
  }

  public static String removeTrailingSlash(String target) {
    if (target == null || target.isEmpty()) {
      return target;
    }
    return target.endsWith("/") ? target.substring(0, target.length() - 1) : target;
  }

  public static String trimSlash(String target) {
    if (target == null || target.isEmpty()) {
      return target;
    }
    return target.replaceAll("^/+|/$+", "");
  }
}
