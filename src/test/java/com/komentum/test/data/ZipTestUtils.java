package com.komentum.test.data;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public final class ZipTestUtils {

  private ZipTestUtils() {
  }

  /**
   * zip 바이트를 읽어 엔트리 경로별 문자열 내용으로 변환한다.
   *
   * @throws UncheckedIOException zip을 읽는 중 오류가 발생한 경우
   */
  public static Map<String, String> readEntries(byte[] zipBytes) {
    Map<String, String> entries = new LinkedHashMap<>();
    try (ZipInputStream zipInputStream = new ZipInputStream(new ByteArrayInputStream(zipBytes))) {
      ZipEntry entry;
      while ((entry = zipInputStream.getNextEntry()) != null) {
        entries.put(entry.getName(),
            new String(zipInputStream.readAllBytes(), StandardCharsets.UTF_8));
      }
    } catch (IOException e) {
      throw new UncheckedIOException("failed to read zip entries", e);
    }
    return entries;
  }
}
