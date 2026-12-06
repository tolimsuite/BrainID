package cn.tolim.brainid.sso.identityproof;

import cn.tolim.brainid.communal.data.identityverification.IdentityVerificationStatus;

public record IdvResult(
        IdentityVerificationStatus status,
        String reference,
        Double score,
        String message) {
}