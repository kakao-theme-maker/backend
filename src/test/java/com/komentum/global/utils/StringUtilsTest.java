package com.komentum.global.utils;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class StringUtilsTest {

  @ParameterizedTest
  @ValueSource(strings = {"민수", "  민수  ", "\u3000민수\u3000", "\t민수\n"})
  @DisplayName("검색어의 앞뒤 공백은 전각 공백을 포함해 제거한다")
  void normalizeKeyword_stripsSurroundingWhitespace(String keyword) {
    assertThat(StringUtils.normalizeKeyword(keyword)).isEqualTo("민수");
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"   ", "\u3000"})
  @DisplayName("검색어가 없거나 공백뿐이면 null을 반환한다")
  void normalizeKeyword_blankReturnsNull(String keyword) {
    assertThat(StringUtils.normalizeKeyword(keyword)).isNull();
  }
}
