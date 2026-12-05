package cn.tolim.brainid.openapi.grpc;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

record GrpcIdentifier(@NotBlank @Size(max = 45) String value) {
}