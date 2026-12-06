package cn.tolim.brainid.sso.identityproof;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.identityverification.IdentityVerification;
import cn.tolim.brainid.communal.data.identityverification.IdentityVerificationStatus;
import cn.tolim.brainid.communal.data.identityverification.IdentityVerificationStore;
import cn.tolim.brainid.communal.data.identityverification.IdentityVerificationType;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.Optional;

@Service
public class IdentityVerificationService {

    private final IdentityVerificationProvider provider;
    private final IdentityVerificationStore verificationStore;

    public IdentityVerificationService(IdentityVerificationProvider provider,
                                       IdentityVerificationStore verificationStore) {
        this.provider = provider;
        this.verificationStore = verificationStore;
    }

    @Transactional
    public IdentityProofViews.IdentityVerificationView start(UserInfo currentUser) {
        IdvResult result = provider.start(new IdvStartRequest(
                currentUser.getInstId(), currentUser.getId(), currentUser.getUsername()));
        IdentityVerification verification = new IdentityVerification(
                WebContext.genId(),
                currentUser.getInstId(),
                currentUser.getId(),
                IdentityVerificationType.IDV,
                provider.name(),
                result.status(),
                result.score(),
                result.reference(),
                result.message(),
                currentUser.getId(),
                Instant.now());
        verificationStore.insert(verification);
        return view(verification);
    }

    @Transactional
    public IdentityProofViews.IdentityVerificationView complete(
            UserInfo currentUser, IdentityProofViews.IdvCompleteRequest request) {
        String reference = request.reference().trim();
        IdentityVerification verification = verificationStore.findByReference(
                        reference, currentUser.getInstId(), currentUser.getId())
                .orElseThrow(() -> new NotFoundException("IDENTITY_VERIFICATION_NOT_FOUND",
                        "Identity verification was not found: " + reference));
        if (verification.status() != IdentityVerificationStatus.PENDING) {
            throw new ConflictException("IDENTITY_VERIFICATION_NOT_PENDING",
                    "The identity verification is already " + verification.status().code());
        }
        IdvResult result = provider.complete(new IdvCompleteRequest(reference));
        IdentityVerification updated = new IdentityVerification(
                verification.id(),
                verification.instId(),
                verification.userId(),
                verification.type(),
                verification.provider(),
                result.status(),
                result.score(),
                verification.reference(),
                result.message(),
                verification.createdBy(),
                verification.createdDate());
        if (!verificationStore.updateStatus(updated)) {
            throw new IllegalStateException(
                    "Identity verification " + verification.id() + " could not be updated");
        }
        return view(updated);
    }

    public IdentityProofViews.IdentityVerificationView status(UserInfo currentUser,
                                                              String reference) {
        Optional<IdentityVerification> verification = StringUtils.hasText(reference)
                ? verificationStore.findByReference(reference.trim(),
                        currentUser.getInstId(), currentUser.getId())
                : verificationStore.findLatest(currentUser.getInstId(), currentUser.getId(),
                        IdentityVerificationType.IDV);
        return verification.map(IdentityVerificationService::view)
                .orElseThrow(() -> new NotFoundException("IDENTITY_VERIFICATION_NOT_FOUND",
                        StringUtils.hasText(reference)
                                ? "Identity verification was not found: " + reference
                                : "No identity verification was found"));
    }

    private static IdentityProofViews.IdentityVerificationView view(
            IdentityVerification verification) {
        return new IdentityProofViews.IdentityVerificationView(
                verification.id(),
                verification.type().code(),
                verification.provider(),
                verification.status().code(),
                verification.score(),
                verification.reference(),
                verification.detail(),
                verification.createdDate());
    }
}