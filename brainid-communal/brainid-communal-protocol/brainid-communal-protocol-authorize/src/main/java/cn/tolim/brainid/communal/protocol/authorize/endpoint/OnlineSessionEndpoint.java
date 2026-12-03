package cn.tolim.brainid.communal.protocol.authorize.endpoint;

import cn.tolim.brainid.communal.authentication.core.condition.ConditionalOnProtocolEndpoints;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.authentication.core.session.Session;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "3-1-在线ticket文档模块")
@ConditionalOnProtocolEndpoints
@RestController
@RequestMapping(value = {ApiVersion.PREFIX + "/onlineticket"})
public class OnlineSessionEndpoint {

    @Autowired
    protected SessionManager sessionManager;

    @Operation(summary = "在线ticket验证接口", description = "")
    @GetMapping(value = "/validate")
    public String ticketValidate(@RequestParam(required = true) String ticket) {
        Session session = sessionManager.get(ticket);
        return session == null ? "" : session.getId();
    }
}
