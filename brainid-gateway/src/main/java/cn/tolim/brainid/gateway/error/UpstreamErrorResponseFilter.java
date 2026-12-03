package cn.tolim.brainid.gateway.error;

import cn.tolim.brainid.gateway.correlation.CorrelationHeaders;
import org.reactivestreams.Publisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.http.server.reactive.ServerHttpResponseDecorator;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
public final class UpstreamErrorResponseFilter implements GlobalFilter, Ordered {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(UpstreamErrorResponseFilter.class);

    private final GatewayProblemFactory problemFactory;

    public UpstreamErrorResponseFilter(GatewayProblemFactory problemFactory) {
        this.problemFactory = problemFactory;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpResponseDecorator response = new ServerHttpResponseDecorator(
                exchange.getResponse()) {
            @Override
            public Mono<Void> writeWith(Publisher<? extends DataBuffer> body) {
                HttpStatusCode status = getStatusCode();
                if (status != null && status.is5xxServerError()) {
                    return replaceBody(exchange, body, status);
                }
                return super.writeWith(body);
            }
        };
        return chain.filter(exchange.mutate().response(response).build());
    }

    private Mono<Void> replaceBody(ServerWebExchange exchange,
                                   Publisher<? extends DataBuffer> body,
                                   HttpStatusCode status) {
        return DataBufferUtils.join(body)
                .then(Mono.defer(() -> {
                    LOGGER.warn("Upstream returned a server error: method={}, path={}, status={}, traceId={}",
                            exchange.getRequest().getMethod(),
                            exchange.getRequest().getPath().value(),
                            status.value(),
                            exchange.getRequest().getHeaders()
                                    .getFirst(CorrelationHeaders.CORRELATION_ID));
                    ServerHttpResponse response = exchange.getResponse();
                    byte[] payload = problemFactory.encode(
                            status.value(),
                            "UPSTREAM_ERROR",
                            "Upstream service error",
                            null,
                            exchange.getRequest().getHeaders()
                                    .getFirst(CorrelationHeaders.CORRELATION_ID));
                    response.getHeaders().remove("Content-Length");
                    response.getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
                    response.getHeaders().setContentLength(payload.length);
                    return response.writeWith(
                            Mono.just(response.bufferFactory().wrap(payload)));
                }));
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 10;
    }
}
