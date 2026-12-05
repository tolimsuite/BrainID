package cn.tolim.brainid.openapi.grpc.v1;

import com.google.protobuf.Message;
import io.grpc.MethodDescriptor;
import io.grpc.protobuf.ProtoUtils;

final class GrpcUnaryMethods {

    private GrpcUnaryMethods() {
    }

    static <ReqT extends Message, RespT extends Message> MethodDescriptor<ReqT, RespT> unary(
            String serviceName, String methodName, ReqT request, RespT response) {
        return MethodDescriptor.<ReqT, RespT>newBuilder()
                .setType(MethodDescriptor.MethodType.UNARY)
                .setFullMethodName(MethodDescriptor.generateFullMethodName(serviceName, methodName))
                .setSampledToLocalTracing(true)
                .setRequestMarshaller(ProtoUtils.marshaller(request))
                .setResponseMarshaller(ProtoUtils.marshaller(response))
                .build();
    }
}