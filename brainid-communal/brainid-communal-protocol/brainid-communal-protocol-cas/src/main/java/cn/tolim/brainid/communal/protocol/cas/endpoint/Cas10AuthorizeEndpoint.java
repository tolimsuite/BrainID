package cn.tolim.brainid.communal.protocol.cas.endpoint;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.condition.ConditionalOnProtocolEndpoints;
import cn.tolim.brainid.communal.core.http.HttpUtils;
import cn.tolim.brainid.communal.data.apps.entity.AppsCasDetails;
import cn.tolim.brainid.communal.protocol.cas.response.Service10ResponseBuilder;
import cn.tolim.brainid.communal.protocol.cas.ticket.CasConstants;
import cn.tolim.brainid.communal.protocol.cas.ticket.Ticket;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.lang3.Strings;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

@Tag(name = "2-3-CAS API文档模块")
@ConditionalOnProtocolEndpoints
@Controller
@ResponseBody
public class Cas10AuthorizeEndpoint extends CasBaseAuthorizeEndpoint {

    static final Logger _logger = LoggerFactory.getLogger(Cas10AuthorizeEndpoint.class);

    @Operation(summary = "CAS 1.0 ticket验证接口", description = "通过ticket获取当前登录用户信息", method = "POST")
    @RequestMapping(value = CasConstants.ENDPOINT.ENDPOINT_VALIDATE, method = {RequestMethod.GET, RequestMethod.POST})
    public String validate(
            HttpServletRequest request,
            HttpServletResponse response,
            @RequestParam(value = CasConstants.PARAMETER.TICKET) String ticket,
            @RequestParam(value = CasConstants.PARAMETER.SERVICE) String service,
            @RequestParam(value = CasConstants.PARAMETER.RENEW, required = false) String renew) {
        _logger.debug("serviceValidate ticket {} , service {} , renew {}", ticket, service, renew);

        Ticket storedTicket = null;
        try {
            storedTicket = ticketServices.consumeTicket(ticket);
        } catch (Exception e) {
            _logger.error("consume Ticket error ", e);
        }

        if (storedTicket != null) {
            AppsCasDetails casDetail = storedTicket.getCasDetails();
            // The serviceValidate service parameter must match the service stored in the ticket.
            String requestCasService = HttpUtils.requestUrl(service);
            if (!Strings.CS.equals(requestCasService, casDetail.getService())) {
                _logger.debug("Ticket {} not valid for register‌ service {} , the request service {}", ticket, casDetail.getService(), requestCasService);
                return new Service10ResponseBuilder().failure().serviceResponseBuilder();
            }
            String principal = ((SignPrincipal) storedTicket.getAuthentication().getPrincipal()).getUsername();
            _logger.debug("principal {}", principal);
            return new Service10ResponseBuilder().success()
                    .setUser(principal)
                    .serviceResponseBuilder();
        } else {
            _logger.debug("Ticket not found .");
            return new Service10ResponseBuilder().failure().serviceResponseBuilder();
        }
    }
}
