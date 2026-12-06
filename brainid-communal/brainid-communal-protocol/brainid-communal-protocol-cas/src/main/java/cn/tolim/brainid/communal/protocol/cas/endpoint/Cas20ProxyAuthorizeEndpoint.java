package cn.tolim.brainid.communal.protocol.cas.endpoint;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.condition.ConditionalOnProtocolEndpoints;
import cn.tolim.brainid.communal.core.constant.web.ConstsBoolean;
import cn.tolim.brainid.communal.core.http.HttpResponseConstants;
import cn.tolim.brainid.communal.core.http.HttpUtils;
import cn.tolim.brainid.communal.core.util.reflect.Instance;
import cn.tolim.brainid.communal.protocol.authorize.endpoint.AbstractAuthorizeAdapter;
import cn.tolim.brainid.communal.protocol.cas.response.ProxyServiceResponseBuilder;
import cn.tolim.brainid.communal.protocol.cas.response.ServiceResponseBuilder;
import cn.tolim.brainid.communal.protocol.cas.ticket.CasConstants;
import cn.tolim.brainid.communal.protocol.cas.ticket.ProxyGrantingTicketImpl;
import cn.tolim.brainid.communal.protocol.cas.ticket.ProxyTicketImpl;
import cn.tolim.brainid.communal.protocol.cas.ticket.SimpleWebApplicationServiceImpl;
import cn.tolim.brainid.communal.protocol.cas.ticket.Ticket;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.beanutils.BeanUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.lang.reflect.InvocationTargetException;

@Tag(name = "CAS 认证")
@ConditionalOnProtocolEndpoints
@Controller
@ResponseBody
public class Cas20ProxyAuthorizeEndpoint extends CasBaseAuthorizeEndpoint {
    static final Logger _logger = LoggerFactory.getLogger(Cas20ProxyAuthorizeEndpoint.class);

    @Operation(summary = "CAS 2.0 代理票据签发接口", description = "通过代理授权票据获取代理票据", method = "POST")
    @RequestMapping(value = CasConstants.ENDPOINT.ENDPOINT_PROXY, produces = MediaType.APPLICATION_XML_VALUE, method = {RequestMethod.GET, RequestMethod.POST})

    public String proxy(
            HttpServletRequest request,
            HttpServletResponse response,
            @RequestParam(value = CasConstants.PARAMETER.PROXY_GRANTING_TICKET) String pgt,
            @RequestParam(value = CasConstants.PARAMETER.TARGET_SERVICE) String targetService,
            @RequestParam(value = CasConstants.PARAMETER.FORMAT, required = false, defaultValue = HttpResponseConstants.FORMAT_TYPE.XML) String format) {
        _logger.debug("proxy  pgt {} , targetService {} , format {}", pgt, targetService, format);
        ProxyServiceResponseBuilder proxyServiceResponseBuilder = new ProxyServiceResponseBuilder(format);

        ProxyGrantingTicketImpl proxyGrantingTicketImpl = (ProxyGrantingTicketImpl) casProxyGrantingTicketServices.get(pgt);
        if (proxyGrantingTicketImpl != null) {
            String target;
            try {
                target = CasProxyCallbackValidator.validateTargetService(targetService);
            } catch (SecurityException e) {
                _logger.debug("CAS proxy target service rejected", e);
                proxyServiceResponseBuilder.failure()
                        .setCode(CasConstants.ERROR_CODE.INVALID_REQUEST)
                        .setDescription("Target service is not a valid URL");
                return proxyServiceResponseBuilder.serviceResponseBuilder();
            }
            ProxyTicketImpl proxyTicketImpl = new ProxyTicketImpl(
                    proxyGrantingTicketImpl.getAuthentication(),
                    proxyGrantingTicketImpl.getCasDetails(),
                    target);
            String proxyTicket = ticketServices.createTicket(proxyTicketImpl);
            proxyServiceResponseBuilder.success().setTicket(proxyTicket).setFormat(format);
        } else {
            proxyServiceResponseBuilder.failure()
                    .setCode(CasConstants.ERROR_CODE.INVALID_TICKET)
                    .setDescription("Proxy granting ticket is not recognized");
        }
        return proxyServiceResponseBuilder.serviceResponseBuilder();
    }

    @Operation(summary = "CAS 2.0 ticket代理验证接口", description = "通过ticket获取当前登录用户信息", method = "POST")
    @RequestMapping(value = CasConstants.ENDPOINT.ENDPOINT_PROXY_VALIDATE, produces = MediaType.APPLICATION_XML_VALUE, method = {RequestMethod.GET, RequestMethod.POST})

    public String proxyValidate(
            HttpServletRequest request,
            HttpServletResponse response,
            @RequestParam(value = CasConstants.PARAMETER.TICKET) String ticket,
            @RequestParam(value = CasConstants.PARAMETER.SERVICE) String service,
            @RequestParam(value = CasConstants.PARAMETER.PROXY_CALLBACK_URL, required = false) String pgtUrl,
            @RequestParam(value = CasConstants.PARAMETER.RENEW, required = false) String renew,
            @RequestParam(value = CasConstants.PARAMETER.FORMAT, required = false, defaultValue = HttpResponseConstants.FORMAT_TYPE.XML) String format) {
        _logger.debug("proxyValidate ticket {} , service {} , pgtUrl {} , renew {} , format {}", ticket, service, pgtUrl, renew, format);

        ServiceResponseBuilder serviceResponseBuilder = new ServiceResponseBuilder(format);
        ProxyTicketImpl storedTicket;
        if (ticket.startsWith(CasConstants.PREFIX.PROXY_TICKET_PREFIX)) {
            try {
                storedTicket = (ProxyTicketImpl) ticketServices.consumeTicket(ticket);
            } catch (Exception e) {
                _logger.debug("CAS proxy ticket could not be consumed", e);
                return serviceResponseBuilder.failure()
                        .setCode(CasConstants.ERROR_CODE.INVALID_TICKET)
                        .setDescription("Ticket " + ticket + " not recognized")
                        .serviceResponseBuilder();
            }
        } else {
            storedTicket = null;
        }

        if (storedTicket != null) {
            String requestService = HttpUtils.requestUrl(service);
            if (!storedTicket.isValidFor(new SimpleWebApplicationServiceImpl(requestService))) {
                _logger.debug("Proxy ticket {} is not valid for service {}", ticket, requestService);
                serviceResponseBuilder.failure()
                        .setCode(CasConstants.ERROR_CODE.INVALID_SERVICE)
                        .setDescription("Proxy ticket is not valid for this service");
                return serviceResponseBuilder.serviceResponseBuilder();
            }
            SignPrincipal authentication = ((SignPrincipal) storedTicket.getAuthentication().getPrincipal());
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

        return serviceResponseBuilder.serviceResponseBuilder();
    }

}
