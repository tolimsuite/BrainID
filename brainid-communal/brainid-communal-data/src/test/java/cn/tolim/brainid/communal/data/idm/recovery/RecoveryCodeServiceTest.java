package cn.tolim.brainid.communal.data.idm.recovery;

import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RecoveryCodeServiceTest {

    private static final String CROCKFORD_CODE = "[0-9ABCDEFGHJKMNPQRSTVWXYZ]{5}-"
            + "[0-9ABCDEFGHJKMNPQRSTVWXYZ]{5}";

    private final InMemoryRecoveryCodeRepository repository = new InMemoryRecoveryCodeRepository();
    private final RecoveryCodeService service =
            new RecoveryCodeService(repository, new PrefixPasswordEncoder());

    @Test
    void generatesTenDisplayedCodesAndStoresOnlyHashes() {
        List<String> codes = service.generate(user(), RecoveryCodeService.DEFAULT_CODE_COUNT);

        assertThat(codes).hasSize(RecoveryCodeService.DEFAULT_CODE_COUNT).doesNotHaveDuplicates();
        assertThat(codes).allMatch(code -> code.matches(CROCKFORD_CODE));
        assertThat(repository.storedHashes())
                .allMatch(hash -> hash.startsWith(PrefixPasswordEncoder.PREFIX))
                .noneMatch(codes::contains);
        assertThat(service.remaining("user-1")).isEqualTo(10);
    }

    @Test
    void consumesEachCodeOnlyOnce() {
        List<String> codes = service.generate(user(), RecoveryCodeService.DEFAULT_CODE_COUNT);

        assertThat(service.verifyAndConsume(user(), codes.get(0))).isTrue();
        assertThat(service.verifyAndConsume(user(), codes.get(0))).isFalse();
        assertThat(service.remaining("user-1")).isEqualTo(9);
        assertThat(service.verifyAndConsume(user(), codes.get(1))).isTrue();
        assertThat(service.remaining("user-1")).isEqualTo(8);
    }

    @Test
    void matchesCodeAfterCaseAndHyphenNormalization() {
        List<String> codes = service.generate(user(), RecoveryCodeService.DEFAULT_CODE_COUNT);
        String displayed = codes.get(3);
        String untidy = " " + displayed.toLowerCase(Locale.ROOT).replace("-", " ") + " ";

        assertThat(service.verifyAndConsume(user(), untidy)).isTrue();
    }

    @Test
    void generatingANewBatchInvalidatesPreviousCodes() {
        List<String> previous = service.generate(user(), RecoveryCodeService.DEFAULT_CODE_COUNT);
        List<String> current = service.generate(user(), RecoveryCodeService.DEFAULT_CODE_COUNT);

        assertThat(service.remaining("user-1")).isEqualTo(10);
        assertThat(service.verifyAndConsume(user(), previous.get(0))).isFalse();
        assertThat(service.verifyAndConsume(user(), current.get(0))).isTrue();
    }

    @Test
    void revokingAllRemovesEveryCode() {
        List<String> codes = service.generate(user(), RecoveryCodeService.DEFAULT_CODE_COUNT);
        service.verifyAndConsume(user(), codes.get(0));

        service.revokeAll(user());

        assertThat(service.remaining("user-1")).isZero();
        assertThat(repository.size()).isZero();
        assertThat(service.verifyAndConsume(user(), codes.get(1))).isFalse();
    }

    @Test
    void verifyingWithoutStoredCodesFails() {
        assertThat(service.verifyAndConsume(user(), "ABCDE-FGHJK")).isFalse();
        assertThat(service.verifyAndConsume(user(), "")).isFalse();
    }

    @Test
    void rejectsNonPositiveCount() {
        assertThatThrownBy(() -> service.generate(user(), 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("0");
    }

    private static UserInfo user() {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        user.setInstId("inst-1");
        return user;
    }

    private static final class PrefixPasswordEncoder implements PasswordEncoder {

        private static final String PREFIX = "{hash}";

        @Override
        public String encode(CharSequence rawPassword) {
            return PREFIX + rawPassword;
        }

        @Override
        public boolean matches(CharSequence rawPassword, String encodedPassword) {
            return encodedPassword.equals(PREFIX + rawPassword);
        }
    }

    private static final class InMemoryRecoveryCodeRepository implements RecoveryCodeRepository {

        private final Map<String, Row> rows = new LinkedHashMap<>();

        @Override
        public void insert(String id, String instId, String userId, String codeHash, String batch) {
            rows.put(id, new Row(userId, codeHash));
        }

        @Override
        public int deleteUnused(String userId) {
            List<String> unused = rows.entrySet().stream()
                    .filter(entry -> entry.getValue().userId.equals(userId))
                    .filter(entry -> !entry.getValue().used)
                    .map(Map.Entry::getKey)
                    .toList();
            unused.forEach(rows::remove);
            return unused.size();
        }

        @Override
        public int deleteAll(String userId) {
            List<String> matching = rows.entrySet().stream()
                    .filter(entry -> entry.getValue().userId.equals(userId))
                    .map(Map.Entry::getKey)
                    .toList();
            matching.forEach(rows::remove);
            return matching.size();
        }

        @Override
        public List<RecoveryCodeEntry> findUnused(String userId) {
            List<RecoveryCodeEntry> entries = new ArrayList<>();
            rows.forEach((id, row) -> {
                if (row.userId.equals(userId) && !row.used) {
                    entries.add(new RecoveryCodeEntry(id, row.codeHash));
                }
            });
            return entries;
        }

        @Override
        public int countUnused(String userId) {
            return (int) rows.values().stream()
                    .filter(row -> row.userId.equals(userId))
                    .filter(row -> !row.used)
                    .count();
        }

        @Override
        public boolean markUsed(String id) {
            Row row = rows.get(id);
            if (row == null || row.used) {
                return false;
            }
            row.used = true;
            return true;
        }

        List<String> storedHashes() {
            return rows.values().stream().map(row -> row.codeHash).toList();
        }

        int size() {
            return rows.size();
        }

        private static final class Row {

            private final String userId;
            private final String codeHash;
            private boolean used;

            private Row(String userId, String codeHash) {
                this.userId = userId;
                this.codeHash = codeHash;
            }
        }
    }
}