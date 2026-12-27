package com.komentum.post.dto;

import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

public class DesignBoardDownloadDto {

  private DesignBoardDownloadDto() {
  }

  /**
   * zip에 담을 이미지 한 건의 저장소 파일명과 zip 내부 경로.
   * 스트리밍 단계에서 지연 로딩 엔티티를 사용하지 않도록 필요한 값만 담는다.
   */
  public record Entry(Integer designComponentId, String fileName, String entryPath) {

  }

  /**
   * 다운로드 응답에 필요한 zip 파일명과 zip을 기록하는 본문.
   * @param zipFileName 응답으로 반환할 ZIP 파일명
   * @param body ZIP 파일을 응답 스트림에 기록하는 StreamingResponseBody
   */
  public record Result(String zipFileName, StreamingResponseBody body) {

  }
}
