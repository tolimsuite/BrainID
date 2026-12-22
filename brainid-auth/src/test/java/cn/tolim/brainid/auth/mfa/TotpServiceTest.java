package cn.tolim.brainid.auth.mfa;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.OptionalLong;
import org.apache.commons.codec.binary.Base32;
import org.junit.jupiter.api.Test;

class TotpServiceTest {

  private static final String RFC_SECRET = "12345678901234567890123456789012";
  private static final String BASE32_SECRET =
      new Base32().encodeAsString(RFC_SECRET.getBytes(StandardCharsets.US_ASCII)).replace("=", "");

  private final TotpService totpService = new TotpService();

  @Test
  void matchesRfc6238Sha256Vectors() {
    assertThat(totpService.verify(BASE32_SECRET, "119246", 59L / 30L))
        .isEqualTo(OptionalLong.of(1L));
    assertThat(totpService.verify(BASE32_SECRET, "084774", 1_111_111_109L / 30L))
        .isEqualTo(OptionalLong.of(1_111_111_109L / 30L));
    assertThat(totpService.verify(BASE32_SECRET, "819424", 1_234_567_890L / 30L))
        .isEqualTo(OptionalLong.of(1_234_567_890L / 30L));
  }

  @Test
  void rejectsCodesOutsideTheAllowedTimeWindowAndMalformedCodes() {
    assertThat(totpService.verify(BASE32_SECRET, "119246", 3L)).isEmpty();
    assertThat(totpService.verify(BASE32_SECRET, "11924a", 1L)).isEmpty();
    assertThat(totpService.verify(BASE32_SECRET, "1192467", 1L)).isEmpty();
    assertThat(totpService.verify(BASE32_SECRET, "", 1L)).isEmpty();
  }

  @Test
  void generatesBase32SecretsAndAnOtpAuthUriWithTheAlgorithmAndDigits() {
    String secret = totpService.generateSecret();

    assertThat(secret).matches("[A-Z2-7]{32}");
    assertThat(totpService.buildOtpAuthUri("alice", secret))
        .contains("otpauth://totp/BrainID%3Aalice")
        .contains("secret=" + secret)
        .contains("issuer=BrainID")
        .contains("algorithm=SHA256")
        .contains("digits=6")
        .contains("period=30");
  }
}
