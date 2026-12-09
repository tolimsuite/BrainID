package cn.tolim.brainid.support;

public final class Version {

  private static final int MAJOR = 0;

  private static final int MINOR = 1;

  private static final int PATCH = 0;

  private static final String EDITION = "alpha.1";

  public static final String VERSION = MAJOR + "." + MINOR + "." + PATCH + "-" + EDITION;

  public static final long SERIAL_VERSION_UID = getVersion().hashCode();

  public static String getVersion() {
    return VERSION;
  }
}
