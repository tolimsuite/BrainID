package cn.tolim.brainid.communal.protocol.authorize.endpoint;

import io.swagger.v3.oas.annotations.Operation;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.authentication.core.condition.ConditionalOnProtocolEndpoints;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.account.entity.Accounts;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.common.entity.Message;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.*;

@ConditionalOnProtocolEndpoints
@RestController
@RequestMapping(value = {ApiVersion.PREFIX + "/authz/credential"})
public class AuthorizeCredentialEndpoint extends AuthorizeBaseEndpoint {

    @Operation(summary = "查询应用授权凭证")
    @GetMapping("/get/{appId}")
    public Message<Accounts> get(
            @PathVariable String appId,
            @CurrentUser UserInfo currentUser) {
        Apps app = getApp(appId, currentUser);
        if (app == null) {
            throw new AccessDeniedException("Application was not found for the current institution.");
        }
        requireApplicationAccess(app);
        Accounts account = getAccounts(app, currentUser);
        if (account == null) {
            account = new Accounts();
            account.setId(account.generateId());

            account.setUserId(currentUser.getId());
            account.setUsername(currentUser.getUsername());
            account.setDisplayName(currentUser.getDisplayName());

            account.setAppId(appId);
            account.setAppName(app.getAppName());
            account.setInstId(currentUser.getInstId());
            account.setCreateType("manual");
            account.setStatus(ConstsStatus.ACTIVE);
        }
        return new Message<>(withoutRelatedPassword(account));
    }

    @Operation(summary = "更新应用授权凭证")
    @PutMapping("/update")
    public Message<Accounts> update(
            @RequestBody Accounts account,
            @CurrentUser UserInfo currentUser) {
        if (StringUtils.isNotEmpty(account.getRelatedUsername())
                && StringUtils.isNotEmpty(account.getRelatedPassword())) {
            Apps app = getApp(account.getAppId(), currentUser);
            if (app == null) {
                throw new AccessDeniedException(
                        "Application was not found for the current institution.");
            }
            requireApplicationAccess(app);
            Accounts existing = StringUtils.isBlank(account.getId())
                    ? null : accountsService.get(account.getId(), currentUser.getInstId());
            if (existing == null
                    || !StringUtils.equals(existing.getUserId(), currentUser.getId())
                    || !StringUtils.equals(existing.getAppId(), app.getId())) {
                throw new AccessDeniedException(
                        "Credential does not belong to the current user and application.");
            }
            existing.setUserId(currentUser.getId());
            existing.setUsername(currentUser.getUsername());
            existing.setDisplayName(currentUser.getDisplayName());
            existing.setAppId(app.getId());
            existing.setAppName(app.getAppName());
            existing.setInstId(currentUser.getInstId());
            existing.setRelatedUsername(account.getRelatedUsername());
            existing.setRelatedPassword(
                    PasswordReciprocal.getInstance().encode(account.getRelatedPassword()));
            if (accountsService.update(existing)) {
                return new Message<>();
            }
        }

        return new Message<>(Message.FAIL);
    }

    private Accounts withoutRelatedPassword(Accounts account) {
        if (account == null) {
            return null;
        }
        Accounts response = new Accounts();
        BeanUtils.copyProperties(account, response, "relatedPassword");
        return response;
    }

}
