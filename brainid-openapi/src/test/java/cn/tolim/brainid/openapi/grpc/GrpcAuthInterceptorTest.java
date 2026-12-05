package cn.tolim.brainid.openapi.grpc;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.risk.QuotaService;
import cn.tolim.brainid.openapi.grpc.v1.ListUsersRequest;
import cn.tolim.brainid.openapi.grpc.v1.ListUsersResponse;
import cn.tolim.brainid.openapi.grpc.v1.Page;
import cn.tolim.brainid.openapi.grpc.v1.UserServiceGrpc;
import cn.tolim.brainid.openapi.security.ApplicationCredentialAuthenticator;
import io.grpc.ManagedChannel;
import io.grpc.Metadata;
import io.grpc.Server;
import io.grpc.ServerInterceptors;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.inprocess.InProcessChannelBuilder;
import io.grpc.inprocess.InProcessServerBuilder;
import io.grpc.stub.MetadataUtils;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class GrpcAuthInterceptorTest {

    private static final String CREDENTIAL = "order:secret";

    private final ApplicationCredentialAuthenticator authenticator =
            mock(ApplicationCredentialAuthenticator.class);
    private final QuotaService quotaService = mock(QuotaService.class);
    private final GrpcAuthInterceptor interceptor =
            new GrpcAuthInterceptor(authenticator, quotaService);
    private final StubUserService userService = new StubUserService();
    private final Server server;
    private final ManagedChannel channel;

    GrpcAuthInterceptorTest() throws IOException {
        String name = InProcessServerBuilder.generateName();
        server = InProcessServerBuilder.forName(name)
                .addService(ServerInterceptors.intercept(userService, interceptor))
                .build()
                .start();
        channel = InProcessChannelBuilder.forName(name).build();
    }

    @AfterEach
    void shutdown() throws InterruptedException {
        channel.shutdownNow();
        server.shutdownNow();
        channel.awaitTermination(5, TimeUnit.SECONDS);
        server.awaitTermination(5, TimeUnit.SECONDS);
    }

    @Test
    void authenticatesValidCredentialsAndExposesTheTenant() {
        when(authenticator.authenticate(header(CREDENTIAL)))
                .thenReturn(Optional.of(application("order", "inst-1")));

        ListUsersResponse response = authorizedStub().listUsers(
                ListUsersRequest.newBuilder().setPage(2).setSize(5).build());

        assertThat(response.getPage().getPage()).isEqualTo(2);
        assertThat(userService.observedInstId()).isEqualTo("inst-1");
        verify(quotaService).check("inst-1", "openapi.requests", 1);
    }

    @Test
    void rejectsCallsWithoutAuthorizationMetadata() {
        when(authenticator.authenticate(null)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> stub().listUsers(ListUsersRequest.getDefaultInstance()))
                .isInstanceOfSatisfying(StatusRuntimeException.class, failure ->
                        assertThat(failure.getStatus().getCode())
                                .isEqualTo(Status.Code.UNAUTHENTICATED));
        verifyNoInteractions(quotaService);
        assertThat(userService.observedInstId()).isNull();
    }

    @Test
    void rejectsCallsWithInvalidCredentials() {
        when(authenticator.authenticate(header("order:wrong"))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authorizedStub("order:wrong")
                .listUsers(ListUsersRequest.getDefaultInstance()))
                .isInstanceOfSatisfying(StatusRuntimeException.class, failure ->
                        assertThat(failure.getStatus().getCode())
                                .isEqualTo(Status.Code.UNAUTHENTICATED));
        assertThat(userService.observedInstId()).isNull();
    }

    @Test
    void mapsAnExceededQuotaToResourceExhausted() {
        when(authenticator.authenticate(header(CREDENTIAL)))
                .thenReturn(Optional.of(application("order", "inst-1")));
        doThrow(new ValidationException("QUOTA_EXCEEDED",
                "Quota openapi.requests is exceeded for 202612"))
                .when(quotaService).check("inst-1", "openapi.requests", 1);

        assertThatThrownBy(() -> authorizedStub()
                .listUsers(ListUsersRequest.getDefaultInstance()))
                .isInstanceOfSatisfying(StatusRuntimeException.class, failure ->
                        assertThat(failure.getStatus().getCode())
                                .isEqualTo(Status.Code.RESOURCE_EXHAUSTED));
        assertThat(userService.observedInstId()).isNull();
    }

    @Test
    void mapsAQuotaStoreFailureToUnavailable() {
        when(authenticator.authenticate(header(CREDENTIAL)))
                .thenReturn(Optional.of(application("order", "inst-1")));
        doThrow(new IllegalStateException("quota store is unreachable"))
                .when(quotaService).check("inst-1", "openapi.requests", 1);

        assertThatThrownBy(() -> authorizedStub()
                .listUsers(ListUsersRequest.getDefaultInstance()))
                .isInstanceOfSatisfying(StatusRuntimeException.class, failure ->
                        assertThat(failure.getStatus().getCode())
                                .isEqualTo(Status.Code.UNAVAILABLE));
    }

    private UserServiceGrpc.UserServiceBlockingStub stub() {
        return UserServiceGrpc.newBlockingStub(channel);
    }

    private UserServiceGrpc.UserServiceBlockingStub authorizedStub() {
        return authorizedStub(CREDENTIAL);
    }

    private UserServiceGrpc.UserServiceBlockingStub authorizedStub(String credential) {
        Metadata metadata = new Metadata();
        metadata.put(Metadata.Key.of("authorization", Metadata.ASCII_STRING_MARSHALLER),
                header(credential));
        return stub().withInterceptors(MetadataUtils.newAttachHeadersInterceptor(metadata));
    }

    private static String header(String credential) {
        return "Basic " + Base64.getEncoder()
                .encodeToString(credential.getBytes(StandardCharsets.UTF_8));
    }

    private static Apps application(String id, String instId) {
        Apps application = new Apps();
        application.setId(id);
        application.setInstId(instId);
        application.setStatus(1);
        return application;
    }

    private static final class StubUserService extends UserServiceGrpc.UserServiceImplBase {

        private final AtomicReference<String> instId = new AtomicReference<>();

        @Override
        public void listUsers(ListUsersRequest request,
                              StreamObserver<ListUsersResponse> observer) {
            instId.set(GrpcCallContext.requirePrincipal().instId());
            observer.onNext(ListUsersResponse.newBuilder()
                    .setPage(Page.newBuilder().setPage(request.getPage()))
                    .build());
            observer.onCompleted();
        }

        String observedInstId() {
            return instId.get();
        }
    }
}