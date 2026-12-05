package cn.tolim.brainid.openapi.grpc;

import io.grpc.InsecureServerCredentials;
import io.grpc.Server;
import io.grpc.netty.shaded.io.grpc.netty.NettyServerBuilder;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.concurrent.TimeUnit;

@Component
public class BrainIdGrpcServer {

    private static final Logger LOGGER = LoggerFactory.getLogger(BrainIdGrpcServer.class);
    private static final long STOP_TIMEOUT_SECONDS = 5L;
    private static final int MIN_PORT = 1;
    private static final int MAX_PORT = 65_535;

    private final boolean enabled;
    private final String address;
    private final int port;
    private final int maxInboundMessageSize;
    private final GrpcAuthInterceptor authInterceptor;
    private final UserGrpcService userService;
    private final OrganizationGrpcService organizationService;
    private final GroupGrpcService groupService;
    private final PolicyGrpcService policyService;
    private Server server;

    public BrainIdGrpcServer(@Value("${brainid.grpc.enabled:false}") boolean enabled,
                             @Value("${brainid.grpc.address:127.0.0.1}") String address,
                             @Value("${brainid.grpc.port:9530}") int port,
                             @Value("${brainid.grpc.max-inbound-message-size:4194304}")
                             int maxInboundMessageSize,
                             GrpcAuthInterceptor authInterceptor,
                             UserGrpcService userService,
                             OrganizationGrpcService organizationService,
                             GroupGrpcService groupService,
                             PolicyGrpcService policyService) {
        if (StringUtils.isBlank(address)) {
            throw new IllegalArgumentException("brainid.grpc.address must not be blank");
        }
        if (port < MIN_PORT || port > MAX_PORT) {
            throw new IllegalArgumentException("brainid.grpc.port is out of range: " + port);
        }
        this.enabled = enabled;
        this.address = address.trim();
        this.port = port;
        this.maxInboundMessageSize = maxInboundMessageSize;
        this.authInterceptor = authInterceptor;
        this.userService = userService;
        this.organizationService = organizationService;
        this.groupService = groupService;
        this.policyService = policyService;
    }

    // Plaintext gRPC is intended for private networks; TLS termination is not part of this server.
    @PostConstruct
    void start() throws IOException {
        if (!enabled) {
            LOGGER.info("BrainID gRPC management API is disabled");
            return;
        }
        server = NettyServerBuilder
                .forAddress(new InetSocketAddress(address, port),
                        InsecureServerCredentials.create())
                .maxInboundMessageSize(maxInboundMessageSize)
                .intercept(authInterceptor)
                .addService(userService)
                .addService(organizationService)
                .addService(groupService)
                .addService(policyService)
                .build()
                .start();
        LOGGER.info("BrainID gRPC management API listening on {}:{}", address,
                server.getPort());
    }

    @PreDestroy
    void stop() {
        if (server == null) {
            return;
        }
        server.shutdownNow();
        try {
            if (!server.awaitTermination(STOP_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                LOGGER.warn("BrainID gRPC management API did not stop within {} seconds",
                        STOP_TIMEOUT_SECONDS);
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            LOGGER.warn("Interrupted while stopping the BrainID gRPC management API");
        }
    }
}