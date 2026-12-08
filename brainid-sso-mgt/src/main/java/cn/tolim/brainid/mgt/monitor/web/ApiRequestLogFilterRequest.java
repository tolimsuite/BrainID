package cn.tolim.brainid.mgt.monitor.web;

import java.time.LocalDate;

public record ApiRequestLogFilterRequest(
        String requestId,
        String ip,
        String path,
        String token,
        String userId,
        String adminId,
        LocalDate from,
        LocalDate to,
        Integer status) {
}