package cn.tolim.brainid.communal.captcha.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import org.junit.jupiter.api.Test;

class CaptchaChallengeTest {

    private static final String BACKGROUND_IMAGE = "YmFja2dyb3VuZA==";
    private static final String PUZZLE_IMAGE = "cHV6emxl";

    @Test
    void keepsArithmeticChallengeWithQuestionOnly() {
        CaptchaChallenge challenge =
                new CaptchaChallenge("challenge-1", CaptchaType.ARITHMETIC, "3 + 5 = ?", null, null);

        assertThat(challenge.question()).isEqualTo("3 + 5 = ?");
        assertThat(challenge.backgroundImageBase64()).isNull();
        assertThat(challenge.puzzleImageBase64()).isNull();
    }

    @Test
    void keepsSliderChallengeWithImagesOnly() {
        CaptchaChallenge challenge = new CaptchaChallenge(
                "challenge-1", CaptchaType.SLIDER, null, BACKGROUND_IMAGE, PUZZLE_IMAGE);

        assertThat(challenge.question()).isNull();
        assertThat(challenge.backgroundImageBase64()).isEqualTo(BACKGROUND_IMAGE);
        assertThat(challenge.puzzleImageBase64()).isEqualTo(PUZZLE_IMAGE);
    }

    @Test
    void rejectsBlankId() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CaptchaChallenge(" ", CaptchaType.ARITHMETIC, "3 + 5 = ?", null, null))
                .withMessage("id must not be blank");
    }

    @Test
    void rejectsMissingType() {
        assertThatNullPointerException()
                .isThrownBy(() -> new CaptchaChallenge("challenge-1", null, "3 + 5 = ?", null, null))
                .withMessage("type must not be null");
    }

    @Test
    void rejectsArithmeticChallengeWithoutQuestion() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CaptchaChallenge("challenge-1", CaptchaType.ARITHMETIC, " ", null, null))
                .withMessage("question must not be blank for ARITHMETIC");
    }

    @Test
    void rejectsArithmeticChallengeWithImages() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CaptchaChallenge(
                        "challenge-1", CaptchaType.ARITHMETIC, "3 + 5 = ?", BACKGROUND_IMAGE, null))
                .withMessage("image fields must be null for ARITHMETIC");
    }

    @Test
    void rejectsSliderChallengeWithQuestion() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CaptchaChallenge(
                        "challenge-1", CaptchaType.SLIDER, "3 + 5 = ?", BACKGROUND_IMAGE, PUZZLE_IMAGE))
                .withMessage("question must be null for SLIDER");
    }

    @Test
    void rejectsSliderChallengeWithoutImages() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CaptchaChallenge("challenge-1", CaptchaType.SLIDER, null, null, PUZZLE_IMAGE))
                .withMessage("backgroundImageBase64 must not be blank for SLIDER");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CaptchaChallenge(
                        "challenge-1", CaptchaType.SLIDER, null, BACKGROUND_IMAGE, " "))
                .withMessage("puzzleImageBase64 must not be blank for SLIDER");
    }
}