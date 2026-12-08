package cn.tolim.brainid.communal.captcha.image;

public record SliderImages(byte[] backgroundPng, byte[] puzzlePng) {

    public SliderImages {
        if (backgroundPng == null || backgroundPng.length == 0) {
            throw new IllegalArgumentException("backgroundPng must not be empty");
        }
        if (puzzlePng == null || puzzlePng.length == 0) {
            throw new IllegalArgumentException("puzzlePng must not be empty");
        }
    }
}