package cn.tolim.brainid.sso.identityproof;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.identityverification.IdentityVerification;
import cn.tolim.brainid.communal.data.identityverification.IdentityVerificationStatus;
import cn.tolim.brainid.communal.data.identityverification.IdentityVerificationStore;
import cn.tolim.brainid.communal.data.identityverification.IdentityVerificationType;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class IdentityVerificationServiceTest {

    private final InMemoryIdentityVerificationStore verificationStore =
            new InMemoryIdentityVerificationStore();
    private final RecordingIdentityVerificationProvider provider =
            new RecordingIdentityVerificationProvider();
    private final IdentityVerificationService service =
            new IdentityVerificationService(provider, verificationStore);

    @Test
    void startRecordsAPendingVerificationForTheCurrentUser() {
        provider.startResult = new IdvResult(IdentityVerificationStatus.PENDING, "idv-ref-1",
                null, "started");

        IdentityProofViews.IdentityVerificationView view = service.start(user("user-1", "inst-1"));

        assertThat(view.type()).isEqualTo("idv");
        assertThat(view.status()).isEqualTo("pending");
        assertThat(view.reference()).isEqualTo("idv-ref-1");
        assertThat(view.provider()).isEqualTo("recording");
        assertThat(verificationStore.rows()).hasSize(1);
        IdentityVerification stored = verificationStore.rows().get(0);
        assertThat(stored.instId()).isEqualTo("inst-1");
        assertThat(stored.userId()).isEqualTo("user-1");
        assertThat(provider.started).containsExactly(
                new IdvStartRequest("inst-1", "user-1", "alice"));
    }

    @Test
    void completeTransitionsAPendingVerificationToVerified() {
        provider.startResult = new IdvResult(IdentityVerificationStatus.PENDING, "idv-ref-1",
                null, "started");
        service.start(user("user-1", "inst-1"));
        provider.completeResult = new IdvResult(IdentityVerificationStatus.VERIFIED, "idv-ref-1",
                0.95d, "verified");

        IdentityProofViews.IdentityVerificationView view = service.complete(
                user("user-1", "inst-1"), new IdentityProofViews.IdvCompleteRequest("idv-ref-1"));

        assertThat(view.status()).isEqualTo("verified");
        assertThat(view.score()).isEqualTo(0.95d);
        assertThat(provider.completed)
                .containsExactly(new IdvCompleteRequest("idv-ref-1"));
        assertThat(verificationStore.rows().get(0).status())
                .isEqualTo(IdentityVerificationStatus.VERIFIED);
    }

    @Test
    void completeRejectsAnUnknownReference() {
        assertThatThrownBy(() -> service.complete(user("user-1", "inst-1"),
                new IdentityProofViews.IdvCompleteRequest("missing")))
                .isInstanceOfSatisfying(NotFoundException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("IDENTITY_VERIFICATION_NOT_FOUND"));
        assertThat(provider.completed).isEmpty();
    }

    @Test
    void completeRejectsAVerificationOwnedByAnotherUser() {
        provider.startResult = new IdvResult(IdentityVerificationStatus.PENDING, "idv-ref-1",
                null, "started");
        service.start(user("user-1", "inst-1"));

        assertThatThrownBy(() -> service.complete(user("user-2", "inst-1"),
                new IdentityProofViews.IdvCompleteRequest("idv-ref-1")))
                .isInstanceOf(NotFoundException.class);
        assertThat(provider.completed).isEmpty();
    }

    @Test
    void completeRejectsAVerificationOwnedByAnotherTenant() {
        provider.startResult = new IdvResult(IdentityVerificationStatus.PENDING, "idv-ref-1",
                null, "started");
        service.start(user("user-1", "inst-1"));

        assertThatThrownBy(() -> service.complete(user("user-1", "inst-2"),
                new IdentityProofViews.IdvCompleteRequest("idv-ref-1")))
                .isInstanceOf(NotFoundException.class);
        assertThat(provider.completed).isEmpty();
    }

    @Test
    void completeRejectsAVerificationThatIsNoLongerPending() {
        provider.startResult = new IdvResult(IdentityVerificationStatus.PENDING, "idv-ref-1",
                null, "started");
        service.start(user("user-1", "inst-1"));
        provider.completeResult = new IdvResult(IdentityVerificationStatus.VERIFIED, "idv-ref-1",
                0.95d, "verified");
        service.complete(user("user-1", "inst-1"),
                new IdentityProofViews.IdvCompleteRequest("idv-ref-1"));

        assertThatThrownBy(() -> service.complete(user("user-1", "inst-1"),
                new IdentityProofViews.IdvCompleteRequest("idv-ref-1")))
                .isInstanceOfSatisfying(ConflictException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("IDENTITY_VERIFICATION_NOT_PENDING"));
        assertThat(provider.completed).hasSize(1);
    }

    @Test
    void statusReturnsTheLatestVerificationForTheCurrentUser() {
        provider.startResult = new IdvResult(IdentityVerificationStatus.PENDING, "idv-ref-1",
                null, "started");
        service.start(user("user-1", "inst-1"));
        provider.startResult = new IdvResult(IdentityVerificationStatus.PENDING, "idv-ref-2",
                null, "started");
        service.start(user("user-1", "inst-1"));

        IdentityProofViews.IdentityVerificationView view =
                service.status(user("user-1", "inst-1"), null);

        assertThat(view.reference()).isEqualTo("idv-ref-2");
    }

    @Test
    void statusRejectsAReferenceOwnedByAnotherTenant() {
        provider.startResult = new IdvResult(IdentityVerificationStatus.PENDING, "idv-ref-1",
                null, "started");
        service.start(user("user-1", "inst-1"));

        assertThatThrownBy(() -> service.status(user("user-1", "inst-2"), "idv-ref-1"))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void statusRejectsAUserWithoutAnyVerification() {
        assertThatThrownBy(() -> service.status(user("user-1", "inst-1"), null))
                .isInstanceOfSatisfying(NotFoundException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("IDENTITY_VERIFICATION_NOT_FOUND"));
    }

    private static UserInfo user(String userId, String instId) {
        UserInfo user = new UserInfo();
        user.setId(userId);
        user.setUsername("alice");
        user.setInstId(instId);
        user.setStatus(ConstsStatus.ACTIVE);
        user.setIsLocked(ConstsStatus.UNLOCK);
        return user;
    }

    private static final class InMemoryIdentityVerificationStore
            implements IdentityVerificationStore {

        private final List<IdentityVerification> rows = new ArrayList<>();

        @Override
        public void insert(IdentityVerification verification) {
            rows.add(verification);
        }

        @Override
        public Optional<IdentityVerification> findById(String id, String instId, String userId) {
            return rows.stream()
                    .filter(row -> row.id().equals(id))
                    .filter(row -> row.instId().equals(instId))
                    .filter(row -> row.userId().equals(userId))
                    .findFirst();
        }

        @Override
        public Optional<IdentityVerification> findByReference(String reference, String instId,
                                                              String userId) {
            return rows.stream()
                    .filter(row -> reference.equals(row.reference()))
                    .filter(row -> row.instId().equals(instId))
                    .filter(row -> row.userId().equals(userId))
                    .findFirst();
        }

        @Override
        public Optional<IdentityVerification> findLatest(String instId, String userId,
                                                         IdentityVerificationType type) {
            return rows.stream()
                    .filter(row -> row.instId().equals(instId))
                    .filter(row -> row.userId().equals(userId))
                    .filter(row -> row.type() == type)
                    .reduce((first, second) -> second);
        }

        @Override
        public boolean updateStatus(IdentityVerification verification) {
            for (int index = 0; index < rows.size(); index++) {
                IdentityVerification row = rows.get(index);
                if (row.id().equals(verification.id())
                        && row.instId().equals(verification.instId())
                        && row.userId().equals(verification.userId())) {
                    rows.set(index, verification);
                    return true;
                }
            }
            return false;
        }

        List<IdentityVerification> rows() {
            return List.copyOf(rows);
        }
    }

    private static final class RecordingIdentityVerificationProvider
            implements IdentityVerificationProvider {

        private final List<IdvStartRequest> started = new ArrayList<>();
        private final List<IdvCompleteRequest> completed = new ArrayList<>();
        private IdvResult startResult;
        private IdvResult completeResult;

        @Override
        public String name() {
            return "recording";
        }

        @Override
        public IdvResult start(IdvStartRequest request) {
            started.add(request);
            return startResult;
        }

        @Override
        public IdvResult complete(IdvCompleteRequest request) {
            completed.add(request);
            return completeResult;
        }
    }
}