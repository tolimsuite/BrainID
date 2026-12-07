package cn.tolim.brainid.identityproof;

import cn.tolim.brainid.communal.authentication.core.LoginCredential;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthJwt;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.core.realm.AbstractAuthenticationRealm;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider;
import cn.tolim.brainid.communal.authentication.provider.impl.NormalAuthenticationProvider;
import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.identityverification.IdentityVerification;
import cn.tolim.brainid.communal.data.identityverification.IdentityVerificationStatus;
import cn.tolim.brainid.communal.data.identityverification.IdentityVerificationStore;
import cn.tolim.brainid.communal.data.identityverification.IdentityVerificationType;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.interactive.SignService;
import cn.tolim.brainid.interactive.SignViews;
import cn.tolim.brainid.security.LoginCompletionService;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Base64;
import java.util.List;

@Service
public class FaceVerificationService {

    private static final String LOGIN_TYPE = "Face";
    private static final String LOGIN_CODE = "xe00000004";

    private final FaceVerificationProvider provider;
    private final NormalAuthenticationProvider authenticationProvider;
    private final IdentityVerificationStore verificationStore;
    private final AbstractAuthenticationRealm authenticationRealm;
    private final AuthTokenService authTokenService;
    private final SignService signService;
    private final LoginCompletionService loginCompletionService;

    public FaceVerificationService(FaceVerificationProvider provider,
                                   NormalAuthenticationProvider authenticationProvider,
                                   IdentityVerificationStore verificationStore,
                                   AbstractAuthenticationRealm authenticationRealm,
                                   AuthTokenService authTokenService,
                                   SignService signService,
                                   LoginCompletionService loginCompletionService) {
        this.provider = provider;
        this.authenticationProvider = authenticationProvider;
        this.verificationStore = verificationStore;
        this.authenticationRealm = authenticationRealm;
        this.authTokenService = authTokenService;
        this.signService = signService;
        this.loginCompletionService = loginCompletionService;
    }

    public IdentityProofViews.FaceVerificationView verify(
            IdentityProofViews.FaceVerifyRequest request) {
        byte[] image = decodeImage(request.imageBase64());
        UserInfo user = requireUser(request.username());
        FaceResult result = provider.verify(
                new FaceVerificationRequest(user.getUsername(), image));
        recordAttempt(user, result);
        if (!result.matched()) {
            throw new BadCredentialsException("Face verification failed");
        }
        SignViews.Token token = completeLogin(user);
        return new IdentityProofViews.FaceVerificationView(result.matched(), result.score(),
                result.subject(), result.message(), token);
    }

    public IdentityProofViews.FaceStreamVerificationView verifyStream(
            IdentityProofViews.FaceStreamVerifyRequest request) {
        List<byte[]> images = request.framesBase64().stream()
                .map(FaceVerificationService::decodeImage)
                .toList();
        UserInfo user = requireUser(request.username());
        FaceResult best = null;
        int evaluated = 0;
        for (byte[] image : images) {
            FaceResult result = provider.verify(
                    new FaceVerificationRequest(user.getUsername(), image));
            evaluated++;
            if (best == null || result.score() > best.score()) {
                best = result;
            }
            if (result.matched()) {
                best = result;
                break;
            }
        }
        recordAttempt(user, best);
        if (!best.matched()) {
            return new IdentityProofViews.FaceStreamVerificationView(false, best.score(),
                    best.subject(), best.message(), evaluated, null);
        }
        SignViews.Token token = completeLogin(user);
        return new IdentityProofViews.FaceStreamVerificationView(true, best.score(),
                best.subject(), best.message(), evaluated, token);
    }

    private SignViews.Token completeLogin(UserInfo user) {
        LoginCredential credential = new LoginCredential(user.getUsername(), "",
                AbstractAuthenticationProvider.AuthType.TRUSTED);
        // A face match alone must still clear the second factor configured for the account.
        credential.setRequireMfa(true);
        loginCompletionService.enforceRisk(user);
        Authentication authentication = authenticationProvider.createOnlineTicket(credential, user);
        authenticationRealm.insertLoginHistory(user, LOGIN_TYPE, "", LOGIN_CODE,
                WebConstants.LOGIN_RESULT.SUCCESS);
        loginCompletionService.registerAccount(authentication);
        AuthJwt authJwt = authTokenService.genAuthJwt(authentication);
        return signService.viewToken(authJwt, user.getOrgId());
    }

    private UserInfo requireUser(String username) {
        UserInfo user = authenticationProvider.loadUserInfo(username, "");
        if (user == null) {
            throw new BadCredentialsException("Face verification failed");
        }
        requireActive(user);
        return user;
    }

    private void requireActive(UserInfo user) {
        if (user.getIsLocked() == ConstsStatus.LOCK) {
            throw new LockedException("FACE_USER_LOCKED");
        }
        if (user.getStatus() != ConstsStatus.ACTIVE) {
            throw new DisabledException("FACE_USER_INACTIVE");
        }
    }

    private void recordAttempt(UserInfo user, FaceResult result) {
        verificationStore.insert(new IdentityVerification(
                WebContext.genId(),
                user.getInstId(),
                user.getId(),
                IdentityVerificationType.FACE,
                provider.name(),
                result.matched()
                        ? IdentityVerificationStatus.VERIFIED : IdentityVerificationStatus.FAILED,
                result.score(),
                null,
                result.message(),
                user.getId(),
                Instant.now()));
    }

    private static byte[] decodeImage(String imageBase64) {
        byte[] image;
        try {
            image = Base64.getDecoder().decode(imageBase64);
        } catch (IllegalArgumentException exception) {
            throw new ValidationException("FACE_IMAGE_INVALID",
                    "The face image is not valid base64", exception);
        }
        if (image.length > FaceVerificationProvider.MAX_IMAGE_BYTES) {
            throw new ValidationException("FACE_IMAGE_TOO_LARGE", "The face image exceeds "
                    + FaceVerificationProvider.MAX_IMAGE_BYTES + " bytes");
        }
        return image;
    }
}