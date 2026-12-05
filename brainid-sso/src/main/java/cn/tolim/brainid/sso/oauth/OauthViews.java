package cn.tolim.brainid.sso.oauth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class OauthViews {

    private OauthViews() {
    }

    public record DeviceApproval(
            String userCode,
            String clientId,
            String clientName,
            List<String> scopes,
            String status) {
    }

    public record DeviceApprovalSubmit(
            @NotBlank @Size(max = 32) String userCode,
            boolean approve) {
    }

    public record CibaApproval(
            String authReqId,
            String clientId,
            String clientName,
            List<String> scopes,
            String bindingMessage,
            String status) {
    }

    public record CibaApprovalSubmit(
            @NotBlank @Size(max = 200) String authReqId,
            boolean approve) {
    }

    public record CibaPendingPage(
            List<CibaApproval> items,
            int page,
            int size,
            long total) {
    }
}