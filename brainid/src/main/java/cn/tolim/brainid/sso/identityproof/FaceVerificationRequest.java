package cn.tolim.brainid.sso.identityproof;

public record FaceVerificationRequest(String username, byte[] image) {
}