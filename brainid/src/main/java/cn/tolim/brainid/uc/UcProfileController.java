package cn.tolim.brainid.uc;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.authentication.otp.sms.SmsOtpAuthnService;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Base64;

@Tag(name = "UC个人中心")
@RestController
@RequestMapping(ApiVersion.PREFIX + "/uc/profile")
public class UcProfileController {

    private final UserInfoService userInfoService;
    private final UcContactService ucContactService;
    private final SmsOtpAuthnService smsOtpAuthnService;

    public UcProfileController(UserInfoService userInfoService,
                               UcContactService ucContactService,
                               SmsOtpAuthnService smsOtpAuthnService) {
        this.userInfoService = userInfoService;
        this.ucContactService = ucContactService;
        this.smsOtpAuthnService = smsOtpAuthnService;
    }

    @Operation(summary = "读取个人资料", operationId = "ucProfileGet")
    @GetMapping
    public UcViews.Profile profile(@CurrentUser UserInfo currentUser) {
        return view(requireUser(currentUser));
    }

    @Operation(summary = "更新头像", operationId = "ucProfileAvatarUpdate")
    @PutMapping("/avatar")
    public UcViews.Profile updateAvatar(
            @Valid @RequestBody UcViews.AvatarUpdate request,
            @CurrentUser UserInfo currentUser) {
        int marker = request.image().indexOf(";base64,");
        if (!request.image().startsWith("data:image/") || marker < 0) {
            throw new ValidationException("AVATAR_INVALID",
                    "The avatar must be a base64 image data URL");
        }
        byte[] image;
        try {
            image = Base64.getDecoder().decode(
                    request.image().substring(marker + ";base64,".length()));
        } catch (IllegalArgumentException exception) {
            throw new ValidationException("AVATAR_INVALID",
                    "The avatar is not valid base64 data");
        }
        UserInfo user = requireUser(currentUser);
        user.setPicture(image);
        user.setModifiedBy(currentUser.getUsername());
        if (userInfoService.updateProfile(user) != 1) {
            throw new IllegalStateException(
                    "Avatar could not be updated for user " + user.getId());
        }
        return view(requireUser(currentUser));
    }

    @Operation(summary = "移除头像", operationId = "ucProfileAvatarDelete")
    @DeleteMapping("/avatar")
    public ResponseEntity<Void> deleteAvatar(@CurrentUser UserInfo currentUser) {
        if (!userInfoService.clearAvatar(currentUser.getId())) {
            throw new IllegalStateException(
                    "Avatar could not be removed for user " + currentUser.getId());
        }
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "发送邮箱变更验证码", operationId = "ucProfileEmailChangeSend")
    @PostMapping("/email/change")
    public UcViews.ContactChallenge sendEmailChange(@Valid @RequestBody UcViews.EmailChange request,
                                                    @CurrentUser UserInfo currentUser) {
        return ucContactService.sendEmailCode(currentUser, request);
    }

    @Operation(summary = "确认邮箱变更", operationId = "ucProfileEmailChangeConfirm")
    @PostMapping("/email/change/confirm")
    public UcViews.Profile confirmEmailChange(
            @Valid @RequestBody UcViews.EmailChangeConfirm request,
            @CurrentUser UserInfo currentUser) {
        return ucContactService.confirmEmail(currentUser, request);
    }

    @Operation(summary = "发送手机号变更验证码", operationId = "ucProfileMobileChangeSend")
    @PostMapping("/mobile/change")
    public UcViews.ContactChallenge sendMobileChange(@Valid @RequestBody UcViews.MobileChange request,
                                                     @CurrentUser UserInfo currentUser) {
        return ucContactService.sendMobileCode(currentUser, request);
    }

    @Operation(summary = "确认手机号变更", operationId = "ucProfileMobileChangeConfirm")
    @PostMapping("/mobile/change/confirm")
    public UcViews.Profile confirmMobileChange(
            @Valid @RequestBody UcViews.MobileChangeConfirm request,
            @CurrentUser UserInfo currentUser) {
        return ucContactService.confirmMobile(currentUser, request);
    }

    @Operation(summary = "更新个人资料", operationId = "ucProfileUpdate")
    @PutMapping
    public UcViews.Profile update(@Valid @RequestBody UcViews.ProfileUpdate request,
                                  @CurrentUser UserInfo currentUser) {
        UserInfo user = requireUser(currentUser);
        if (request.displayName() != null) {
            user.setDisplayName(request.displayName());
        }
        if (request.nickName() != null) {
            user.setNickName(request.nickName());
        }
        if (request.givenName() != null) {
            user.setGivenName(request.givenName());
        }
        if (request.familyName() != null) {
            user.setFamilyName(request.familyName());
        }
        if (request.webSite() != null) {
            user.setWebSite(request.webSite());
        }
        if (request.locale() != null) {
            user.setLocale(request.locale());
        }
        if (request.timeZone() != null) {
            user.setTimeZone(request.timeZone());
        }
        if (request.preferredLanguage() != null) {
            user.setPreferredLanguage(request.preferredLanguage());
        }
        user.setModifiedBy(currentUser.getUsername());
        if (userInfoService.updateProfile(user) != 1) {
            throw new IllegalStateException(
                    "Profile could not be updated for user " + user.getId());
        }
        return view(requireUser(currentUser));
    }

    private UcViews.Profile view(UserInfo user) {
        return UcViews.Profile.from(user, smsOtpAuthnService.isAvailable(user.getInstId()));
    }

    private UserInfo requireUser(UserInfo currentUser) {
        UserInfo user = userInfoService.get(currentUser.getId());
        if (user == null) {
            throw new NotFoundException("USER_NOT_FOUND",
                    "User was not found: " + currentUser.getId());
        }
        return user;
    }
}