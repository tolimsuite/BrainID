package cn.tolim.brainid.sso.uc;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.apache.commons.lang3.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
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

    public UcProfileController(UserInfoService userInfoService) {
        this.userInfoService = userInfoService;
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

    private UserInfo requireUser(UserInfo currentUser) {
        UserInfo user = userInfoService.get(currentUser.getId());
        if (user == null) {
            throw new NotFoundException("USER_NOT_FOUND",
                    "User was not found: " + currentUser.getId());
        }
        return user;
    }

    private static UcViews.Profile view(UserInfo user) {
        return new UcViews.Profile(
                user.getUsername(),
                user.getEmail(),
                user.getMobile(),
                user.getPicture() == null
                        ? null
                        : "data:image/png;base64,"
                                + Base64.getEncoder().encodeToString(user.getPicture()),
                user.getDisplayName(),
                user.getNickName(),
                user.getGivenName(),
                user.getFamilyName(),
                user.getWebSite(),
                user.getLocale(),
                user.getTimeZone(),
                user.getPreferredLanguage());
    }
}