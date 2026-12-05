package cn.tolim.brainid.openapi.grpc;

class GrpcUnauthenticatedException extends RuntimeException {

    private static final long serialVersionUID = 4602340803326315732L;

    GrpcUnauthenticatedException() {
        super("The gRPC call carries no authenticated application credential");
    }
}