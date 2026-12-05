package cn.tolim.brainid.openapi.grpc;

import cn.tolim.brainid.openapi.grpc.v1.Page;
import cn.tolim.brainid.openapi.identity.OpenApiPage;

final class GrpcValues {

    private GrpcValues() {
    }

    static Page page(OpenApiPage<?> page) {
        return Page.newBuilder()
                .setPage(page.page())
                .setSize(page.size())
                .setTotalPages(page.totalPages())
                .setTotalElements(page.totalElements())
                .build();
    }

    // Proto3 strings cannot express null, so an absent column becomes an empty value.
    static String text(String value) {
        return value == null ? "" : value;
    }

    // Proto3 update fields cannot express absence, so an empty value means "unchanged".
    static String optional(String value) {
        return value.isEmpty() ? null : value;
    }
}