package cn.tolim.brainid.openapi.grpc;

import cn.tolim.brainid.openapi.grpc.v1.GetGroupRequest;
import cn.tolim.brainid.openapi.grpc.v1.GroupItem;
import cn.tolim.brainid.openapi.grpc.v1.ListGroupsRequest;
import cn.tolim.brainid.openapi.grpc.v1.ListGroupsResponse;
import cn.tolim.brainid.openapi.identity.GroupView;
import cn.tolim.brainid.openapi.identity.OpenApiGroupService;
import cn.tolim.brainid.openapi.identity.OpenApiPage;
import cn.tolim.brainid.openapi.security.OpenApiPrincipal;
import io.grpc.Context;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.StreamObserver;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class GroupGrpcServiceTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
    private final OpenApiGroupService groupService = mock(OpenApiGroupService.class);
    private final GroupGrpcService grpcService = new GroupGrpcService(groupService, validator);
    private final RecordingObserver<GroupItem> itemObserver = new RecordingObserver<>();
    private final RecordingObserver<ListGroupsResponse> listObserver = new RecordingObserver<>();

    @Test
    void mapsListedGroupsWithTheAuthenticatedTenant() {
        GroupView view = new GroupView("group-1", "Operators", "OPS", "STATIC", true, 1,
                new Date(1_700_000_000_000L));
        when(groupService.list("inst-1", "Operators", 1, 20))
                .thenReturn(OpenApiPage.of(List.of(view), 1, 20, 1));

        runAsPrincipal(() -> grpcService.listGroups(ListGroupsRequest.newBuilder()
                .setName("Operators")
                .setPage(1)
                .setSize(20)
                .build(), listObserver));

        assertThat(listObserver.value().getItemsList()).singleElement().satisfies(item -> {
            assertThat(item.getId()).isEqualTo("group-1");
            assertThat(item.getName()).isEqualTo("Operators");
            assertThat(item.getCode()).isEqualTo("OPS");
            assertThat(item.getStatus()).isEqualTo(1);
        });
        verify(groupService).list("inst-1", "Operators", 1, 20);
    }

    @Test
    void rejectsBlankIdentifiersAsInvalidArguments() {
        runAsPrincipal(() -> grpcService.getGroup(GetGroupRequest.getDefaultInstance(),
                itemObserver));

        assertThat(itemObserver.failure()).isInstanceOfSatisfying(StatusRuntimeException.class,
                failure -> {
                    assertThat(failure.getStatus().getCode())
                            .isEqualTo(Status.Code.INVALID_ARGUMENT);
                    assertThat(failure.getStatus().getDescription())
                            .contains("GRPC_INVALID_ARGUMENT");
                });
        verifyNoInteractions(groupService);
    }

    private static void runAsPrincipal(Runnable call) {
        GrpcCallContext.attach(Context.current(), new OpenApiPrincipal("order", "inst-1"))
                .run(call);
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