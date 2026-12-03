package cn.tolim.brainid.communal.protocol.cas.endpoint;

import cn.tolim.brainid.communal.authentication.core.condition.ConditionalOnProtocolEndpoints;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.protocol.cas.ticket.CasConstants;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

@Tag(name = "2-3-CAS API文档模块")
@ConditionalOnProtocolEndpoints
@Controller
public class CasLogoutEndpoint extends CasBaseAuthorizeEndpoint {

    static final Logger _logger = LoggerFactory.getLogger(CasLogoutEndpoint.class);

    @Operation(summary = "CAS注销接口", description = "CAS注销接口", method = "GET")
    @GetMapping(CasConstants.ENDPOINT.ENDPOINT_LOGOUT)
    public ModelAndView logout(HttpServletRequest request, HttpServletResponse response,
                               @RequestParam(value = CasConstants.PARAMETER.SERVICE, required = false) String casService) {
        StringBuffer logoutUrl = new StringBuffer(ApiVersion.PREFIX + "/force/logout");
        if (StringUtils.isNotBlank(casService)) {
            logoutUrl.append("?").append("redirect_uri=").append(casService);
        }
        return WebContext.forward(logoutUrl.toString());
    }
}
