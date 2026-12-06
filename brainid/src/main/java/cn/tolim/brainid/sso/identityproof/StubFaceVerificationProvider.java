package cn.tolim.brainid.sso.identityproof;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Component
@ConditionalOnProperty(name = "brainid.identity.stub", havingValue = "true")
public class StubFaceVerificationProvider implements FaceVerificationProvider {

    private static final String PROVIDER_NAME = "stub";
    private static final int SUBJECT_MAX_LENGTH = 64;
    private static final double MATCHED_SCORE = 1.0d;
    private static final double UNMATCHED_SCORE = 0.0d;

    @Override
    public String name() {
        return PROVIDER_NAME;
    }

    @Override
    public FaceResult verify(FaceVerificationRequest request) {
        String subject = subject(request.image());
        boolean matched = subject.equalsIgnoreCase(request.username());
        return new FaceResult(matched, matched ? MATCHED_SCORE : UNMATCHED_SCORE, subject,
                matched ? "The stub provider matched the face"
                        : "The stub provider did not match the face");
    }

    private static String subject(byte[] image) {
        // Treating the payload text as the detected subject keeps stub outcomes under caller control.
        String text = new String(image, StandardCharsets.UTF_8).trim();
        return text.length() > SUBJECT_MAX_LENGTH ? text.substring(0, SUBJECT_MAX_LENGTH) : text;
    }
}