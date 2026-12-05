package cn.tolim.brainid.openapi.grpc;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.openapi.grpc.v1.CreateUserRequest;
import cn.tolim.brainid.openapi.grpc.v1.GetUserRequest;
import cn.tolim.brainid.openapi.grpc.v1.ListUsersRequest;
import cn.tolim.brainid.openapi.grpc.v1.ListUsersResponse;
import cn.tolim.brainid.openapi.grpc.v1.UpdateUserRequest;
import cn.tolim.brainid.openapi.grpc.v1.UserItem;
import cn.tolim.brainid.openapi.identity.OpenApiPage;
import cn.tolim.brainid.openapi.identity.OpenApiUserService;
import cn.tolim.brainid.openapi.identity.UserUpdateRequest;
import cn.tolim.brainid.openapi.identity.UserView;
import cn.tolim.brainid.openapi.security.OpenApiPrincipal;
import com.google.protobuf.BoolValue;
import io.grpc.Context;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.StreamObserver;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class UserGrpcServiceTest {

    private static final Date CREATED_DATE = new Date(1_700_000_000_500L);

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
    private final OpenApiUserService userService = mock(OpenApiUserService.class);
    private final UserGrpcService grpcService = new UserGrpcService(userService, validator);
    private final RecordingObserver<UserItem> userObserver = new RecordingObserver<>();
    private final RecordingObserver<ListUsersResponse> listObserver = new RecordingObserver<>();

    @Test
    void mapsListedUsersWithPageMetadataAndTheAuthenticatedTenant() {
        when(userService.list("inst-1", "alice", "", "", 2, 50))
                .thenReturn(OpenApiPage.of(List.of(view()), 2, 50, 51));

        runAsPrincipal(() -> grpcService.listUsers(ListUsersRequest.newBuilder()
                .setPage(2)
                .setSize(50)
                .setUserName("alice")
                .build(), listObserver));

        ListUsersResponse response = listObserver.value();
        assertThat(response.getPage().getPage()).isEqualTo(2);
        assertThat(response.getPage().getSize()).isEqualTo(50);
        assertThat(response.getPage().getTotalPages()).isEqualTo(2);
        assertThat(response.getPage().getTotalElements()).isEqualTo(51);
        assertThat(response.getItemsList()).singleElement().satisfies(item -> {
            assertThat(item.getId()).isEqualTo("user-1");
            assertThat(item.getUsername()).isEqualTo("alice");
            assertThat(item.getDisplayName()).isEqualTo("Alice");
            assertThat(item.getOrgId()).isEqualTo("org-1");
            assertThat(item.getActive()).isTrue();
            assertThat(item.getStatus()).isEqualTo(1);
            assertThat(item.getCreatedDate().getSeconds()).isEqualTo(1_700_000_000L);
            assertThat(item.getCreatedDate().getNanos()).isEqualTo(500_000_000);
        });
        verify(userService).list("inst-1", "alice", "", "", 2, 50);
    }

    @Test
    void rejectsCallsWithoutAnAuthenticatedPrincipal() {
        grpcService.getUser(GetUserRequest.newBuilder().setId("user-1").build(), userObserver);

        assertThat(userObserver.failure()).isInstanceOfSatisfying(StatusRuntimeException.class,
                failure -> assertThat(failure.getStatus().getCode())
                        .isEqualTo(Status.Code.UNAUTHENTICATED));
        verifyNoInteractions(userService);
    }

    @Test
    void mapsNotFoundDomainErrors() {
        when(userService.get("inst-1", "user-1"))
                .thenThrow(new NotFoundException("USER_NOT_FOUND", "User was not found: user-1"));

        runAsPrincipal(() -> grpcService.getUser(
                GetUserRequest.newBuilder().setId("user-1").build(), userObserver));

        assertThat(userObserver.failure()).isInstanceOfSatisfying(StatusRuntimeException.class,
                failure -> {
                    assertThat(failure.getStatus().getCode()).isEqualTo(Status.Code.NOT_FOUND);
                    assertThat(failure.getStatus().getDescription()).contains("USER_NOT_FOUND");
                });
    }

    @Test
    void mapsUnexpectedFailuresToInternalWithoutLeakingTheMessage() {
        when(userService.get("inst-1", "user-1"))
                .thenThrow(new IllegalStateException("select * from brainid_userinfo failed"));

        runAsPrincipal(() -> grpcService.getUser(
                GetUserRequest.newBuilder().setId("user-1").build(), userObserver));

        assertThat(userObserver.failure()).isInstanceOfSatisfying(StatusRuntimeException.class,
                failure -> {
                    assertThat(failure.getStatus().getCode()).isEqualTo(Status.Code.INTERNAL);
                    assertThat(failure.getStatus().getDescription()).isEqualTo("Internal server error");
                });
    }

    @Test
    void updatesOnlyTheFieldsPresentInTheRequest() {
        when(userService.update(any(), any(), any())).thenReturn(view());

        runAsPrincipal(() -> grpcService.updateUser(UpdateUserRequest.newBuilder()
                .setId("user-1")
                .setEmail("alice@example.com")
                .setActive(BoolValue.of(false))
                .build(), userObserver));

        ArgumentCaptor<UserUpdateRequest> captured =
                ArgumentCaptor.forClass(UserUpdateRequest.class);
        verify(userService).update(eq("inst-1"), eq("user-1"), captured.capture());
        UserUpdateRequest update = captured.getValue();
        assertThat(update.email()).isEqualTo("alice@example.com");
        assertThat(update.displayName()).isNull();
        assertThat(update.mobile()).isNull();
        assertThat(update.orgId()).isNull();
        assertThat(update.active()).isFalse();
        assertThat(userObserver.value().getId()).isEqualTo("user-1");
    }

    @Test
    void rejectsBlankIdentifiersAsInvalidArguments() {
        runAsPrincipal(() -> grpcService.getUser(GetUserRequest.getDefaultInstance(),
                userObserver));

        assertThat(userObserver.failure()).isInstanceOfSatisfying(StatusRuntimeException.class,
                failure -> {
                    assertThat(failure.getStatus().getCode())
                            .isEqualTo(Status.Code.INVALID_ARGUMENT);
                    assertThat(failure.getStatus().getDescription())
                            .contains("GRPC_INVALID_ARGUMENT");
                });
        verifyNoInteractions(userService);
    }

    @Test
    void rejectsCreatePayloadsThatViolateTheRequestConstraints() {
        runAsPrincipal(() -> grpcService.createUser(CreateUserRequest.newBuilder()
                .setUsername(" ")
                .setPassword("secret-password")
                .build(), userObserver));

        assertThat(userObserver.failure()).isInstanceOfSatisfying(StatusRuntimeException.class,
                failure -> {
                    assertThat(failure.getStatus().getCode())
                            .isEqualTo(Status.Code.INVALID_ARGUMENT);
                    assertThat(failure.getStatus().getDescription()).contains("username");
                });
        verifyNoInteractions(userService);
    }

    @Test
    void rejectsUpdatePayloadsWithMalformedEmails() {
        runAsPrincipal(() -> grpcService.updateUser(UpdateUserRequest.newBuilder()
                .setId("user-1")
                .setEmail("not-an-email")
                .build(), userObserver));

        assertThat(userObserver.failure()).isInstanceOfSatisfying(StatusRuntimeException.class,
                failure -> {
                    assertThat(failure.getStatus().getCode())
                            .isEqualTo(Status.Code.INVALID_ARGUMENT);
                    assertThat(failure.getStatus().getDescription()).contains("email");
                });
        verifyNoInteractions(userService);
    }

    private static void runAsPrincipal(Runnable call) {
        GrpcCallContext.attach(Context.current(), new OpenApiPrincipal("order", "inst-1"))
                .run(call);
    }

    private static UserView view() {
        return new UserView("user-1", "alice", "Alice", "alice@example.com", "13800000000",
                "org-1", true, 1, CREATED_DATE);
    }

    private static final class RecordingObserver<T> implements StreamObserver<T> {

        private T value;
        private Throwable failure;

        @Override
        public void onNext(T next) {
            this.value = next;
        }

        @Override
        public void onError(Throwable error) {
            this.failure = error;
        }

        @Override
        public void onCompleted() {
        }

        T value() {
            return value;
        }

        Throwable failure() {
            return failure;
        }
    }
}