package cn.tolim.brainid.support.util;

import cn.tolim.brainid.support.Version;
import java.util.Objects;
import org.apache.commons.lang3.StringUtils;

public final class AppVersionUtils {
  private AppVersionUtils() {}

  public static String getVersion(Class<?> aClass) {
    Package pkg = aClass.getPackage();
    if (!Objects.isNull(pkg)) {
      return StringUtils.defaultString(pkg.getImplementationVersion(), Version.getVersion());
    }
    return Version.getVersion();
  }
}
