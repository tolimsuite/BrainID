package cn.tolim.brainid.openapi.grpc;

import cn.tolim.brainid.openapi.grpc.v1.CreateOrganizationRequest;
import cn.tolim.brainid.openapi.grpc.v1.GetOrganizationRequest;
import cn.tolim.brainid.openapi.grpc.v1.ListOrganizationsRequest;
import cn.tolim.brainid.openapi.grpc.v1.ListOrganizationsResponse;
import cn.tolim.brainid.openapi.grpc.v1.OrganizationItem;
import cn.tolim.brainid.openapi.grpc.v1.UpdateOrganizationRequest;
import cn.tolim.brainid.openapi.identity.OpenApiOrganizationService;
import cn.tolim.brainid.openapi.identity.OpenApiPage;
import cn.tolim.brainid.openapi.identity.OrganizationView;
import cn.tolim.brainid.openapi.security.OpenApiPrincipal;
import com.google.protobuf.BoolValue;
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

class OrganizationGrpcServiceTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
    private final OpenApiOrganizationService organizationService =
            mock(OpenApiOrganizationService.class);
    private final OrganizationGrpcService grpcService =
            new OrganizationGrpcService(organizationService, validator);
    private final RecordingObserver<OrganizationItem> itemObserver = new RecordingObserver<>();
    private final RecordingObserver<ListOrganizationsResponse> listObserver =
            new RecordingObserver<>();

    @Test
    void mapsListedOrganizationsWithTheAuthenticatedTenant() {
        OrganizationView view = new OrganizationView("org-1", "ROOT", "Headquarters", "org-0",
                "ROOT", "Headquarters", 1, true, 1, new Date(1_700_000_000_000L));
        when(organizationService.list("inst-1", "Head", null, 1, 20))
                .thenReturn(OpenApiPage.of(List.of(view), 1, 20, 1));

        runAsPrincipal(() -> grpcService.listOrganizations(
                ListOrganizationsRequest.newBuilder()
                        .setName("Head")
                        .setPage(1)
                        .setSize(20)
                        .build(), listObserver));

        ListOrganizationsResponse response = listObserver.value();
        assertThat(response.getPage().getTotalElements()).isEqualTo(1);
        assertThat(response.getItemsList()).singleElement().satisfies(item -> {
            assertThat(item.getId()).isEqualTo("org-1");
            assertThat(item.getName()).isEqualTo("Headquarters");
            assertThat(item.getCode()).isEqualTo("ROOT");
            assertThat(item.getParentId()).isEqualTo("org-0");
            assertThat(item.getStatus()).isEqualTo(1);
        });
        verify(organizationService).list("inst-1", "Head", null, 1, 20);
    }

    @Test
    void rejectsOrganizationActivationBecauseTheServiceCannotApplyIt() {
        runAsPrincipal(() -> grpcService.updateOrganization(UpdateOrganizationRequest.newBuilder()
                .setId("org-1")
                .setActive(BoolValue.of(false))
                .build(), itemObserver));

        assertThat(itemObserver.failure()).isInstanceOfSatisfying(StatusRuntimeException.class,
                failure -> {
                    assertThat(failure.getStatus().getCode())
                            .isEqualTo(Status.Code.INVALID_ARGUMENT);
                    assertThat(failure.getStatus().getDescription())
                            .contains("ORGANIZATION_ACTIVE_UNSUPPORTED");
                });
        verifyNoInteractions(organizationService);
    }

    @Test
    void rejectsCreatePayloadsWithoutAName() {
        runAsPrincipal(() -> grpcService.createOrganization(
                CreateOrganizationRequest.getDefaultInstance(), itemObserver));

        assertThat(itemObserver.failure()).isInstanceOfSatisfying(StatusRuntimeException.class,
                failure -> {
                    assertThat(failure.getStatus().getCode())
                            .isEqualTo(Status.Code.INVALID_ARGUMENT);
                    assertThat(failure.getStatus().getDescription()).contains("name");
                });
        verifyNoInteractions(organizationService);
    }

    @Test
    void rejectsBlankIdentifiersAsInvalidArguments() {
        runAsPrincipal(() -> grpcService.getOrganization(
                GetOrganizationRequest.getDefaultInstance(), itemObserver));

        assertThat(itemObserver.failure()).isInstanceOfSatisfying(StatusRuntimeException.class,
                failure -> assertThat(failure.getStatus().getCode())
                        .isEqualTo(Status.Code.INVALID_ARGUMENT));
        verifyNoInteractions(organizationService);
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