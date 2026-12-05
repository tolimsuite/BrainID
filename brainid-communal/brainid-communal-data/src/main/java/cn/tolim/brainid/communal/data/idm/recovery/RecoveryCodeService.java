package cn.tolim.brainid.communal.data.idm.recovery;

import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class RecoveryCodeService {

    public static final int DEFAULT_CODE_COUNT = 10;

    // Crockford base32 avoids the ambiguous characters I, L, O and U in printed codes.
    private static final char[] ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ".toCharArray();
    private static final int CODE_LENGTH = 10;
    private static final int GROUP_LENGTH = 5;

    private final RecoveryCodeRepository recoveryCodeRepository;
    private final PasswordEncoder passwordEncoder;

    public RecoveryCodeService(RecoveryCodeRepository recoveryCodeRepository,
                               @Qualifier("passwordEncoder") PasswordEncoder passwordEncoder) {
        this.recoveryCodeRepository = recoveryCodeRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public List<String> generate(UserInfo userInfo, int count) {
        if (count < 1) {
            throw new IllegalArgumentException(
                    "Recovery code count must be at least one, received " + count);
        }
        String batch = WebContext.genId();
        recoveryCodeRepository.deleteUnused(userInfo.getId());
        List<String> codes = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            String code = randomCode();
            recoveryCodeRepository.insert(WebContext.genId(), userInfo.getInstId(),
                    userInfo.getId(), passwordEncoder.encode(normalize(code)), batch);
            codes.add(code);
        }
        return List.copyOf(codes);
    }

    public boolean verifyAndConsume(UserInfo userInfo, String code) {
        String normalized = normalize(code);
        if (normalized.isEmpty()) {
            return false;
        }
        for (RecoveryCodeEntry entry : recoveryCodeRepository.findUnused(userInfo.getId())) {
            if (passwordEncoder.matches(normalized, entry.codeHash())) {
                return recoveryCodeRepository.markUsed(entry.id());
            }
        }
        return false;
    }

    public int remaining(String userId) {
        return recoveryCodeRepository.countUnused(userId);
    }

    @Transactional
    public void revokeAll(UserInfo userInfo) {
        recoveryCodeRepository.deleteAll(userInfo.getId());
    }

    private String randomCode() {
        StringBuilder code = new StringBuilder(CODE_LENGTH + 1);
        for (int index = 0; index < CODE_LENGTH; index++) {
            if (index == GROUP_LENGTH) {
                code.append('-');
            }
            code.append(ALPHABET[CryptoFacade.randomInt(ALPHABET.length)]);
        }
        return code.toString();
    }

    private String normalize(String code) {
        if (code == null) {
            return "";
        }
        StringBuilder normalized = new StringBuilder(CODE_LENGTH);
        for (char character : code.toCharArray()) {
            if (character == '-' || Character.isWhitespace(character)) {
                continue;
            }
            normalized.append(Character.toUpperCase(character));
        }
        return normalized.toString();
    }
}