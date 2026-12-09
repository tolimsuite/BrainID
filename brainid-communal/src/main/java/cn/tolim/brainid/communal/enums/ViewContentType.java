package cn.tolim.brainid.communal.enums;

import static org.springframework.http.MediaType.*;

import org.apache.commons.io.FilenameUtils;
import org.apache.commons.lang3.StringUtils;

public enum ViewContentType {
  DEFAULT("default", APPLICATION_OCTET_STREAM_VALUE),

  JPG("jpg", IMAGE_JPEG_VALUE),

  GIF("gif", IMAGE_GIF_VALUE),

  JFIF("jfif", IMAGE_JPEG_VALUE),

  PNG("png", IMAGE_PNG_VALUE),

  ICO("ico", "image/vnd.microsoft.icon"),

  JPEG("jpeg", IMAGE_JPEG_VALUE),

  SVG("svg", "image/svg+xml"),

  JPE("jpe", IMAGE_JPEG_VALUE);

  private String suffix;
  private String type;

  public static String getContentType(String fileName) {
    if (StringUtils.isEmpty(fileName)) {
      return DEFAULT.getType();
    }
    String suffix = FilenameUtils.getExtension(fileName);
    for (ViewContentType value : ViewContentType.values()) {
      if (suffix.equalsIgnoreCase(value.getSuffix())) {
        return value.getType();
      }
    }
    return DEFAULT.getType();
  }

  public static String getSuffix(String type) {
    for (ViewContentType value : ViewContentType.values()) {
      if (type.equalsIgnoreCase(value.getType())) {
        return value.getSuffix();
      }
    }
    return DEFAULT.getSuffix();
  }

  ViewContentType(String prefix, String type) {
    this.suffix = prefix;
    this.type = type;
  }

  public String getSuffix() {
    return suffix;
  }

  public String getType() {
    return type;
  }
}
