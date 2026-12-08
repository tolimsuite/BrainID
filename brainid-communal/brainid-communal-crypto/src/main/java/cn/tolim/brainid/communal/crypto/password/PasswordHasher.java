package cn.tolim.brainid.communal.crypto.password;

import java.util.Base64;
import java.util.Objects;

import cn.tolim.brainid.communal.crypto.comparison.ConstantTime;
import cn.tolim.brainid.communal.crypto.error.CryptoException;
import cn.tolim.spissatus4j.contract.api.CryptoService;
import cn.tolim.spissatus4j.contract.crypto.KdfParameters;
import cn.tolim.spissatus4j.contract.crypto.KdfRequest;
import cn.tolim.spissatus4j.contract.crypto.Salt;
import cn.tolim.spissatus4j.contract.policy.CallerContext;

public final class PasswordHasher {

    private static final String ALGORITHM = "argon2id";
    private static final int VERSION = 19;
    private static final int MEMORY_KIB = 65_536;
    private static final int ITERATIONS = 3;
    private static final int PARALLELISM = 1;
    private static final int OUTPUT_BYTES = 32;
    private static final int SALT_BYTES = 16;

    private final CryptoService cryptoService;
    private final ConstantTime constantTime;
    private final CallerContext caller;

    public PasswordHasher(CryptoService cryptoService, ConstantTime constantTime, CallerContext caller) {
        this.cryptoService = cryptoService;
        this.constantTime = constantTime;
        this.caller = caller;
    }

    public String hash(String password) {
        Objects.requireNonNull(password, "password must not be null");
        byte[] salt = cryptoService.randomBytes(SALT_BYTES);
        byte[] derived = derive(password, salt, MEMORY_KIB, ITERATIONS, PARALLELISM);
        return ALGORITHM
                + "$" + VERSION
                + "$" + MEMORY_KIB + ":" + ITERATIONS + ":" + PARALLELISM
                + "$" + Base64.getEncoder().withoutPadding().encodeToString(salt)
                + "$" + Base64.getEncoder().withoutPadding().encodeToString(derived);
    }

    public boolean matches(String password, String encoded) {
        Objects.requireNonNull(password, "password must not be null");
        if (encoded == null || encoded.isBlank()) {
            throw new IllegalArgumentException("encoded must not be blank");
        }
        ParsedPassword parsed = parse(encoded);
        if (parsed.version != VERSION) {
            throw malformed();
        }
        byte[] derived = derive(password, parsed.salt, parsed.memoryKib, parsed.iterations, parsed.parallelism);
        return constantTime.matches(derived, parsed.hash);
    }

    public boolean needsRehash(String encoded) {
        if (encoded == null || encoded.isBlank()) {
            throw new IllegalArgumentException("encoded must not be blank");
        }
        ParsedPassword parsed = parse(encoded);
        return parsed.version != VERSION
                || parsed.memoryKib < MEMORY_KIB
                || parsed.iterations < ITERATIONS;
    }

    private byte[] derive(String password, byte[] salt, int memoryKib, int iterations, int parallelism) {
        try {
            KdfParameters parameters = new KdfParameters.Argon2id(
                    memoryKib, iterations, parallelism, OUTPUT_BYTES, VERSION);
            KdfRequest request = KdfRequest.builder(parameters, caller)
                    .password(password.toCharArray())
                    .salt(Salt.of(salt))
                    .build();
            return cryptoService.deriveKey(request).key();
        } catch (RuntimeException e) {
            throw new CryptoException("cannot derive password hash", e);
        }
    }

    private static ParsedPassword parse(String encoded) {
        String[] parts = encoded.split("\\$", -1);
        if (parts.length != 5 || !ALGORITHM.equals(parts[0])) {
            throw malformed();
        }
        try {
            int version = Integer.parseInt(parts[1]);
            String[] parameters = parts[2].split(":", -1);
            if (version < 1 || parameters.length != 3) {
                throw malformed();
            }
            int memoryKib = Integer.parseInt(parameters[0]);
            int iterations = Integer.parseInt(parameters[1]);
            int parallelism = Integer.parseInt(parameters[2]);
            if (memoryKib < 1 || iterations < 1 || parallelism < 1) {
                throw malformed();
            }
            byte[] salt = Base64.getDecoder().decode(parts[3]);
            byte[] hash = Base64.getDecoder().decode(parts[4]);
            if (salt.length == 0 || hash.length == 0) {
                throw malformed();
            }
            return new ParsedPassword(version, memoryKib, iterations, parallelism, salt, hash);
        } catch (IllegalArgumentException e) {
            throw malformed();
        }
    }

    private static IllegalArgumentException malformed() {
        return new IllegalArgumentException("encoded password is malformed");
    }

    private record ParsedPassword(
            int version, int memoryKib, int iterations, int parallelism, byte[] salt, byte[] hash) {
    }
}