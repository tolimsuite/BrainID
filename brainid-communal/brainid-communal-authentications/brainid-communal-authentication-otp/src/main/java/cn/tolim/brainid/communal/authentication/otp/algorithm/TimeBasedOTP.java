package cn.tolim.brainid.communal.authentication.otp.algorithm;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.lang.reflect.UndeclaredThrowableException;
import java.math.BigInteger;
import java.security.GeneralSecurityException;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.TimeZone;

public class TimeBasedOTP {
    private static final int[] DIGITS_POWER
            = {1, 10, 100, 1000, 10000, 100000, 1000000, 10000000, 100000000};

    static String seed64 = "";

    static String steps = "0";

    static String steps2 = "0";

    TimeBasedOTP() {

    }

    private static byte[] hmac_sha(String crypto, byte[] keyBytes, byte[] text) {
        try {
            Mac hmac;
            hmac = Mac.getInstance(crypto);
            SecretKeySpec macKey = new SecretKeySpec(keyBytes, "RAW");
            hmac.init(macKey);
            return hmac.doFinal(text);
        } catch (GeneralSecurityException gse) {
            throw new UndeclaredThrowableException(gse);
        }
    }

    private static byte[] hexStr2Bytes(String hex) {
        byte[] bArray = new BigInteger("10" + hex, 16).toByteArray();

        byte[] ret = new byte[bArray.length - 1];
        for (int i = 0; i < ret.length; i++) {
            ret[i] = bArray[i + 1];
        }
        return ret;
    }

    public static String genOTP(String key, String time, String returnDigits) {

        return generateOTP(key, time, returnDigits, "HmacSHA1");
    }

    public static String generateTOTPHmacSHA1(String key, String time, String returnDigits) {
        return generateOTP(key, time, returnDigits, "HmacSHA1");
    }

    public static String genOTPHmacSHA256(String key, String time, String returnDigits) {
        return generateOTP(key, time, returnDigits, "HmacSHA256");
    }

    public static String genOTPHmacSHA512(String key, String time, String returnDigits) {
        return generateOTP(key, time, returnDigits, "HmacSHA512");
    }

    public static void actualiseTime() {
        long T0 = 0;
        long X = 30;
        Date d = new Date();
        Long k = d.getTime() / 1000;

        long[] testTime = {d.getTime()};
        DateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        df.setTimeZone(TimeZone.getTimeZone("UTC"));

        for (int i = 0; i < testTime.length; i++) {
            long T = (k - T0) / X;
            long T2 = ((k - T0) / X) - 1;
            steps = Long.toHexString(T).toUpperCase();
            steps2 = Long.toHexString(T2).toUpperCase();
            while (steps.length() < 16) {
                steps = "0" + steps;
            }
        }
    }

    public static String generateOTP(String key, String time, String returnDigits, String crypto) {
        int codeDigits = Integer.decode(returnDigits).intValue();

        String result = null;

        while (time.length() < 16) {
            time = "0" + time;
        }
        byte[] msg = hexStr2Bytes(time);
        byte[] k = hexStr2Bytes(key);

        byte[] hash = hmac_sha(crypto, k, msg);

        int offset = hash[hash.length - 1] & 0xf;

        int binary = ((hash[offset] & 0x7f) << 24) | ((hash[offset + 1] & 0xff) << 16)
                | ((hash[offset + 2] & 0xff) << 8) | (hash[offset + 3] & 0xff);

        int otp = binary % DIGITS_POWER[codeDigits];

        result = Integer.toString(otp);
        while (result.length() < codeDigits) {
            result = "0" + result;
        }
        return result;
    }

}
