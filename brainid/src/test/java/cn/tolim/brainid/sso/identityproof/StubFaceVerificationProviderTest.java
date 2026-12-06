package cn.tolim.brainid.sso.identityproof;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class StubFaceVerificationProviderTest {

    private final StubFaceVerificationProvider provider = new StubFaceVerificationProvider();

    @Test
    void matchesWhenThePayloadSubjectEqualsTheUsername() {
        FaceResult result = provider.verify(new FaceVerificationRequest("alice",
                "alice".getBytes(StandardCharsets.UTF_8)));

        assertThat(result.matched()).isTrue();
        assertThat(result.score()).isEqualTo(1.0d);
        assertThat(result.subject()).isEqualTo("alice");
    }

    @Test
    void rejectsWhenThePayloadSubjectDiffersFromTheUsername() {
        FaceResult result = provider.verify(new FaceVerificationRequest("alice",
                "bob".getBytes(StandardCharsets.UTF_8)));

        assertThat(result.matched()).isFalse();
        assertThat(result.score()).isEqualTo(0.0d);
        assertThat(result.subject()).isEqualTo("bob");
        assertThat(result.message()).contains("did not match");
    }

    @Test
    void ignoresCaseAndSurroundingWhitespaceInTheSubject() {
        FaceResult result = provider.verify(new FaceVerificationRequest("Alice",
                "  ALICE ".getBytes(StandardCharsets.UTF_8)));

        assertThat(result.matched()).isTrue();
        assertThat(result.subject()).isEqualTo("ALICE");
    }
}