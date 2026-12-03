package cn.tolim.brainid.communal.authentication.captcha.text;

import com.google.code.kaptcha.text.WordRenderer;
import com.google.code.kaptcha.util.ConfigHelper;
import com.google.code.kaptcha.util.Configurable;

import java.awt.*;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.image.BufferedImage;
import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Random;

public class RandomColorWordRenderer extends Configurable implements WordRenderer {
    static final String[] COLOR_LIST = {
            "0, 0, 0",
            "0, 0, 128",
            "0, 0, 255",
            "0, 128, 0",
            "0, 128, 128",
            "0, 255, 0",
            "0, 255, 255",
            "75, 0, 130",
            "128, 0, 0",
            "128, 0, 128",
            "128, 128, 0",
            "135, 206, 235",
            "165, 42, 42",
            "210, 105, 30",
            "255, 0, 0",
            "255, 0, 255",
            "255, 69, 0",
            "255, 127, 80",
            "255, 165, 0",
            "255, 192, 203",
            "255, 215, 0",
            "255, 255, 0",
    };
    ConfigHelper configHelper = new ConfigHelper();
    Random random = new SecureRandom();

    @Override
    public BufferedImage renderWord(String word, int width, int height) {
        int fontSize = getConfig().getTextProducerFontSize();
        Font[] fonts = getConfig().getTextProducerFonts(fontSize);
        Color color = getConfig().getTextProducerFontColor();
        int charSpace = getConfig().getTextProducerCharSpace();
        BufferedImage image = new BufferedImage(width, height,
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2D = image.createGraphics();
        g2D.setColor(color);

        RenderingHints hints = new RenderingHints(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);
        hints.add(new RenderingHints(RenderingHints.KEY_RENDERING,
                RenderingHints.VALUE_RENDER_QUALITY));
        g2D.setRenderingHints(hints);

        FontRenderContext frc = g2D.getFontRenderContext();

        int startPosY = (height - fontSize) / 5 + fontSize;

        char[] wordChars = word.toCharArray();
        Font[] chosenFonts = new Font[wordChars.length];
        int[] charWidths = new int[wordChars.length];
        int widthNeeded = 0;
        for (int i = 0; i < wordChars.length; i++) {
            chosenFonts[i] = fonts[random.nextInt(fonts.length)];

            char[] charToDraw = new char[]{
                    wordChars[i]
            };
            GlyphVector gv = chosenFonts[i].createGlyphVector(frc, charToDraw);
            charWidths[i] = (int) gv.getVisualBounds().getWidth();
            if (i > 0) {
                widthNeeded = widthNeeded + 2;
            }
            widthNeeded = widthNeeded + charWidths[i];
        }

        HashMap<String, String> selectedColor = new HashMap<>();
        int startPosX = (width - widthNeeded) / 2;

        for (int i = 0; i < wordChars.length; i++) {
            String randomcolor = "";
            do {
                randomcolor = COLOR_LIST[random.nextInt(COLOR_LIST.length)].replace(" ", "");
            } while (selectedColor.containsKey(randomcolor));

            selectedColor.put(randomcolor, randomcolor);

            color = configHelper.getColor(randomcolor, randomcolor, Color.LIGHT_GRAY);
            g2D.setColor(color);

            g2D.setFont(chosenFonts[i]);

            char[] charToDraw = new char[]{
                    wordChars[i]
            };

            g2D.drawChars(charToDraw, 0, charToDraw.length, startPosX, startPosY);
            startPosX = startPosX + (int) charWidths[i] + charSpace;
        }

        return image;
    }
}
