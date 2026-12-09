package cn.tolim.brainid.support.util;

import static org.apache.commons.compress.utils.CharsetNames.UTF_8;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import java.io.ByteArrayOutputStream;
import java.util.Base64;
import java.util.HashMap;

public class QrCodeUtils {
  public static String BASE64_URL = "data:image/png;base64,";

  public static String createQrCode(String str, int width, int height) {
    try {
      QRCodeWriter qrCodeWriter = new QRCodeWriter();
      HashMap<EncodeHintType, Object> hints = new HashMap<>(16);
      hints.put(EncodeHintType.CHARACTER_SET, UTF_8);
      BitMatrix bitMatrix = qrCodeWriter.encode(str, BarcodeFormat.QR_CODE, width, height, hints);
      ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
      MatrixToImageWriter.writeToStream(bitMatrix, "PNG", outputStream);
      Base64.Encoder encoder = Base64.getEncoder();
      String text = encoder.encodeToString(outputStream.toByteArray());
      return BASE64_URL + text;
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }
}
