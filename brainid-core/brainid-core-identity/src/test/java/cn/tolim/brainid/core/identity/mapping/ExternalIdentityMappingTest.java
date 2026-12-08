package cn.tolim.brainid.core.identity.mapping;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.UnauthorizedException;
import cn.tolim.brainid.core.identity.account.LocalAccountDirectory;
import cn.tolim.brainid.core.identity.account.LocalAccountRef;
import cn.tolim.brainid.core.identity.error.IdentityCoreErrorCodes;
import cn.tolim.brainid.core.identity.external.ExternalIdentity;
import org.junit.jupiter.api.Test;

class ExternalIdentityMappingTest {

    private static final ExternalIdentity FEISHU_1 = new ExternalIdentity("feishu", "ou_1");

    private final InMemoryDirectory directory = new InMemoryDirectory();
    private final ExternalIdentityMapping mapping = new ExternalIdentityMapping(directory);

    @Test
    void reportsUnlinkedIdentity() {
        assertThat(mapping.findLinked(FEISHU_1)).isEmpty();
    }

    @Test
    void linksExistingAccountToExternalIdentity() {
        LocalAccountRef account = directory.addAccount("admin", "Admin");

        LocalAccountRef linked = mapping.link(account.id(), FEISHU_1);

        assertThat(linked).isEqualTo(account);
        assertThat(mapping.findLinked(FEISHU_1)).contains(account);
    }

    @Test
    void rejectsLinkingMissingAccount() {
        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> mapping.link(999L, FEISHU_1))
                .satisfies(exception -> assertThat(exception.getCode()).isEqualTo("ACCOUNT_NOT_FOUND"));
    }

    @Test
    void returnsLinkedAccountForAuthentication() {
        LocalAccountRef account = directory.addAccount("admin", "Admin");
        mapping.link(account.id(), FEISHU_1);

        assertThat(mapping.requireLinked(FEISHU_1)).isEqualTo(account);
    }

    @Test
    void rejectsUnlinkedIdentityForAuthentication() {
        assertThatExceptionOfType(UnauthorizedException.class)
                .isThrownBy(() -> mapping.requireLinked(FEISHU_1))
                .satisfies(exception -> {
                    assertThat(exception.getCode()).isEqualTo(IdentityCoreErrorCodes.EXTERNAL_IDENTITY_NOT_LINKED);
                    assertThat(exception.getMessage()).isEqualTo("external identity is not linked");
                });
    }

    @Test
    void propagatesBindingConflict() {
        LocalAccountRef first = directory.addAccount("first", "First");
        LocalAccountRef second = directory.addAccount("second", "Second");
        mapping.link(first.id(), FEISHU_1);

        assertThatExceptionOfType(ConflictException.class)
                .isThrownBy(() -> mapping.link(second.id(), FEISHU_1))
                .satisfies(exception -> assertThat(exception.getCode()).isEqualTo("EXTERNAL_IDENTITY_TAKEN"));
    }

    @Test
    void rejectsNullIdentity() {
        assertThatNullPointerException()
                .isThrownBy(() -> mapping.findLinked(null))
                .withMessage("identity must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> mapping.requireLinked(null))
                .withMessage("identity must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> mapping.link(1L, null))
                .withMessage("identity must not be null");
    }

    private static final class InMemoryDirectory implements LocalAccountDirectory {

        private final Map<Long, LocalAccountRef> accounts = new HashMap<>();
        private final Map<ExternalIdentity, Long> bindings = new HashMap<>();
        private long nextId = 1;

        LocalAccountRef addAccount(String loginName, String displayName) {
            LocalAccountRef account = new LocalAccountRef(nextId++, loginName, displayName, true);
            accounts.put(account.id(), account);
            return account;
        }

        @Override
        public Optional<LocalAccountRef> findAccount(long id) {
            return Optional.ofNullable(accounts.get(id));
        }

        @Override
        public Optional<LocalAccountRef> findByExternalIdentity(ExternalIdentity identity) {
            Long accountId = bindings.get(identity);
            return accountId == null ? Optional.empty() : findAccount(accountId);
        }

        @Override
        public void bindExternalIdentity(long accountId, ExternalIdentity identity) {
            if (!accounts.containsKey(accountId)) {
                throw new NotFoundException("ACCOUNT_NOT_FOUND", "account not found: " + accountId);
            }
            if (bindings.putIfAbsent(identity, accountId) != null) {
                throw new ConflictException("EXTERNAL_IDENTITY_TAKEN", "external identity is already bound");
            }
        }
    }
}