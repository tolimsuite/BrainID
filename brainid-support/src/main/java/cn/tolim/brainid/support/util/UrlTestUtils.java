package cn.tolim.brainid.support.util;

import cn.tolim.brainid.support.i18n.Messages;
import java.net.URL;
import java.net.URLConnection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class UrlTestUtils {

  private static final Logger logger = LoggerFactory.getLogger(UrlTestUtils.class);

  public static boolean testUrlWithTimeOut(String urlString, int timeOutMillSeconds) {
    try {
      URL url = new URL(urlString);
      URLConnection co = url.openConnection();
      co.setConnectTimeout(timeOutMillSeconds);
      co.connect();
      return true;
    } catch (Exception e) {
      logger.error(Messages.get("log.support.http.url_timeout"), e);
      return false;
    }
  }
}
