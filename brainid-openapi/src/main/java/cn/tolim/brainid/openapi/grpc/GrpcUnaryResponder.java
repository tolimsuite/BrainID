package cn.tolim.brainid.openapi.grpc;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.DomainException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.StreamObserver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.function.Supplier;

final class GrpcUnaryResponder {

    private static final Logger LOGGER = LoggerFactory.getLogger(GrpcUnaryResponder.class);
    private static final String INTERNAL_DESCRIPTION = "Internal server error";

    private GrpcUnaryResponder() {
    }

    static <T> void respond(StreamObserver<T> observer, Supplier<T> call) {
        T response;
        try {
            response = call.get();
        } catch (GrpcUnauthenticatedException exception) {
            observer.onError(Status.UNAUTHENTICATED.asRuntimeException());
            return;
        } catch (NotFoundException exception) {
            observer.onError(clientStatus(Status.NOT_FOUND, exception));
            return;
        } catch (ConflictException exception) {
            observer.onError(clientStatus(Status.ALREADY_EXISTS, exception));
            return;
        } catch (ValidationException exception) {
            observer.onError(clientStatus(Status.INVALID_ARGUMENT, exception));
            return;
        } catch (RuntimeException exception) {
            LOGGER.error("Open API gRPC call failed", exception);
            observer.onError(Status.INTERNAL
                    .withDescription(INTERNAL_DESCRIPTION)
                    .asRuntimeException());
            return;
        }
        observer.onNext(response);
        observer.onCompleted();
    }

    private static StatusRuntimeException clientStatus(Status status, DomainException exception) {
        return status
                .withDescription(exception.getCode() + ": " + exception.getMessage())
                .asRuntimeException();
    }
}