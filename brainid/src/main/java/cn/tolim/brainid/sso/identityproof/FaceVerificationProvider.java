package cn.tolim.brainid.sso.identityproof;

public interface FaceVerificationProvider {

    int MAX_IMAGE_BYTES = 2 * 1024 * 1024;
    int MAX_IMAGE_BASE64_LENGTH = ((MAX_IMAGE_BYTES + 2) / 3) * 4;

    String name();

    FaceResult verify(FaceVerificationRequest request);
}