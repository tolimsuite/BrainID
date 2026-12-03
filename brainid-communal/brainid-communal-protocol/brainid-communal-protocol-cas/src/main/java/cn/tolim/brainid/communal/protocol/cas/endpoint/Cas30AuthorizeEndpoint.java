package cn.tolim.brainid.communal.protocol.cas.endpoint;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.condition.ConditionalOnProtocolEndpoints;
import cn.tolim.brainid.communal.core.constant.web.ConstsBoolean;
import cn.tolim.brainid.communal.core.http.HttpResponseConstants;
import cn.tolim.brainid.communal.core.http.HttpUtils;
import cn.tolim.brainid.communal.core.util.reflect.Instance;
import cn.tolim.brainid.communal.data.apps.entity.AppsCasDetails;
import cn.tolim.brainid.communal.protocol.authorize.endpoint.AbstractAuthorizeAdapter;
import cn.tolim.brainid.communal.protocol.cas.response.ServiceResponseBuilder;
import cn.tolim.brainid.communal.protocol.cas.ticket.CasConstants;
import cn.tolim.brainid.communal.protocol.cas.ticket.ProxyGrantingTicketIOUImpl;
import cn.tolim.brainid.communal.protocol.cas.ticket.ProxyGrantingTicketImpl;
import cn.tolim.brainid.communal.protocol.cas.ticket.Ticket;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.beanutils.BeanUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;

import java.lang.reflect.InvocationTargetException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Tag(name = "2-3-CAS API文档模块")
@ConditionalOnProtocolEndpoints
@Controller
public class Cas30AuthorizeEndpoint extends CasBaseAuthorizeEndpoint {
    static final Logger _logger = LoggerFactory.getLogger(Cas30AuthorizeEndpoint.class);

    @Operation(summary = "CAS 3.0 ticket验证接口", description = "通过ticket获取当前登录用户信息")
    @RequestMapping(value = CasConstants.ENDPOINT.ENDPOINT_SERVICE_VALIDATE_V3, method = {RequestMethod.GET, RequestMethod.POST})
    public void serviceValidate(
            HttpServletRequest request,
            HttpServletResponse response,
            @RequestParam(value = CasConstants.PARAMETER.TICKET) String ticket,
            @RequestParam(value = CasConstants.PARAMETER.SERVICE) String service,
            @RequestParam(value = CasConstants.PARAMETER.PROXY_CALLBACK_URL, required = false) String pgtUrl,
            @RequestParam(value = CasConstants.PARAMETER.RENEW, required = false) String renew,
            @RequestParam(value = CasConstants.PARAMETER.FORMAT, required = false, defaultValue = HttpResponseConstants.FORMAT_TYPE.XML) String format) {
        _logger.debug("serviceValidate  ticket {} , service {} , pgtUrl {} , renew {} , format {}", ticket, service, pgtUrl, renew, format);

        ServiceResponseBuilder serviceResponseBuilder = new ServiceResponseBuilder(format);
        Ticket storedTicket;
        if (ticket.startsWith(CasConstants.PREFIX.SERVICE_TICKET_PREFIX)) {
            try {
                storedTicket = ticketServices.consumeTicket(ticket);
            } catch (Exception e) {
                _logger.debug("CAS service ticket could not be consumed", e);
                serviceResponseBuilder.failure()
                        .setCode(CasConstants.ERROR_CODE.INVALID_TICKET)
                        .setDescription("Ticket " + ticket + " not recognized");
                httpResponseAdapter.write(response, serviceResponseBuilder.serviceResponseBuilder(), format);
                return;
            }
        } else {
            storedTicket = null;
        }

        if (storedTicket != null) {
            AppsCasDetails casDetail = storedTicket.getCasDetails();
            // The serviceValidate service parameter must match the service stored in the ticket.
            String requestCasService = HttpUtils.requestUrl(service);
            if (!Strings.CS.equals(requestCasService, casDetail.getService())) {
                _logger.debug("Ticket {} not valid for register‌ service {} , the request service {}", ticket, casDetail.getService(), requestCasService);
                serviceResponseBuilder.failure()
                        .setCode(CasConstants.ERROR_CODE.INVALID_SERVICE)
                        .setDescription("Ticket " + ticket + " not valid for this service " + requestCasService);
                httpResponseAdapter.write(response, serviceResponseBuilder.serviceResponseBuilder(), format);
                return;
            }

            SignPrincipal authentication = ((SignPrincipal) storedTicket.getAuthentication().getPrincipal());
            if (StringUtils.isNotBlank(pgtUrl)) {
                URI proxyCallback;
                try {
                    proxyCallback = CasProxyCallbackValidator.validate(pgtUrl, casDetail);
                } catch (SecurityException e) {
                    _logger.debug("CAS proxy callback rejected", e);
                    serviceResponseBuilder.failure()
                            .setCode(CasConstants.ERROR_CODE.INVALID_PROXY_CALLBACK)
                            .setDescription("Proxy callback is not registered for this service");
                    httpResponseAdapter.write(response, serviceResponseBuilder.serviceResponseBuilder(), format);
                    return;
                }
                ProxyGrantingTicketIOUImpl proxyGrantingTicketIOUImpl = new ProxyGrantingTicketIOUImpl();
                String proxyGrantingTicketIOU = casProxyGrantingTicketServices.createTicket(proxyGrantingTicketIOUImpl);

                ProxyGrantingTicketImpl proxyGrantingTicketImpl = new ProxyGrantingTicketImpl(storedTicket.getAuthentication(), storedTicket.getCasDetails());
                String proxyGrantingTicket = casProxyGrantingTicketServices.createTicket(proxyGrantingTicketImpl);

                serviceResponseBuilder.success().setTicket(proxyGrantingTicketIOU);
                serviceResponseBuilder.success().setProxy(proxyCallback.toString());

                String callbackUrl = proxyCallback + "?pgtId="
                        + URLEncoder.encode(proxyGrantingTicket, StandardCharsets.UTF_8)
                        + "&pgtIou="
                        + URLEncoder.encode(proxyGrantingTicketIOU, StandardCharsets.UTF_8);
                httpRequestAdapter.post(callbackUrl, null);
            }

            if (ConstsBoolean.isTrue(storedTicket.getCasDetails().getIsAdapter())) {
                Object casAdapter = Instance.newInstance(storedTicket.getCasDetails().getAdapter());
                try {
                    BeanUtils.setProperty(casAdapter, "serviceResponseBuilder", serviceResponseBuilder);
                } catch (IllegalAccessException | InvocationTargetException e) {
                    _logger.error("setProperty error . ", e);
                }

                AbstractAuthorizeAdapter adapter = (AbstractAuthorizeAdapter) casAdapter;
                adapter.setPrincipal(authentication);
                adapter.setApp(storedTicket.getCasDetails());
                adapter.generateInfo();
            } else {
                _logger.error("Cas Adapter is not Set . ");
            }
        } else {
            serviceResponseBuilder.failure()
                    .setCode(CasConstants.ERROR_CODE.INVALID_TICKET)
                    .setDescription("Ticket " + ticket + " not recognized");
        }

        httpResponseAdapter.write(response, serviceResponseBuilder.serviceResponseBuilder(), format);
    }

}
