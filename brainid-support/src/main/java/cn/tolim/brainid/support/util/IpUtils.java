package cn.tolim.brainid.support.util;

import com.google.common.net.InetAddresses;
import java.net.InetAddress;
import java.net.UnknownHostException;

public class IpUtils {

  private static final String UNKNOWN = "Unknown";

  public static boolean isInternalIp(String ip) {
    if (!InetAddresses.isInetAddress(ip)) {
      return false;
    }
    InetAddress address = InetAddresses.forString(ip);
    return isInternalIp(address.getAddress()) || ip.startsWith("127");
  }

  private static boolean isInternalIp(byte[] addr) {
    final byte b0 = addr[0];
    final byte b1 = addr[1];

    final byte section1 = 0x0A;

    final byte section2 = (byte) 0xAC;
    final byte section3 = (byte) 0x10;
    final byte section4 = (byte) 0x1F;

    final byte section5 = (byte) 0xC0;
    final byte section6 = (byte) 0xA8;
    switch (b0) {
      case section1:
        return true;
      case section2:
        if (b1 >= section3 && b1 <= section4) {
          return true;
        }
      case section5:
        return b1 == section6;
      default:
        return false;
    }
  }

  public static String getHostName() {
    try {
      return InetAddress.getLocalHost().getHostName();
    } catch (UnknownHostException ignored) {
    }
    return UNKNOWN;
  }

  public static String getHostIp() {
    try {
      return InetAddress.getLocalHost().getHostAddress();
    } catch (UnknownHostException ignored) {
    }
    return "127.0.0.1";
  }
}
