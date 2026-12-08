package cn.tolim.brainid.communal.crypto.totp;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import cn.tolim.brainid.communal.crypto.comparison.ConstantTime;
import cn.tolim.brainid.communal.crypto.error.CryptoException;
import cn.tolim.brainid.communal.crypto.random.RandomTokens;
import cn.tolim.brainid.communal.crypto.signature.HmacSignatures;
import cn.tolim.spissatus4j.contract.algorithm.AlgorithmId;
import cn.tolim.spissatus4j.contract.algorithm.KeyUsage;
import cn.tolim.spissatus4j.contract.key.ImportFormat;
import cn.tolim.spissatus4j.contract.key.KeyDescriptor;
import cn.tolim.spissatus4j.contract.key.KeyId;
import cn.tolim.spissatus4j.contract.key.KeyImportRequest;
import cn.tolim.spissatus4j.contract.key.KeyManager;
import cn.tolim.spissatus4j.contract.key.KeyType;
import cn.tolim.spissatus4j.contract.key.KeyVersion;
import cn.tolim.spissatus4j.contract.policy.CallerContext;

public final class Totp {

    private static final int SECRET_BYTES = 32;
    private static final int MIN_SECRET_BYTES = 16;
    private static final int MAX_SECRET_BYTES = 64;
    private static final int DIGITS = 6;
    private static final int PERIOD_SECONDS = 30;
    private static final int MAX_WINDOW = 10;
    private static final String ALGORITHM = "SHA256";
    private static final char[] BASE32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567".toCharArray();

    private final HmacSignatures hmacSignatures;
    private final KeyManager keyManager;
    private final RandomTokens randomTokens;
    private final ConstantTime constantTime;
    private final CallerContext caller;

    public Totp(
            HmacSignatures hmacSignatures,
            KeyManager keyManager,
            RandomTokens randomTokens,
            ConstantTime constantTime,
            CallerContext caller) {
        this.hmacSignatures = hmacSignatures;
        this.keyManager = keyManager;
        this.randomTokens = randomTokens;
        this.constantTime = constantTime;
        this.caller = caller;
    }

    public TotpEnrollment createEnrollment() {
        return importSecret(randomTokens.bytes(SECRET_BYTES));
    }

    public TotpEnrollment importSecret(byte[] secret) {
        Objects.requireNonNull(secret, "secret must not be null");
        if (secret.length < MIN_SECRET_BYTES || secret.length > MAX_SECRET_BYTES) {
            throw new IllegalArgumentException(
                    "secret must contain between " + MIN_SECRET_BYTES + " and "
                            + MAX_SECRET_BYTES + " bytes");
        }
        byte[] copy = secret.clone();
        String keyId = "totp-" + randomTokens.hex(16);
        try {
            KeyId id = KeyId.of(keyId);
            keyManager.importKey(KeyImportRequest.builder(
                            id,
                            ImportFormat.RAW,
                            copy,
                            KeyType.HMAC,
                            AlgorithmId.HMAC_SHA256,
                            Set.of(KeyUsage.MAC))
                    .build(), caller);
            keyManager.activate(id, KeyVersion.first(), caller);
            return new TotpEnrollment(
                    keyId, base32(copy), ALGORITHM, DIGITS, PERIOD_SECONDS);
        } catch (RuntimeException e) {
            throw new CryptoException("cannot import totp secret", e);
        } finally {
            Arrays.fill(copy, (byte) 0);
        }
    }

    public String generate(String keyId, Instant time) {
        Objects.requireNonNull(time, "time must not be null");
        long counter = counter(time);
        byte[] hash = hmacSignatures.sign(keyId, counterBytes(counter));
        return code(hash);
    }

    public boolean verify(String keyId, String code, Instant time, int window) {
        Objects.requireNonNull(time, "time must not be null");
        if (window < 0 || window > MAX_WINDOW) {
            throw new IllegalArgumentException("window must be between 0 and " + MAX_WINDOW);
        }
        if (!hasCodeShape(code)) {
            return false;
        }
        long counter = counter(time);
        boolean matched = false;
        for (int offset = -window; offset <= window; offset++) {
            long candidate = counter + offset;
            if (candidate < 0) {
                continue;
            }
            String expected = code(hmacSignatures.sign(keyId, counterBytes(candidate)));
            matched |= constantTime.matches(expected, code);
        }
        return matched;
    }

    public void destroyKey(String keyId) {
        if (keyId == null || keyId.isBlank()) {
            throw new IllegalArgumentException("keyId must not be blank");
        }
        KeyId id = KeyId.of(keyId);
        try {
            List<KeyDescriptor> versions = keyManager.versions(id, caller);
            for (KeyDescriptor version : versions) {
                keyManager.destroy(id, version.version(), caller);
            }
        } catch (RuntimeException e) {
            throw new CryptoException("cannot destroy totp key " + keyId, e);
        }
    }

    private static long counter(Instant time) {
        long seconds = time.getEpochSecond();
        if (seconds < 0) {
            throw new IllegalArgumentException("time must not be before the epoch: " + time);
        }
        return seconds / PERIOD_SECONDS;
    }

    private static byte[] counterBytes(long counter) {
        byte[] bytes = new byte[Long.BYTES];
        for (int index = bytes.length - 1; index >= 0; index--) {
            bytes[index] = (byte) (counter & 0xFF);
            counter >>>= 8;
        }
        return bytes;
    }

    private static String code(byte[] hash) {
        int offset = hash[hash.length - 1] & 0x0F;
        int binary = ((hash[offset] & 0x7F) << 24)
                | ((hash[offset + 1] & 0xFF) << 16)
                | ((hash[offset + 2] & 0xFF) << 8)
                | (hash[offset + 3] & 0xFF);
        int value = binary % 1_000_000;
        return String.format("%06d", value);
    }

    private static boolean hasCodeShape(String code) {
        if (code == null || code.length() != DIGITS) {
            return false;
        }
        for (int index = 0; index < code.length(); index++) {
            char character = code.charAt(index);
            if (character < '0' || character > '9') {
                return false;
            }
        }
        return true;
    }

    private static String base32(byte[] data) {
        StringBuilder encoded = new StringBuilder((data.length * 8 + 4) / 5);
        int buffer = 0;
        int bitsLeft = 0;
        for (byte value : data) {
            buffer = (buffer << 8) | (value & 0xFF);
            bitsLeft += 8;
            while (bitsLeft >= 5) {
                encoded.append(BASE32[(buffer >> (bitsLeft - 5)) & 0x1F]);
                bitsLeft -= 5;
            }
        }
        if (bitsLeft > 0) {
            encoded.append(BASE32[(buffer << (5 - bitsLeft)) & 0x1F]);
        }
        return encoded.toString();
    }
}