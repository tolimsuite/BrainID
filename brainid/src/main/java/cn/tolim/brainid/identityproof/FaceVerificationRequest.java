package cn.tolim.brainid.identityproof;

public record FaceVerificationRequest(String username, byte[] image) {
}