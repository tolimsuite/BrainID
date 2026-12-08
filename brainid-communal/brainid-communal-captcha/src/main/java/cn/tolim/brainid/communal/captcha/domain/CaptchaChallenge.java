package cn.tolim.brainid.communal.captcha.domain;

import java.util.Objects;

public record CaptchaChallenge(
        String id,
        CaptchaType type,
        String question,
        String backgroundImageBase64,
        String puzzleImageBase64) {

    public CaptchaChallenge {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("id must not be blank");
        }
        Objects.requireNonNull(type, "type must not be null");
        switch (type) {
            case ARITHMETIC -> requireArithmetic(question, backgroundImageBase64, puzzleImageBase64);
            case SLIDER -> requireSlider(question, backgroundImageBase64, puzzleImageBase64);
        }
    }

    private static void requireArithmetic(String question, String background, String puzzle) {
        if (question == null || question.isBlank()) {
            throw new IllegalArgumentException("question must not be blank for ARITHMETIC");
        }
        if (background != null || puzzle != null) {
            throw new IllegalArgumentException("image fields must be null for ARITHMETIC");
        }
    }

    private static void requireSlider(String question, String background, String puzzle) {
        if (question != null) {
            throw new IllegalArgumentException("question must be null for SLIDER");
        }
        if (background == null || background.isBlank()) {
            throw new IllegalArgumentException("backgroundImageBase64 must not be blank for SLIDER");
        }
        if (puzzle == null || puzzle.isBlank()) {
            throw new IllegalArgumentException("puzzleImageBase64 must not be blank for SLIDER");
        }
    }
}