package cn.tolim.brainid.portal.endpoint;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class FrontendForwardController {

  @GetMapping(value = "/")
  public String forward() {
    return "forward:index.html";
  }
}
