package cn.tolim.brainid.sso.identityproof;

public record FaceResult(boolean matched, double score, String subject, String message) {
}