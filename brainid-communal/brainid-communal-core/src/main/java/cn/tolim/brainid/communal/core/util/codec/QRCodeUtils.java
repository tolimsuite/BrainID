package cn.tolim.brainid.communal.core.util.codec;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.common.BitMatrix;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.OutputStream;

public class QRCodeUtils {

    private static final Logger _logger = LoggerFactory.getLogger(QRCodeUtils.class);

    public static void write2File(String path, String rqCodeText, String format, int width, int height) {
        try {
            BitMatrix byteMatrix = genRQCode(rqCodeText, width, height);

            File file = new File(path);

            QRCode.writeToPath(byteMatrix, format, file);
        } catch (Exception e) {
            _logger.error("Failed to write QR code to file {}", path, e);
            throw new IllegalStateException("Failed to write QR code to file " + path, e);
        }
    }

    public static BufferedImage write2BufferedImage(String rqCodeText, String format, int width, int height) {
        try {
            BitMatrix byteMatrix = genRQCode(rqCodeText, width, height);

            return QRCode.toBufferedImage(byteMatrix);
        } catch (Exception e) {
            _logger.error("Failed to render QR code as a buffered image", e);
            throw new IllegalStateException("Failed to render QR code as a buffered image", e);
        }
    }

    public static void write2OutputStream(OutputStream stream, String rqCodeText, String format, int width, int height) {
        try {
            BitMatrix byteMatrix = genRQCode(rqCodeText, width, height);

            QRCode.writeToStream(byteMatrix, format, stream);
        } catch (Exception e) {
            _logger.error("Failed to write QR code to output stream", e);
            throw new IllegalStateException("Failed to write QR code to output stream", e);
        }
    }


    public static BitMatrix genRQCode(String rqCodeText, int width, int height) {
        if (width == 0) {
            width = 200;
        }
        if (height == 0) {
            height = 200;
        }
        try {
            return new MultiFormatWriter().encode(
                    rqCodeText,
                    BarcodeFormat.QR_CODE,
                    width,
                    height);
        } catch (Exception e) {
            _logger.error("Failed to generate QR code with size {}x{}", width, height, e);
            throw new IllegalArgumentException("Failed to generate QR code with size " + width + "x" + height, e);
        }
    }

}
