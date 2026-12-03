package cn.tolim.brainid.communal.web.endpoint;

import cn.tolim.brainid.communal.core.constant.web.ContentType;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

@Controller
public class MetadataEndpoint {

    @GetMapping(value = "/metadata/version", produces = ContentType.TEXT_PLAIN_UTF8)
    @ResponseBody
    public String metadata(HttpServletRequest request, HttpServletResponse response) {
        return WebContext.version();
    }
}
