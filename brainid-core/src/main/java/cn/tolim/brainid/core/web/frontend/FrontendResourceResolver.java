package cn.tolim.brainid.core.web.frontend;

import java.io.IOException;
import org.jspecify.annotations.NonNull;
import org.springframework.core.io.Resource;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.resource.PathResourceResolver;

public class FrontendResourceResolver extends PathResourceResolver {

  @Override
  protected Resource getResource(@NonNull String resourcePath, @NonNull Resource location)
      throws IOException {
    Resource resource = super.getResource(resourcePath, location);
    if (resource != null) {
      return resource;
    }
    if (StringUtils.hasText(StringUtils.getFilenameExtension(resourcePath))) {
      return null;
    }
    return super.getResource("index.html", location);
  }
}
