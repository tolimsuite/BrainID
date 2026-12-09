package cn.tolim.brainid.mgt.verification.web;

import java.util.Map;

public record VerificationProviderUpdateRequest(
        Map<String, String> config, Map<String, String> secrets) {
}