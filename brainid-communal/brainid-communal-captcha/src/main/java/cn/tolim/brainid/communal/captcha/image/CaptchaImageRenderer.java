package cn.tolim.brainid.communal.captcha.image;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.util.Random;

import javax.imageio.ImageIO;

import cn.tolim.brainid.communal.crypto.random.RandomTokens;

public final class CaptchaImageRenderer {

    public static final int PUZZLE_SIZE = 60;

    private static final int SHAPE_COUNT = 12;
    private static final int LINE_COUNT = 6;
    private static final int PIXELS_PER_SPECKLE = 24;
    private static final int PUZZLE_BORDER_ALPHA = 110;

    private final RandomTokens randomTokens;
    private final int width;
    private final int height;

    public CaptchaImageRenderer(RandomTokens randomTokens, int width, int height) {
        if (width < PUZZLE_SIZE) {
            throw new IllegalArgumentException("width must be at least " + PUZZLE_SIZE + " but was " + width);
        }
        if (height < PUZZLE_SIZE) {
            throw new IllegalArgumentException("height must be at least " + PUZZLE_SIZE + " but was " + height);
        }
        this.randomTokens = randomTokens;
        this.width = width;
        this.height = height;
    }

    public SliderImages renderSlider(int targetX) {
        int maxTargetX = width - PUZZLE_SIZE;
        if (targetX < 0 || targetX > maxTargetX) {
            throw new IllegalArgumentException(
                    "targetX must be between 0 and " + maxTargetX + " but was " + targetX);
        }
        Random random = new Random(seed());
        BufferedImage background = drawBackground(random);
        BufferedImage puzzle = cutPuzzle(background, targetX, (height - PUZZLE_SIZE) / 2);
        return new SliderImages(encodePng(background), encodePng(puzzle));
    }

    // the crypto source seeds decorative noise while the slider position is chosen by the service
    private long seed() {
        return ByteBuffer.wrap(randomTokens.bytes(Long.BYTES)).getLong();
    }

    private BufferedImage drawBackground(Random random) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            float hue = random.nextFloat();
            graphics.setPaint(new GradientPaint(
                    0, 0, Color.getHSBColor(hue, 0.35f, 0.98f),
                    width, height, Color.getHSBColor((hue + 0.12f) % 1f, 0.55f, 0.72f)));
            graphics.fillRect(0, 0, width, height);
            drawShapes(graphics, random);
            drawSpeckles(graphics, random);
            drawLines(graphics, random);
        } finally {
            graphics.dispose();
        }
        return image;
    }

    private void drawShapes(Graphics2D graphics, Random random) {
        for (int index = 0; index < SHAPE_COUNT; index++) {
            int radius = 8 + random.nextInt(28);
            graphics.setColor(new Color(
                    random.nextInt(256), random.nextInt(256), random.nextInt(256), 40 + random.nextInt(50)));
            graphics.fillOval(
                    random.nextInt(width) - radius, random.nextInt(height) - radius, radius * 2, radius * 2);
        }
    }

    private void drawSpeckles(Graphics2D graphics, Random random) {
        int speckles = width * height / PIXELS_PER_SPECKLE;
        for (int index = 0; index < speckles; index++) {
            graphics.setColor(new Color(
                    random.nextInt(256), random.nextInt(256), random.nextInt(256), 60 + random.nextInt(80)));
            graphics.fillRect(random.nextInt(width), random.nextInt(height), 1, 1);
        }
    }

    private void drawLines(Graphics2D graphics, Random random) {
        for (int index = 0; index < LINE_COUNT; index++) {
            graphics.setStroke(new BasicStroke(1f + random.nextFloat()));
            graphics.setColor(new Color(255, 255, 255, 40 + random.nextInt(60)));
            graphics.drawLine(
                    random.nextInt(width), random.nextInt(height), random.nextInt(width), random.nextInt(height));
        }
    }

    private BufferedImage cutPuzzle(BufferedImage background, int targetX, int targetY) {
        Shape outline = puzzleShape();
        BufferedImage piece = new BufferedImage(PUZZLE_SIZE, PUZZLE_SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = piece.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setClip(outline);
            graphics.drawImage(
                    background,
                    0, 0, PUZZLE_SIZE, PUZZLE_SIZE,
                    targetX, targetY, targetX + PUZZLE_SIZE, targetY + PUZZLE_SIZE,
                    null);
            graphics.setClip(null);
            graphics.setStroke(new BasicStroke(2f));
            graphics.setColor(new Color(255, 255, 255, PUZZLE_BORDER_ALPHA));
            graphics.draw(outline);
        } finally {
            graphics.dispose();
        }
        return piece;
    }

    private static Shape puzzleShape() {
        Area shape = new Area(new RoundRectangle2D.Float(4, 8, 52, 48, 14, 14));
        shape.add(new Area(new Ellipse2D.Float(44, 16, 16, 16)));
        shape.subtract(new Area(new Ellipse2D.Float(16, 0, 16, 16)));
        return shape;
    }

    private static byte[] encodePng(BufferedImage image) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try {
            if (!ImageIO.write(image, "png", bytes)) {
                throw new IllegalStateException("no PNG image writer is available");
            }
        } catch (IOException e) {
            throw new UncheckedIOException("cannot encode captcha image as PNG", e);
        }
        return bytes.toByteArray();
    }
}