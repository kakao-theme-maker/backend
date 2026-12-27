package com.komentum.config;

import com.komentum.designcomponent.enums.TypeCode;
import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.format.FormatterRegistry;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.servlet.config.annotation.AsyncSupportConfigurer;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

  // 정적 파일이 저장되는 디렉토리
  public static final String UPLOAD_DIR = "/data/uploads";

  // 이미지 접근 시 사용하는 경로의 접두사
  public static final String UPLOAD_URL_PREFIX = "/data/uploads";

  // StreamingResponseBody(zip 다운로드) 전용 스레드 풀 설정 (파일 저장소: LocalFileManager / OCI Object Storage)
  // - 스레드 8개: 이 작업은 저장소 읽기와 클라이언트 전송을 기다리는 I/O 작업이다.
  //   OCI 클라이언트는 별도 커넥션 풀 상한을 두지 않으므로(기본 설정), 이 풀이 다운로드가
  //   OCI에 동시에 여는 연결 수의 유일한 상한이 된다. 스트림 하나가 연결 하나를 닫을 때까지 점유한다.
  // - 대기 큐 16개: 스레드가 모두 사용 중일 때 스레드 수의 2배만 대기시키고, 초과하면 요청을 거절한다.
  private static final int DOWNLOAD_POOL_SIZE = 8;
  private static final int DOWNLOAD_QUEUE_CAPACITY = 16;
  // 이미지 28종 × 5MB = 약 140MB를 3.7Mbps 이상의 연결로 받을 수 있는 시간.
  // 큐 대기 시간도 포함되며, 느린 클라이언트가 스레드와 OCI 연결을 점유하는 시간의 상한이 된다.
  public static final long ASYNC_REQUEST_TIMEOUT_MILLIS = Duration.ofMinutes(5).toMillis();

  /**
   * zip 다운로드 스트리밍 전용 스레드 풀을 생성한다.
   * 별도 풀이 없으면 요청마다 새 스레드가 생성되어 동시 요청 수만큼 스레드가 늘어난다.
   */
  @Bean
  public ThreadPoolTaskExecutor designDownloadExecutor() {
    ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
    executor.setCorePoolSize(DOWNLOAD_POOL_SIZE);
    executor.setMaxPoolSize(DOWNLOAD_POOL_SIZE);
    executor.setQueueCapacity(DOWNLOAD_QUEUE_CAPACITY);
    executor.setThreadNamePrefix("design-download-");
    return executor;
  }

  /**
   * MVC 비동기 요청(StreamingResponseBody)이 전용 스레드 풀과 명시한 타임아웃을 사용하도록 설정한다.
   */
  @Override
  public void configureAsyncSupport(AsyncSupportConfigurer configurer) {
    configurer.setTaskExecutor(designDownloadExecutor());
    configurer.setDefaultTimeout(ASYNC_REQUEST_TIMEOUT_MILLIS);
  }

  @Override
  public void addFormatters(FormatterRegistry registry) {
    registry.addConverter(String.class, TypeCode.class,
        source -> source == null || source.isBlank() ? null : TypeCode.from(source));
  }

  @Override
  public void addResourceHandlers(ResourceHandlerRegistry registry) {
    registry
        .addResourceHandler(UPLOAD_URL_PREFIX + "/**")
        .addResourceLocations("file:" + UPLOAD_DIR + "/");
  }
}
