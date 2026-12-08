package cn.tolim.brainid.communal.captcha.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "brainid.captcha")
public record CaptchaProperties(
        @DefaultValue("2m") Duration ttl,
        @DefaultValue Arithmetic arithmetic,
        @DefaultValue Slider slider,
        @DefaultValue Image image) {

    public CaptchaProperties {
        if (ttl == null || ttl.isZero() || ttl.isNegative() || ttl.toMillis() < 1) {
            throw new IllegalArgumentException(
                    "brainid.captcha.ttl must be at least 1 millisecond but was " + ttl);
        }
    }

    public record Arithmetic(@DefaultValue("true") boolean enabled) {
    }

    public record Slider(@DefaultValue("true") boolean enabled, @DefaultValue("4") int tolerance) {

        public static final int MIN_TOLERANCE = 1;
        public static final int MAX_TOLERANCE = 10;

        public Slider {
            if (tolerance < MIN_TOLERANCE || tolerance > MAX_TOLERANCE) {
                throw new IllegalArgumentException("brainid.captcha.slider.tolerance must be between "
                        + MIN_TOLERANCE + " and " + MAX_TOLERANCE + " but was " + tolerance);
            }
        }
    }

    public record Image(@DefaultValue("320") int width, @DefaultValue("160") int height) {

        public static final int MIN_WIDTH = 160;
        public static final int MAX_WIDTH = 1024;
        public static final int MIN_HEIGHT = 80;
        public static final int MAX_HEIGHT = 512;

        public Image {
            if (width < MIN_WIDTH || width > MAX_WIDTH) {
                throw new IllegalArgumentException("brainid.captcha.image.width must be between "
                        + MIN_WIDTH + " and " + MAX_WIDTH + " but was " + width);
            }
            if (height < MIN_HEIGHT || height > MAX_HEIGHT) {
                throw new IllegalArgumentException("brainid.captcha.image.height must be between "
                        + MIN_HEIGHT + " and " + MAX_HEIGHT + " but was " + height);
            }
        }
    }
}