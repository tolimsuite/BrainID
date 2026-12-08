package cn.tolim.brainid.authentication.mfa.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.List;

import cn.tolim.brainid.authentication.mfa.MfaPostgresTestSupport;
import org.apache.ibatis.exceptions.PersistenceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RecoveryCodeServiceIntegrationTest extends MfaPostgresTestSupport {

    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private RecoveryCodeService service;

    @BeforeEach
    void setUpService() {
        service = new RecoveryCodeService(recoveryCodes, crypto().randomTokens(), crypto().digests(), CLOCK);
    }

    @Test
    void generatesRequestedNumberOfDistinctCodes() {
        long accountId = createAccount("alice");

        List<String> codes = service.generate(accountId, 7);

        assertThat(codes).hasSize(7).doesNotHaveDuplicates();
        assertThat(codes).allSatisfy(code -> assertThat(code).matches("[A-Za-z0-9_-]{11}"));
        assertThat(service.remaining(accountId)).isEqualTo(7);
        assertThat(countRecoveryCodeRows()).isEqualTo(7);
    }

    @Test
    void generatesTenCodesByDefault() {
        long accountId = createAccount("alice");

        List<String> codes = service.generate(accountId);

        assertThat(codes).hasSize(10).doesNotHaveDuplicates();
        assertThat(service.remaining(accountId)).isEqualTo(10);
    }

    @Test
    void persistsOnlyHashesOfTheGeneratedCodes() {
        long accountId = createAccount("alice");

        List<String> codes = service.generate(accountId, 5);
        List<String> storedHashes = storedCodeHashes();

        assertThat(storedHashes).hasSize(5).doesNotContainAnyElementsOf(codes);
        assertThat(storedHashes).containsExactlyInAnyOrderElementsOf(
                codes.stream().map(crypto().digests()::sha256Hex).toList());
        assertThat(storedHashes).allSatisfy(hash -> assertThat(codes).noneMatch(hash::contains));
    }

    @Test
    void consumesACodeOnlyOnce() {
        long accountId = createAccount("alice");
        List<String> codes = service.generate(accountId, 5);

        assertThat(service.consume(accountId, codes.getFirst())).isTrue();
        assertThat(service.consume(accountId, codes.getFirst())).isFalse();

        assertThat(service.remaining(accountId)).isEqualTo(4);
        assertThat(usedAt(crypto().digests().sha256Hex(codes.getFirst()))).contains(NOW);
    }

    @Test
    void rejectsUnknownCodes() {
        long accountId = createAccount("alice");
        service.generate(accountId, 5);

        assertThat(service.consume(accountId, "unknown-recovery-code")).isFalse();
        assertThat(service.remaining(accountId)).isEqualTo(5);
    }

    @Test
    void rejectsNullAndBlankCodes() {
        long accountId = createAccount("alice");
        service.generate(accountId, 5);

        assertThat(service.consume(accountId, null)).isFalse();
        assertThat(service.consume(accountId, "   ")).isFalse();
        assertThat(service.remaining(accountId)).isEqualTo(5);
    }

    @Test
    void consumesCodesOnlyWithinTheOwningAccount() {
        long alice = createAccount("alice");
        long bob = createAccount("bob");
        List<String> codes = service.generate(alice, 5);

        assertThat(service.consume(bob, codes.getFirst())).isFalse();
        assertThat(service.remaining(alice)).isEqualTo(5);

        assertThat(service.consume(alice, codes.getFirst())).isTrue();
        assertThat(service.remaining(alice)).isEqualTo(4);
    }

    @Test
    void regeneratingRevokesEveryEarlierCode() {
        long accountId = createAccount("alice");
        List<String> earlier = service.generate(accountId, 5);

        List<String> current = service.generate(accountId, 6);

        assertThat(current).doesNotContainAnyElementsOf(earlier);
        assertThat(countRecoveryCodeRows()).isEqualTo(6);
        assertThat(service.remaining(accountId)).isEqualTo(6);
        assertThat(service.consume(accountId, earlier.getFirst())).isFalse();
        assertThat(service.consume(accountId, current.getFirst())).isTrue();
        assertThat(service.remaining(accountId)).isEqualTo(5);
    }

    @Test
    void remainingIsZeroForAnAccountWithoutCodes() {
        long accountId = createAccount("alice");

        assertThat(service.remaining(accountId)).isZero();
    }

    @Test
    void rejectsCountsOutsideTheSupportedRange() {
        long accountId = createAccount("alice");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.generate(accountId, 4))
                .withMessage("count must be between 5 and 20 but was 4");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.generate(accountId, 21))
                .withMessage("count must be between 5 and 20 but was 21");
        assertThat(countRecoveryCodeRows()).isZero();
    }

    @Test
    void acceptsBoundaryCounts() {
        long accountId = createAccount("alice");

        assertThat(service.generate(accountId, RecoveryCodeService.MIN_CODE_COUNT)).hasSize(5);
        assertThat(service.remaining(accountId)).isEqualTo(5);
        assertThat(service.generate(accountId, RecoveryCodeService.MAX_CODE_COUNT)).hasSize(20);
        assertThat(service.remaining(accountId)).isEqualTo(20);
    }

    @Test
    void rejectsNonPositiveAccountIds() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.generate(0, 5))
                .withMessage("accountId must be positive but was 0");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.consume(-1, "code"))
                .withMessage("accountId must be positive but was -1");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.remaining(0))
                .withMessage("accountId must be positive but was 0");
    }

    @Test
    void rejectsCodesForUnknownAccounts() {
        assertThatExceptionOfType(PersistenceException.class)
                .isThrownBy(() -> service.generate(999_999L, 5));
        assertThat(countRecoveryCodeRows()).isZero();
    }
}