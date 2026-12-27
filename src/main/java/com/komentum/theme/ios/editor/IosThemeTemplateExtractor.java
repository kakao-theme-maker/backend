package com.komentum.theme.ios.editor;

import com.komentum.theme.ios.utils.IosThemePathManager;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

@Component
public class IosThemeTemplateExtractor {

  private static final String TEMPLATE_PATH = "theme/ios/templates/kakao-ios-sample.ktheme";
  // CSS에서 따옴표로 감싼 PNG 참조를 추출해 패키징 전에 대응 이미지가
  // 모두 존재하는지 검증한다.
  private static final Pattern IMAGE_REFERENCE_PATTERN =
      Pattern.compile("['\"]([^'\"]+\\.png)['\"]");

  private final Resource templateResource;

  public IosThemeTemplateExtractor() {
    this(new ClassPathResource(TEMPLATE_PATH));
  }

  IosThemeTemplateExtractor(Resource templateResource) {
    this.templateResource = templateResource;
  }

  /**
   * 기본 테마에 등록할 이미지 한 개를 iOS 템플릿의 Images 디렉터리에서 읽는다.
   *
   * @param imagePath iOS 이미지 매핑에 지정된 상대 경로
   * @throws IOException 템플릿을 읽을 수 없거나 지정한 이미지가 없거나 비어 있는 경우
   */
  public byte[] readTemplateImage(String imagePath) throws IOException {
    if (imagePath == null || imagePath.isBlank()) {
      throw new IOException("iOS template image path is required");
    }
    String entryName = "Images/" + imagePath;
    try (ZipInputStream zip = new ZipInputStream(templateResource.getInputStream())) {
      ZipEntry entry;
      while ((entry = zip.getNextEntry()) != null) {
        if (entryName.equals(entry.getName()) && !entry.isDirectory()) {
          byte[] bytes = zip.readAllBytes();
          if (bytes.length == 0) {
            throw new IOException("empty iOS template image: " + entryName);
          }
          return bytes;
        }
      }
    }
    throw new IOException("missing iOS template image: " + entryName);
  }

  public void extractTemplate(Path workDir) throws IOException {
    Files.createDirectories(workDir);
    try (InputStream inputStream = templateResource.getInputStream();
        ZipInputStream zipInputStream = new ZipInputStream(inputStream)) {
      ZipEntry entry = zipInputStream.getNextEntry();
      while (entry != null) {
        extractEntry(workDir, entry, zipInputStream);
        zipInputStream.closeEntry();
        entry = zipInputStream.getNextEntry();
      }
    }
    validateTemplate(workDir);
  }

  private void extractEntry(Path workDir, ZipEntry entry, ZipInputStream zipInputStream)
      throws IOException {
    String entryName = entry.getName();
    if (isIgnoredEntry(entryName)) {
      return;
    }
    Path normalizedWorkDir = workDir.toAbsolutePath().normalize();
    Path outputPath = normalizedWorkDir.resolve(entryName).normalize();
    // ZIP 엔트리 경로를 정규화한 뒤 작업 디렉터리 내부인지 확인해,
    // ../ 등으로 압축 해제 위치를 벗어나는 Zip Slip 공격을 차단한다.
    if (!outputPath.startsWith(normalizedWorkDir)) {
      throw new IOException("invalid iOS theme template entry: " + entryName);
    }
    if (entry.isDirectory()) {
      Files.createDirectories(outputPath);
      return;
    }
    Files.createDirectories(outputPath.getParent());
    Files.copy(zipInputStream, outputPath, StandardCopyOption.REPLACE_EXISTING);
  }

  private boolean isIgnoredEntry(String entryName) {
    return entryName.equals(".DS_Store")
        || entryName.endsWith("/.DS_Store")
        || entryName.equals("__MACOSX")
        || entryName.startsWith("__MACOSX/")
        || entryName.contains("/__MACOSX/");
  }

  private void validateTemplate(Path workDir) throws IOException {
    Path cssPath = IosThemePathManager.getCssPath(workDir);
    if (!Files.isRegularFile(cssPath)) {
      throw new IOException("iOS theme template must contain KakaoTalkTheme.css");
    }
    Path imagesDir = IosThemePathManager.getImagesDir(workDir);
    if (!Files.isDirectory(imagesDir)) {
      throw new IOException("iOS theme template must contain Images directory");
    }
    try (var imagePaths = Files.list(imagesDir)) {
      boolean hasPng = imagePaths
          .anyMatch(path -> Files.isRegularFile(path)
              && path.getFileName().toString().endsWith(".png"));
      if (!hasPng) {
        throw new IOException("iOS theme template must contain at least one image");
      }
    }
    validateReferencedImages(cssPath, imagesDir);
  }

  private void validateReferencedImages(Path cssPath, Path imagesDir) throws IOException {
    String css = Files.readString(cssPath, StandardCharsets.UTF_8);
    Set<String> imageNames = extractImageNames(css);
    for (String imageName : imageNames) {
      if (!existsImage(imagesDir, imageName)) {
        throw new IOException("iOS theme template image is missing: " + imageName);
      }
    }
  }

  private Set<String> extractImageNames(String css) {
    Matcher matcher = IMAGE_REFERENCE_PATTERN.matcher(css);
    Set<String> imageNames = new LinkedHashSet<>();
    while (matcher.find()) {
      imageNames.add(matcher.group(1));
    }
    return imageNames;
  }

  private boolean existsImage(Path imagesDir, String imageName) {
    if (imageName.contains("/") || imageName.contains("\\")) {
      return false;
    }
    if (Files.isRegularFile(imagesDir.resolve(imageName))) {
      return true;
    }
    // CSS가 기본 파일명을 참조해도 실제 패키지에는 @2x/@3x 파일만 존재할 수 있다.
    // iOS가 해상도별 배율 파일을 선택하므로 배율 이미지만 있어도 유효한 참조로 본다.
    String imageBaseName = imageName.substring(0, imageName.length() - ".png".length());
    return Files.isRegularFile(imagesDir.resolve(imageBaseName + "@2x.png"))
        || Files.isRegularFile(imagesDir.resolve(imageBaseName + "@3x.png"));
  }
}
