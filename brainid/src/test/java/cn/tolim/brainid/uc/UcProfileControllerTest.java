package cn.tolim.brainid.uc;

import cn.tolim.brainid.communal.authentication.otp.sms.SmsOtpAuthnService;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class UcProfileControllerTest {

    private final UserInfoService userInfoService = mock(UserInfoService.class);
    private final UcContactService ucContactService = mock(UcContactService.class);
    private final SmsOtpAuthnService smsOtpAuthnService = mock(SmsOtpAuthnService.class);
    private final UcProfileController controller =
            new UcProfileController(userInfoService, ucContactService, smsOtpAuthnService);

    @Test
    void exposesTheVerificationStateOfTheAccount() {
        UserInfo user = user();
        user.setEmailVerified(1);
        when(userInfoService.get("user-1")).thenReturn(user);
        when(smsOtpAuthnService.isAvailable("inst-1")).thenReturn(true);

        UcViews.Profile profile = controller.profile(user);

        assertThat(profile.emailVerified()).isTrue();
        assertThat(profile.mobileVerified()).isFalse();
        assertThat(profile.smsAvailable()).isTrue();
    }

    @Test
    void deleteAvatarClearsTheStoredPicture() {
        UserInfo user = user();
        when(userInfoService.clearAvatar("user-1")).thenReturn(true);

        var response = controller.deleteAvatar(user);

        verify(userInfoService).clearAvatar("user-1");
        assertThat(response.getStatusCode().value()).isEqualTo(204);
        assertThat(response.getBody()).isNull();
    }

    @Test
    void deleteAvatarFailsWhenNoRowWasUpdated() {
        UserInfo user = user();
        when(userInfoService.clearAvatar(anyString())).thenReturn(false);

        assertThatThrownBy(() -> controller.deleteAvatar(user))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("could not be removed");
    }

    @Test
    void contactChangeEndpointsDelegateToTheContactService() {
        UserInfo user = user();
        UcViews.ContactChallenge challenge =
                new UcViews.ContactChallenge("alice@new.example", null, 60);
        when(ucContactService.sendEmailCode(user,
                new UcViews.EmailChange("alice@new.example", "secret"))).thenReturn(challenge);

        UcViews.ContactChallenge result = controller.sendEmailChange(
                new UcViews.EmailChange("alice@new.example", "secret"), user);

        assertThat(result).isEqualTo(challenge);
        verifyNoInteractions(userInfoService);
    }

    @Test
    void contactConflictPropagatesFromTheContactService() {
        UserInfo user = user();
        when(ucContactService.confirmMobile(user,
                new UcViews.MobileChangeConfirm("+8613800000000", "123456", "secret")))
                .thenThrow(new ConflictException("UC_CONTACT_IN_USE",
                        "The contact address is already used by another account"));

        assertThatThrownBy(() -> controller.confirmMobileChange(
                new UcViews.MobileChangeConfirm("+8613800000000", "123456", "secret"), user))
                .isInstanceOf(ConflictException.class);
    }

    private static UserInfo user() {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setInstId("inst-1");
        user.setUsername("alice");
        user.setEmail("alice@example.com");
        user.setMobile("13800000000");
        return user;
    }
}