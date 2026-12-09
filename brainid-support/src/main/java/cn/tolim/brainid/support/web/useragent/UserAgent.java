package cn.tolim.brainid.support.web.useragent;

import cn.tolim.brainid.support.util.JsonUtils;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import java.io.Serializable;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@JsonTypeInfo(use = JsonTypeInfo.Id.CLASS)
public class UserAgent implements Serializable {
  String browser;
  String browserType;
  String browserMajorVersion;
  String deviceType;
  String platform;
  String platformVersion;
  String renderingEngineMaker;

  public UserAgent() {}

  @Override
  public String toString() {
    return JsonUtils.writeValueAsString(this);
  }
}
