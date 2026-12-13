package cn.tolim.brainid.communal.storage.controller;

import static cn.tolim.brainid.communal.enums.ViewContentType.SVG;

import cn.tolim.brainid.communal.storage.Storage;
import cn.tolim.brainid.communal.storage.StorageProviderException;
import cn.tolim.brainid.support.constant.BrainIdConstants;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.result.ApiRestResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.MultipartConfigElement;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.MimeTypeUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;

@Validated
@Tag(name = "Storage files")
@RestController
@RequestMapping(
    value = StorageFileEndpoint.STORAGE_PATH,
    produces = MediaType.APPLICATION_JSON_VALUE)
@AllArgsConstructor
public class StorageFileEndpoint {

  public static final String STORAGE_PATH = BrainIdConstants.API_PATH + "/storage";

  @Operation(summary = "Upload file")
  @PostMapping(value = "/upload")
  @PreAuthorize(value = "authenticated")
  public ApiRestResult<Object> uploadFile(@Schema(description = "File") MultipartFile file)
      throws IOException {
    String fileName =
        new String(
            Objects.requireNonNull(file.getOriginalFilename())
                .getBytes(StandardCharsets.ISO_8859_1),
            StandardCharsets.UTF_8);
    String fileType = file.getContentType();
    List<String> allowedTypes =
        Arrays.asList(
            MimeTypeUtils.IMAGE_JPEG_VALUE,
            MimeTypeUtils.IMAGE_PNG_VALUE,
            SVG.getType(),
            "image/vnd.microsoft.icon");
    if (Objects.isNull(fileType) || !allowedTypes.contains(fileType)) {
      throw new StorageProviderException(
          Messages.get("error.communal.storage.file.unsupported_type"), HttpStatus.BAD_REQUEST);
    }
    return ApiRestResult.ok(storage.upload(fileName, file.getInputStream()));
  }

  @Operation(summary = "Get storage file URL")
  @GetMapping(value = "/get")
  @PreAuthorize(value = "authenticated")
  public ApiRestResult<Object> getUrl(
      @Schema(description = "File path") @RequestParam String path) {
    return ApiRestResult.ok(storage.download(path));
  }

  @ExceptionHandler(value = {MaxUploadSizeExceededException.class})
  public ApiRestResult<Object> maxUploadSizeExceededException() {
    return ApiRestResult.err()
        .message(
            Messages.get(
                "error.communal.storage.file.size_exceeded",
                multipartConfigElement.getMaxFileSize() / 1024 / 1024));
  }

  private final Storage storage;

  private final MultipartConfigElement multipartConfigElement;
}
