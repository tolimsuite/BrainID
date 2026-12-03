package cn.tolim.brainid.communal.crypto.codec;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;

public final class Base64Utils {

    private static final byte[] CRLF = {'\r', '\n'};

    public static byte[] encode(byte[] source, boolean lineSep) {
        if (source == null) {
            throw new IllegalArgumentException("Byte array must not be null");
        }
        return lineSep
                ? Base64.getMimeEncoder(76, CRLF).encode(source)
                : Base64.getEncoder().encode(source);
    }

    public static byte[] encodeUrlSafe(byte[] source, boolean lineSep) {
        if (source == null) {
            throw new IllegalArgumentException("Byte array must not be null");
        }
        byte[] encoded = Base64.getUrlEncoder().withoutPadding().encode(source);
        if (!lineSep) {
            return encoded;
        }
        int lineBreaks = (encoded.length - 1) / 76;
        byte[] result = new byte[encoded.length + lineBreaks * 2];
        int sourceIndex = 0;
        int targetIndex = 0;
        while (sourceIndex < encoded.length) {
            int chunk = Math.min(76, encoded.length - sourceIndex);
            System.arraycopy(encoded, sourceIndex, result, targetIndex, chunk);
            sourceIndex += chunk;
            targetIndex += chunk;
            if (sourceIndex < encoded.length) {
                result[targetIndex++] = '\r';
                result[targetIndex++] = '\n';
            }
        }
        return result;
    }

    public static String encode(byte[] source) {
        return encode(source, false, StandardCharsets.UTF_8);
    }

    public static String encode(byte[] source, java.nio.charset.Charset charset) {
        if (charset == null) {
            throw new IllegalArgumentException("Charset must not be null");
        }
        return new String(encode(source, false), charset);
    }

    public static String encodeUrlSafe(byte[] source) {
        return new String(encodeUrlSafe(source, false), StandardCharsets.UTF_8);
    }

    public static String encodeUrlSafe(CharSequence source) {
        if (source == null) {
            throw new IllegalArgumentException("Text must not be null");
        }
        return encodeUrlSafe(source.toString().getBytes(StandardCharsets.UTF_8), false,
                StandardCharsets.UTF_8);
    }

    public static String encodeUrlSafe(CharSequence source, java.nio.charset.Charset charset) {
        if (source == null) {
            throw new IllegalArgumentException("Text must not be null");
        }
        if (charset == null) {
            throw new IllegalArgumentException("Charset must not be null");
        }
        return encodeUrlSafe(source.toString().getBytes(charset), false, StandardCharsets.UTF_8);
    }

    private static String encode(byte[] source, boolean lineSep, java.nio.charset.Charset charset) {
        return new String(encode(source, lineSep), charset);
    }

    private static String encodeUrlSafe(byte[] source, boolean lineSep,
                                        java.nio.charset.Charset charset) {
        return new String(encodeUrlSafe(source, lineSep), charset);
    }

    public static String encodeBase64(byte[] simple) {
        if (simple == null) {
            throw new IllegalArgumentException("Byte array must not be null");
        }
        return Base64.getEncoder().encodeToString(simple);
    }

    public static byte[] decoderBase64(String cipher) {
        if (cipher == null) {
            throw new IllegalArgumentException("Base64 text must not be null");
        }
        return Base64.getMimeDecoder().decode(cipher);
    }

    public static String encode(String simple) {
        if (simple == null) {
            throw new IllegalArgumentException("Text must not be null");
        }
        return encodeBase64(simple.getBytes(StandardCharsets.UTF_8));
    }

    public static String encoder(byte[] simple) {
        return encodeBase64(simple);
    }

    public static String decode(String cipher) {
        return new String(decoderBase64(cipher), StandardCharsets.UTF_8);
    }

    public static byte[] decoder(String cipher) {
        return decoderBase64(cipher);
    }

    public static String encodeImage(BufferedImage bufferedImage) {
        if (bufferedImage == null) {
            throw new IllegalArgumentException("Image must not be null");
        }
        try (ByteArrayOutputStream stream = new ByteArrayOutputStream()) {
            ImageIO.write(bufferedImage, "png", stream);
            return "data:image/png;base64,"
                    + Base64.getEncoder().encodeToString(stream.toByteArray());
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to encode image as PNG", e);
        }
    }

    public static String encodeImage(byte[] byteImage) {
        if (byteImage == null) {
            throw new IllegalArgumentException("Image bytes must not be null");
        }
        return "data:image/png;base64," + Base64.getEncoder().encodeToString(byteImage);
    }

    public static String fileToBase64(String fileName) throws Exception {
        if (fileName == null || fileName.isBlank()) {
            throw new IllegalArgumentException("File name must not be blank");
        }
        return encodeBase64(Files.readAllBytes(Path.of(fileName)));
    }

    public static void decodeBase64ToFile(String base64Code, String targetPath) throws Exception {
        if (targetPath == null || targetPath.isBlank()) {
            throw new IllegalArgumentException("Target path must not be blank");
        }
        Files.write(Path.of(targetPath), decoderBase64(base64Code));
    }

    public static void base64ToFile(String base64Code, String targetPath) throws Exception {
        if (base64Code == null) {
            throw new IllegalArgumentException("Base64 text must not be null");
        }
        if (targetPath == null || targetPath.isBlank()) {
            throw new IllegalArgumentException("Target path must not be blank");
        }
        Files.writeString(Path.of(targetPath), base64Code, StandardCharsets.UTF_8);
    }

    public static String base64UrlEncode(byte[] simple) {
        if (simple == null) {
            throw new IllegalArgumentException("Byte array must not be null");
        }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(simple);
    }

    public static byte[] base64UrlDecode(String cipher) {
        if (cipher == null) {
            throw new IllegalArgumentException("Base64url text must not be null");
        }
        return Base64.getUrlDecoder().decode(cipher);
    }
}
