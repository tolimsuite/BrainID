package cn.tolim.brainid.mgt.verification.web;

import java.util.List;

public record VerificationRecordPageResponse(
        List<VerificationRecordItem> items, int page, int size, long total) {
}