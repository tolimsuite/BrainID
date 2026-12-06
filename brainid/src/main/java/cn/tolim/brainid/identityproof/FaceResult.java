package cn.tolim.brainid.identityproof;

public record FaceResult(boolean matched, double score, String subject, String message) {
}