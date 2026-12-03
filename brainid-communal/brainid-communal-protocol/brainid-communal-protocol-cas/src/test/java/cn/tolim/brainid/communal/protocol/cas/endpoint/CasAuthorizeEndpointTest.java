package cn.tolim.brainid.communal.protocol.cas.endpoint;

import cn.tolim.brainid.communal.data.apps.entity.AppsCasDetails;
import cn.tolim.brainid.communal.data.apps.service.AppsCasDetailsService;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.protocol.authorize.access.ApplicationAccessGuard;
import cn.tolim.brainid.communal.protocol.cas.ticket.Ticket;
import cn.tolim.brainid.communal.protocol.cas.ticket.TicketServices;
import cn.tolim.brainid.communal.protocol.cas.ticket.CasConstants;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.ModelAndView;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CasAuthorizeEndpointTest {

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void htmlEntryReturnsRefusedPageWhenApplicationAccessIsDenied() {
        TestEndpoint endpoint = endpoint(details());
        endpoint.useGuard(denyingGuard());

        ModelAndView result = endpoint.casLogin(
                "https://app.example/callback", null, null);

        assertThat(result.getViewName()).isEqualTo("authorize/authorize_refused");
    }

    @Test
    void grantingEntryReturnsRefusedPageWithoutCreatingTicket() {
        AppsCasDetails details = details();
        Map<String, Object> attributes = bindRequest();
        WebContext.setAttribute(CasConstants.PARAMETER.ENDPOINT_CAS_DETAILS, details);
        CountingTicketServices ticketServices = new CountingTicketServices();
        TestEndpoint endpoint = endpoint(details);
        endpoint.ticketServices = ticketServices;
        endpoint.useGuard(denyingGuard());

        ModelAndView result = endpoint.grantingTicket(
                null, WebContext.getRequest(), null);

        assertThat(result.getViewName()).isEqualTo("authorize/authorize_refused");
        assertThat(ticketServices.createCalls).isZero();
        assertThat(attributes).containsKey(CasConstants.PARAMETER.ENDPOINT_CAS_DETAILS);
    }

    @Test
    void disabledEnforcementContinuesToRedirectToGranting() {
        AppsCasDetails details = details();
        bindRequest();
        TestEndpoint endpoint = endpoint(details);
        endpoint.useGuard(ApplicationAccessGuard.disabled());

        ModelAndView result = endpoint.casLogin(
                "https://app.example/callback?service=app", WebContext.getRequest(), null);

        assertThat(result.getViewName())
                .isEqualTo("redirect:" + CasConstants.ENDPOINT.ENDPOINT_SERVICE_TICKET_GRANTING);
    }

    private TestEndpoint endpoint(AppsCasDetails details) {
        TestEndpoint endpoint = new TestEndpoint();
        endpoint.casDetailsService = detailsService(details);
        return endpoint;
    }

    private AppsCasDetails details() {
        AppsCasDetails details = new AppsCasDetails();
        details.setId("app-1");
        details.setAppName("CAS App");
        details.setService("https://app.example/callback");
        details.setCallbackUrl("https://app.example/callback");
        details.setExpires(60);
        return details;
    }

    private Map<String, Object> bindRequest() {
        Map<String, Object> attributes = new HashMap<>();
        HttpSession session = (HttpSession) Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{HttpSession.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getAttribute" -> attributes.get(args[0]);
                    case "setAttribute" -> {
                        attributes.put((String) args[0], args[1]);
                        yield null;
                    }
                    case "removeAttribute" -> {
                        attributes.remove(args[0]);
                        yield null;
                    }
                    case "getId" -> "session-1";
                    default -> defaultValue(method.getReturnType());
                });
        HttpServletRequest request = (HttpServletRequest) Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{HttpServletRequest.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getSession" -> session;
                    case "getParameterMap" -> Map.of();
                    case "getParameter" -> null;
                    default -> defaultValue(method.getReturnType());
                });
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        return attributes;
    }

    private AppsCasDetailsService detailsService(AppsCasDetails details) {
        return (AppsCasDetailsService) Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{AppsCasDetailsService.class},
                (proxy, method, args) -> method.getName().equals("get")
                        ? details : defaultValue(method.getReturnType()));
    }

    private ApplicationAccessGuard denyingGuard() {
        return new ApplicationAccessGuard(
                (instId, appId, userId, administrator) -> {
                    throw new AssertionError("Denied guard must not call the service.");
                }, true) {
            @Override
            public boolean isAllowed(String appId) {
                return false;
            }
        };
    }

    private static Object defaultValue(Class<?> type) {
        if (!type.isPrimitive()) {
            return null;
        }
        if (type == boolean.class) {
            return false;
        }
        if (type == byte.class) {
            return (byte) 0;
        }
        if (type == short.class) {
            return (short) 0;
        }
        if (type == int.class) {
            return 0;
        }
        if (type == long.class) {
            return 0L;
        }
        if (type == float.class) {
            return 0F;
        }
        if (type == double.class) {
            return 0D;
        }
        if (type == char.class) {
            return '\0';
        }
        return null;
    }

    private static final class TestEndpoint extends CasAuthorizeEndpoint {
        private void useGuard(ApplicationAccessGuard guard) {
            this.applicationAccessGuard = guard;
        }
    }

    private static final class CountingTicketServices implements TicketServices {
        private int createCalls;

        @Override
        public String createTicket(Ticket ticket) {
            createCalls++;
            return "ticket";
        }

        @Override
        public String createTicket(Ticket ticket, int validitySeconds) {
            createCalls++;
            return "ticket";
        }

        @Override
        public Ticket consumeTicket(String ticketId) {
            return null;
        }

        @Override
        public void store(String ticketId, Ticket ticket) {
        }

        @Override
        public void store(String ticketId, Ticket ticket, int validitySeconds) {
        }

        @Override
        public Ticket remove(String ticket) {
            return null;
        }

        @Override
        public Ticket get(String ticketId) {
            return null;
        }
    }
}
