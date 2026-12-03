package cn.tolim.brainid.communal.protocol.cas.endpoint;

import cn.tolim.brainid.communal.authentication.core.condition.ConditionalOnProtocolEndpoints;
import cn.tolim.brainid.communal.authentication.core.session.VisitedDto;
import cn.tolim.brainid.communal.authentication.core.web.AuthorizationUtils;
import cn.tolim.brainid.communal.core.http.HttpUtils;
import cn.tolim.brainid.communal.data.apps.entity.AppsCasDetails;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.protocol.authorize.singlelogout.LogoutType;
import cn.tolim.brainid.communal.protocol.cas.ticket.CasConstants;
import cn.tolim.brainid.communal.protocol.cas.ticket.ServiceTicketImpl;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.lang3.ObjectUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import java.security.Principal;
import java.util.HashMap;
import java.util.Map;

@Tag(name = "2-3-CAS API文档模块")
@ConditionalOnProtocolEndpoints
@Controller
public class CasAuthorizeEndpoint extends CasBaseAuthorizeEndpoint {

    static final Logger _logger = LoggerFactory.getLogger(CasAuthorizeEndpoint.class);

    @Operation(summary = "CAS页面跳转service认证接口", description = "传递参数service", method = "GET")
    @GetMapping(CasConstants.ENDPOINT.ENDPOINT_LOGIN)
    public ModelAndView casLogin(@RequestParam(value = CasConstants.PARAMETER.SERVICE, required = false) String casService,
                                 HttpServletRequest request,
                                 HttpServletResponse response
    ) {
        String queryService = HttpUtils.requestUrl(casService);
        _logger.debug("service {}", queryService);
        AppsCasDetails casDetails = casDetailsService.get(queryService, true);
        return buildCasModelAndView(request, response, casDetails, casService);
    }

    @Operation(summary = "CAS页面跳转应用ID认证接口", description = "传递参数应用ID", method = "GET")
    @GetMapping(CasConstants.ENDPOINT.ENDPOINT_BASE + "/{id}")
    public ModelAndView authorize(@PathVariable String id,
                                  HttpServletRequest request,
                                  HttpServletResponse response
    ) {

        AppsCasDetails casDetails = casDetailsService.get(id, true);

        return buildCasModelAndView(request, response, casDetails, casDetails == null ? id : casDetails.getCallbackUrl());
    }

    private ModelAndView buildCasModelAndView(HttpServletRequest request,
                                              HttpServletResponse response,
                                              AppsCasDetails casDetails,
                                              String casService) {
        if (casDetails == null) {
            _logger.debug("service {} not registered  ", casService);
            ModelAndView modelAndView = new ModelAndView("authorize/cas_sso_submint");
            modelAndView.addObject("errorMessage", casService);
            return modelAndView;
        }

        if (!canAccessApplication(casDetails)) {
            return applicationAccessRefusedView(casDetails);
        }

        _logger.debug("CAS service = {} , Detail {}", casService, casDetails);
        Map<String, String> parameterMap = new HashMap<>();
        Map<String, String> serviceParamMap = HttpUtils.queryStringToMap(casDetails.getCallbackUrl());
        if (ObjectUtils.isNotEmpty(serviceParamMap)) {
            parameterMap.putAll(serviceParamMap);
        }
        _logger.debug("CAS CallbackUrl Parameter : {}", parameterMap);
        Map<String, String> requestParameterMap = WebContext.getRequestParameterMap(request);
        if (ObjectUtils.isNotEmpty(requestParameterMap)) {
            parameterMap.putAll(requestParameterMap);
        }
        parameterMap.put(CasConstants.PARAMETER.SERVICE, casService);
        _logger.debug("CAS service with Parameter : {}", parameterMap);
        WebContext.setAttribute(CasConstants.PARAMETER.PARAMETER_MAP, parameterMap);
        WebContext.setAttribute(CasConstants.PARAMETER.ENDPOINT_CAS_DETAILS, casDetails);
        WebContext.setAttribute(WebConstants.SINGLE_SIGN_ON_APP_ID, casDetails.getId());
        WebContext.setAttribute(WebConstants.AUTHORIZE_SIGN_ON_APP, casDetails);
        return WebContext.redirect(CasConstants.ENDPOINT.ENDPOINT_SERVICE_TICKET_GRANTING);

    }

    @GetMapping(CasConstants.ENDPOINT.ENDPOINT_SERVICE_TICKET_GRANTING)
    public ModelAndView grantingTicket(Principal principal,
                                       HttpServletRequest request,
                                       HttpServletResponse response) {
        ModelAndView modelAndView = new ModelAndView("authorize/cas_sso_submint");
        AppsCasDetails casDetails = (AppsCasDetails) WebContext.getAttribute(CasConstants.PARAMETER.ENDPOINT_CAS_DETAILS);
        if (!canAccessApplication(casDetails)) {
            return applicationAccessRefusedView(casDetails);
        }
        ServiceTicketImpl serviceTicket = new ServiceTicketImpl(AuthorizationUtils.getAuthentication(), casDetails);
        @SuppressWarnings("unchecked")
        Map<String, String> parameterMap = (Map<String, String>) WebContext.getAttribute(CasConstants.PARAMETER.PARAMETER_MAP);
        if (parameterMap == null) {
            parameterMap = new HashMap<>();
        }

        String ticket = ticketServices.createTicket(serviceTicket, casDetails.getExpires());
        _logger.trace("CAS ticket {} created for App {}  Name {} ", ticket, casDetails.getId(), casDetails.getAppName());

        if (casDetails.getLogoutType() == LogoutType.BACK_CHANNEL) {
            String sessionId = AuthorizationUtils.getPrincipal().getSessionId();
            VisitedDto visited = new VisitedDto(casDetails, ticket);
            sessionManager.visited(sessionId, visited);
            _logger.debug("App CAS LogoutType BACK_CHANNEL ... ");
        }

        String callbackUri = HttpUtils.requestUrl(casDetails.getCallbackUrl());
        parameterMap.put(CasConstants.PARAMETER.TICKET, ticket);
        if (!parameterMap.containsKey(CasConstants.PARAMETER.SERVICE)) {
            parameterMap.put(CasConstants.PARAMETER.SERVICE, casDetails.getService());
        }
        String callbackUrl = HttpUtils.appendToUrl(callbackUri, parameterMap);

        _logger.debug("redirect to CAS URL {}", callbackUrl);
        modelAndView.addObject("callbackUrl", callbackUrl.toString());
        return modelAndView;
    }

}
