package cn.tolim.brainid.communal.captcha.image;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class CaptchaImageRendererTest {

    private static final int WIDTH = 320;
    private static final int HEIGHT = 160;
    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};

    private static CryptoFacade cryptoFacade;

    private final CaptchaImageRenderer renderer =
            new CaptchaImageRenderer(cryptoFacade.randomTokens(), WIDTH, HEIGHT);

    @BeforeAll
    static void createCryptoFacade() {
        cryptoFacade = CryptoFacade.create();
    }

    @AfterAll
    static void closeCryptoFacade() {
        cryptoFacade.close();
    }

    @Test
    void rendersSliderImagesAsPng() {
        SliderImages images = renderer.renderSlider(120);

        assertThat(images.backgroundPng()).startsWith(PNG_SIGNATURE).hasSizeGreaterThan(1000);
        assertThat(images.puzzlePng()).startsWith(PNG_SIGNATURE).hasSizeGreaterThan(500);
    }

    @Test
    void variesBackgroundAcrossRenders() {
        SliderImages first = renderer.renderSlider(120);
        SliderImages second = renderer.renderSlider(120);

        assertThat(first.backgroundPng()).isNotEqualTo(second.backgroundPng());
    }

    @Test
    void rejectsTargetOutsideBackground() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> renderer.renderSlider(-1))
                .withMessage("targetX must be between 0 and 260 but was -1");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> renderer.renderSlider(261))
                .withMessage("targetX must be between 0 and 260 but was 261");
    }

    @Test
    void rejectsDimensionsSmallerThanPuzzle() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CaptchaImageRenderer(cryptoFacade.randomTokens(), 59, HEIGHT))
                .withMessage("width must be at least 60 but was 59");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CaptchaImageRenderer(cryptoFacade.randomTokens(), WIDTH, 59))
                .withMessage("height must be at least 60 but was 59");
    }
}