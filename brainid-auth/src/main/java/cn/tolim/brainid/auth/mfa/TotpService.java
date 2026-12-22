package cn.tolim.brainid.auth.mfa;

import cn.tolim.brainid.support.crypto.CryptoFacade;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.OptionalLong;
import org.apache.commons.codec.binary.Base32;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

@Service
public class TotpService {

  private static final int SECRET_BYTES = 20;
  private static final int DIGITS = 6;
  private static final int PERIOD_SECONDS = 30;
  private static final String ISSUER = "BrainID";
  private static final int VERIFY_WINDOW = 1;

  public String generateSecret() {
    return new Base32().encodeAsString(CryptoFacade.randomBytes(SECRET_BYTES)).replace("=", "");
  }

  public String buildOtpAuthUri(String username, String secret) {
    String label = encode(ISSUER + ":" + username);
    return "otpauth://totp/"
        + label
        + "?secret="
        + encode(secret)
        + "&issuer="
        + encode(ISSUER)
        + "&algorithm=SHA256&digits="
        + DIGITS
        + "&period="
        + PERIOD_SECONDS;
  }

  public OptionalLong verify(String secret, String code, long currentStep) {
    if (StringUtils.isBlank(secret) || code == null || !code.matches("\\d{6}")) {
      return OptionalLong.empty();
    }
    byte[] key = new Base32().decode(secret);
    byte[] supplied = code.getBytes(StandardCharsets.US_ASCII);
    for (int offset = -VERIFY_WINDOW; offset <= VERIFY_WINDOW; offset++) {
      long step = currentStep + offset;
      if (step < 0) {
        continue;
      }
      byte[] expected = generateCode(key, step).getBytes(StandardCharsets.US_ASCII);
      if (CryptoFacade.constantTimeEquals(expected, supplied)) {
        return OptionalLong.of(step);
      }
    }
    return OptionalLong.empty();
  }

  public long currentStep(long epochSecond) {
    return epochSecond / PERIOD_SECONDS;
  }

  private String generateCode(byte[] key, long step) {
    byte[] counter = ByteBuffer.allocate(Long.BYTES).putLong(step).array();
    byte[] digest = CryptoFacade.hmacSha256(key, counter);
    int offset = digest[digest.length - 1] & 0x0f;
    int binary =
        ((digest[offset] & 0x7f) << 24)
            | ((digest[offset + 1] & 0xff) << 16)
            | ((digest[offset + 2] & 0xff) << 8)
            | (digest[offset + 3] & 0xff);
    return String.format(Locale.ROOT, "%0" + DIGITS + "d", binary % 1_000_000);
  }

  private String encode(String value) {
    return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
  }
}
