package cn.tolim.brainid.support.web.useragent;

import com.blueconic.browscap.*;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.scheduling.concurrent.CustomizableThreadFactory;
import org.springframework.stereotype.Component;

public class UserAgentUtils {
  private static volatile com.blueconic.browscap.UserAgentParser userAgentParser;

  private UserAgentUtils() {}

  public static com.blueconic.browscap.UserAgentParser getUserAgentParser() {
    try {
      if (userAgentParser == null) {
        synchronized (UserAgentService.class) {
          if (userAgentParser == null) {
            userAgentParser = new UserAgentService().loadParser();
          }
        }
      }
      return userAgentParser;
    } catch (IOException | ParseException e) {
      throw new RuntimeException(e);
    }
  }

  public static UserAgent getUserAgent(HttpServletRequest request) {
    Capabilities parse = getUserAgentParser().parse(request.getHeader("User-Agent"));
    final String browser = parse.getBrowser();
    final String browserType = parse.getBrowserType();
    final String browserMajorVersion = parse.getBrowserMajorVersion();
    final String deviceType = parse.getDeviceType();
    final String platform = parse.getPlatform();
    final String platformVersion = parse.getPlatformVersion();

    final String renderingEngineMaker = parse.getValue(BrowsCapField.RENDERING_ENGINE_MAKER);
    return new UserAgent()
        .setBrowser(browser)
        .setBrowserType(browserType)
        .setBrowserMajorVersion(browserMajorVersion)
        .setDeviceType(deviceType)
        .setPlatform(platform)
        .setPlatformVersion(platformVersion)
        .setRenderingEngineMaker(renderingEngineMaker);
  }
}

@Component
class LoadUserAgentParser implements ApplicationRunner, Ordered {

  ThreadPoolExecutor executor =
      new ThreadPoolExecutor(
          1,
          1,
          0L,
          TimeUnit.MILLISECONDS,
          new LinkedBlockingQueue<>(),
          new CustomizableThreadFactory("load-user-agent-parser"));

  @Override
  public void run(ApplicationArguments args) throws Exception {
    executor.execute(UserAgentUtils::getUserAgentParser);
  }

  @Override
  public int getOrder() {
    return HIGHEST_PRECEDENCE;
  }
}
