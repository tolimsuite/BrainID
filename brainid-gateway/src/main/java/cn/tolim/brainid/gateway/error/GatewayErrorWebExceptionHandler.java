package cn.tolim.brainid.gateway.error;

import cn.tolim.brainid.gateway.correlation.CorrelationHeaders;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.webflux.error.ErrorWebExceptionHandler;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
@Order(-2)
public final class GatewayErrorWebExceptionHandler implements ErrorWebExceptionHandler {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(GatewayErrorWebExceptionHandler.class);

    private final GatewayProblemFactory problemFactory;

    public GatewayErrorWebExceptionHandler(GatewayProblemFactory problemFactory) {
        this.problemFactory = problemFactory;
    }

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable exception) {
        if (exchange.getResponse().isCommitted()) {
            return Mono.error(exception);
        }
        HttpStatusCode status = resolveStatus(exception);
        String code = resolveCode(status);
        String correlationId = exchange.getRequest().getHeaders()
                .getFirst(CorrelationHeaders.CORRELATION_ID);
        if (status.is5xxServerError()) {
            LOGGER.error("Gateway request failed: method={}, path={}, status={}, traceId={}",
                    exchange.getRequest().getMethod(),
                    exchange.getRequest().getPath().value(),
                    status.value(),
                    correlationId,
                    exception);
        } else {
            LOGGER.info("Gateway request rejected: method={}, path={}, status={}, code={}, traceId={}",
                    exchange.getRequest().getMethod(),
                    exchange.getRequest().getPath().value(),
                    status.value(),
                    code,
                    correlationId);
        }
        byte[] body = problemFactory.encode(
                status.value(),
                code,
                resolveTitle(status),
                resolveDetail(status),
                correlationId);
        exchange.getResponse().setStatusCode(status);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        exchange.getResponse().getHeaders().setContentLength(body.length);
        return exchange.getResponse().writeWith(
                Mono.just(exchange.getResponse().bufferFactory().wrap(body)));
    }

    private HttpStatusCode resolveStatus(Throwable exception) {
        if (exception instanceof ResponseStatusException responseStatusException) {
            return responseStatusException.getStatusCode();
        }
        return HttpStatus.INTERNAL_SERVER_ERROR;
    }

    private String resolveCode(HttpStatusCode status) {
        if (status.value() == HttpStatus.NOT_FOUND.value()) {
            return "ROUTE_NOT_FOUND";
        }
        if (status.is4xxClientError()) {
            return "GATEWAY_REQUEST_REJECTED";
        }
        return "GATEWAY_ERROR";
    }

    private String resolveTitle(HttpStatusCode status) {
        if (status.value() == HttpStatus.NOT_FOUND.value()) {
            return "Route not found";
        }
        if (status.is4xxClientError()) {
            return "Gateway request rejected";
        }
        return "Gateway error";
    }

    private String resolveDetail(HttpStatusCode status) {
        if (status.value() == HttpStatus.NOT_FOUND.value()) {
            return "No gateway route matched the request path";
        }
        if (status.is4xxClientError()) {
            return "The gateway rejected the request";
        }
        return null;
    }
}
