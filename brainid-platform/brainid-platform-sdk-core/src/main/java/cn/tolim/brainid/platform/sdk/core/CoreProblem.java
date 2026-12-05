package cn.tolim.brainid.platform.sdk.core;

record CoreProblem(
        String type,
        String title,
        Integer status,
        String detail,
        String code) {
}