package cn.tolim.brainid.mgt.verification.web;

import java.time.Instant;

public record VerificationProviderTestResult(boolean ok, String message, Instant checkedAt) {
}