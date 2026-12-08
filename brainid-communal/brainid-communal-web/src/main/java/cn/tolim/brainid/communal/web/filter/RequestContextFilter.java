package cn.tolim.brainid.communal.web.filter;

import java.io.IOException;
import java.util.Optional;

import cn.tolim.brainid.communal.context.client.ClientAddresses;
import cn.tolim.brainid.communal.context.request.RequestContext;
import cn.tolim.brainid.communal.context.scope.RequestContexts;
import cn.tolim.brainid.communal.context.trace.TraceIds;
import cn.tolim.brainid.communal.context.trace.Traceparent;
import cn.tolim.brainid.communal.logger.mdc.MdcContexts;
import cn.tolim.brainid.communal.web.headers.WebHeaders;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.filter.OncePerRequestFilter;

@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class RequestContextFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        RequestContext context = buildContext(request);
        // set before the chain so the header survives filters that write and commit the response
        response.setHeader(WebHeaders.TRACE_ID, context.traceId());
        try {
            RequestContexts.call(context, () -> {
                MdcContexts.call(context, () -> {
                    chain.doFilter(request, response);
                    return null;
                });
                return null;
            });
        } catch (ServletException | IOException e) {
            throw e;
        } catch (Exception e) {
            throw new ServletException("request filter failed", e);
        }
    }

    private static RequestContext buildContext(HttpServletRequest request) {
        return new RequestContext(resolveTraceId(request), resolveClientIp(request), null, null);
    }

    private static String resolveTraceId(HttpServletRequest request) {
        Optional<Traceparent> traceparent = Traceparent.fromHeader(request.getHeader(WebHeaders.TRACEPARENT));
        if (traceparent.isPresent()) {
            return traceparent.get().traceId();
        }
        String header = request.getHeader(WebHeaders.TRACE_ID);
        if (header != null && TraceIds.isValid(header.strip())) {
            return header.strip();
        }
        return TraceIds.newTraceId();
    }

    private static String resolveClientIp(HttpServletRequest request) {
        Optional<String> forwarded = ClientAddresses.fromXForwardedFor(request.getHeader(WebHeaders.FORWARDED_FOR));
        if (forwarded.isPresent()) {
            return forwarded.get();
        }
        String remoteAddress = request.getRemoteAddr();
        return remoteAddress == null || remoteAddress.isBlank() ? null : remoteAddress;
    }
}