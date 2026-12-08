package cn.tolim.brainid.synchronizer.core.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.core.identity.external.ExternalIdentity;
import cn.tolim.brainid.core.identity.external.ExternalIdentityProfile;
import cn.tolim.brainid.synchronizer.core.model.DirectoryPage;
import cn.tolim.brainid.synchronizer.core.model.DirectoryUser;
import cn.tolim.brainid.synchronizer.core.model.SyncFailure;
import cn.tolim.brainid.synchronizer.core.model.SyncResult;
import cn.tolim.brainid.synchronizer.core.provisioning.DirectoryProvisioner;
import cn.tolim.brainid.synchronizer.core.source.DirectorySource;

class DirectorySyncServiceTest {

    private final DirectorySyncService service = new DirectorySyncService();

    @Test
    void provisionsUnknownActiveUsersAndSkipsInactiveAndExistingUsers() {
        ExternalIdentity newOne = new ExternalIdentity("feishu", "ou_1001");
        ExternalIdentity knownOne = new ExternalIdentity("feishu", "ou_1002");
        ExternalIdentity inactiveOne = new ExternalIdentity("feishu", "ou_1003");
        ExternalIdentity newTwo = new ExternalIdentity("feishu", "ou_1004");
        ExternalIdentity knownTwo = new ExternalIdentity("feishu", "ou_1005");
        ExternalIdentity newThree = new ExternalIdentity("feishu", "ou_1006");
        ScriptedDirectorySource source = new ScriptedDirectorySource("feishu")
                .page(null, new DirectoryPage(List.of(
                        new DirectoryUser(profile(newOne, "User 1001"), true),
                        new DirectoryUser(profile(knownOne, "User 1002"), true),
                        new DirectoryUser(profile(inactiveOne, "User 1003"), false),
                        new DirectoryUser(profile(newTwo, "User 1004"), true)), "cursor-2"))
                .page("cursor-2", new DirectoryPage(List.of(
                        new DirectoryUser(profile(knownTwo, "User 1005"), true),
                        new DirectoryUser(profile(newThree, "User 1006"), true)), null));
        RecordingDirectoryProvisioner provisioner =
                new RecordingDirectoryProvisioner(Set.of(knownOne, knownTwo));

        SyncResult result = service.sync(source, provisioner);

        assertThat(result).isEqualTo(new SyncResult(6, 3, 3));
        assertThat(provisioner.provisionedProfiles())
                .extracting(ExternalIdentityProfile::identity)
                .containsExactly(newOne, newTwo, newThree);
        assertThat(source.requestedCursors()).containsExactly(null, "cursor-2");
    }

    @Test
    void stopsWhenPageHasNoNextCursor() {
        ScriptedDirectorySource source = singleActiveUserPage("ou_2001");
        RecordingDirectoryProvisioner provisioner = new RecordingDirectoryProvisioner(Set.of());

        SyncResult result = service.sync(source, provisioner);

        assertThat(result).isEqualTo(new SyncResult(1, 1, 0));
        assertThat(source.requestedCursors()).containsExactly((String) null);
    }

    @Test
    void rejectsRepeatedCursor() {
        ScriptedDirectorySource source = new ScriptedDirectorySource("feishu")
                .page(null, new DirectoryPage(List.of(), "cursor-a"))
                .page("cursor-a", new DirectoryPage(List.of(), "cursor-b"))
                .page("cursor-b", new DirectoryPage(List.of(), "cursor-a"));
        RecordingDirectoryProvisioner provisioner = new RecordingDirectoryProvisioner(Set.of());

        assertThatIllegalStateException()
                .isThrownBy(() -> service.sync(source, provisioner))
                .withMessage("directory source returned a repeated cursor");
    }

    @Test
    void recordsRejectedUsersAndKeepsProvisioningTheRest() {
        ExternalIdentity rejected = new ExternalIdentity("feishu", "ou_4001");
        ExternalIdentity accepted = new ExternalIdentity("feishu", "ou_4002");
        ScriptedDirectorySource source = new ScriptedDirectorySource("feishu")
                .page(null, new DirectoryPage(List.of(
                        new DirectoryUser(profile(rejected, "Rejected"), true),
                        new DirectoryUser(profile(accepted, "Accepted"), true)), null));
        List<ExternalIdentityProfile> provisioned = new ArrayList<>();
        DirectoryProvisioner provisioner = new DirectoryProvisioner() {

            @Override
            public Optional<Long> findAccount(ExternalIdentity identity) {
                return Optional.empty();
            }

            @Override
            public void provision(ExternalIdentityProfile profile) {
                if (profile.identity().equals(rejected)) {
                    throw new ConflictException("LOGIN_NAME_TAKEN", "login name is already taken");
                }
                provisioned.add(profile);
            }
        };

        SyncResult result = service.sync(source, provisioner);

        assertThat(result).isEqualTo(new SyncResult(
                2,
                1,
                0,
                List.of(new SyncFailure(
                        "feishu", "ou_4001", "LOGIN_NAME_TAKEN", "login name is already taken"))));
        assertThat(provisioned).extracting(ExternalIdentityProfile::identity)
                .containsExactly(accepted);
    }

    @Test
    void propagatesSourceFailure() {
        IllegalStateException failure = new IllegalStateException("directory unavailable");
        DirectorySource source = new DirectorySource() {

            @Override
            public String provider() {
                return "feishu";
            }

            @Override
            public DirectoryPage fetch(String cursor) {
                throw failure;
            }
        };

        assertThatThrownBy(() -> service.sync(source, new RecordingDirectoryProvisioner(Set.of())))
                .isSameAs(failure);
    }

    @Test
    void propagatesAccountLookupFailure() {
        IllegalStateException failure = new IllegalStateException("account store unavailable");
        DirectoryProvisioner provisioner = new DirectoryProvisioner() {

            @Override
            public Optional<Long> findAccount(ExternalIdentity identity) {
                throw failure;
            }

            @Override
            public void provision(ExternalIdentityProfile profile) {
            }
        };

        assertThatThrownBy(() -> service.sync(singleActiveUserPage("ou_3001"), provisioner))
                .isSameAs(failure);
    }

    @Test
    void propagatesProvisioningFailure() {
        IllegalStateException failure = new IllegalStateException("provisioning rejected");
        DirectoryProvisioner provisioner = new DirectoryProvisioner() {

            @Override
            public Optional<Long> findAccount(ExternalIdentity identity) {
                return Optional.empty();
            }

            @Override
            public void provision(ExternalIdentityProfile profile) {
                throw failure;
            }
        };

        assertThatThrownBy(() -> service.sync(singleActiveUserPage("ou_3002"), provisioner))
                .isSameAs(failure);
    }

    @Test
    void rejectsNullSource() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.sync(null, new RecordingDirectoryProvisioner(Set.of())))
                .withMessage("source must not be null");
    }

    @Test
    void rejectsNullProvisioner() {
        ScriptedDirectorySource source = new ScriptedDirectorySource("feishu");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.sync(source, null))
                .withMessage("provisioner must not be null");
    }

    private static ScriptedDirectorySource singleActiveUserPage(String externalId) {
        ExternalIdentity identity = new ExternalIdentity("feishu", externalId);
        DirectoryUser user = new DirectoryUser(profile(identity, "User " + externalId), true);
        return new ScriptedDirectorySource("feishu")
                .page(null, new DirectoryPage(List.of(user), null));
    }

    private static ExternalIdentityProfile profile(ExternalIdentity identity, String displayName) {
        return new ExternalIdentityProfile(identity, displayName, null, null);
    }
}