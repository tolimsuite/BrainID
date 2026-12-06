package cn.tolim.brainid.gateway.security;

import cn.tolim.brainid.gateway.error.GatewayProblemFactory;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class WafGlobalFilterTest {

    private final GatewayProblemFactory problemFactory = mock(GatewayProblemFactory.class);
    private final WafGlobalFilter filter = new WafGlobalFilter(new WafProperties(), problemFactory);

    @Test
    void rejectsBlockedRequestsWithAProblemResponse() {
        when(problemFactory.encode(anyInt(), anyString(), anyString(), anyString(), anyString()))
                .thenReturn("{}".getBytes());
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/apis/x?q=1+union+select+password")
                        .header("User-Agent", "Mozilla/5.0")
                        .header("X-Correlation-Id", "waf-test")
                        .build());
        String rawQuery = exchange.getRequest().getURI().getRawQuery();
        assertThat(rawQuery).isEqualTo("q=1+union+select+password");
        assertThat(new WafRuleSet(new WafProperties())
                .inspect("GET", "/apis/x", rawQuery, "Mozilla/5.0", null, 0).blocked()).isTrue();

        filter.filter(exchange, current -> Mono.empty()).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void passesAllowedRequestsDownTheChain() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/apis/x?tab=security")
                        .header("User-Agent", "Mozilla/5.0")
                        .build());

        filter.filter(exchange, current -> {
            current.getResponse().setStatusCode(HttpStatus.OK);
            return current.getResponse().setComplete();
        }).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.OK);
    }
}