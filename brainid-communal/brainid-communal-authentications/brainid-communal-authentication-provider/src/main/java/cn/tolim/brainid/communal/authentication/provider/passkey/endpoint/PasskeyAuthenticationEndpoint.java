package cn.tolim.brainid.communal.authentication.provider.passkey.endpoint;

import cn.tolim.brainid.communal.authentication.core.LoginCredential;
import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthJwt;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.core.realm.AbstractAuthenticationRealm;
import cn.tolim.brainid.communal.authentication.core.session.Session;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.authentication.core.web.AuthorizationUtils;
import cn.tolim.brainid.communal.authentication.provider.passkey.manager.PasskeyManager;
import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.id.generator.IdGeneratorFactory;
import cn.tolim.brainid.communal.data.common.entity.Message;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import cn.tolim.brainid.communal.data.jpa.query.LambdaQuery;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.web.authentication.WebAuthenticationDetails;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/passkey/authentication")
public class PasskeyAuthenticationEndpoint {
    private static final Logger _logger = LoggerFactory.getLogger(PasskeyAuthenticationEndpoint.class);
    public static ArrayList<GrantedAuthority> grantedAdministratorsAuthoritys = new ArrayList<GrantedAuthority>();

    static {
        grantedAdministratorsAuthoritys.add(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_ADMINISTRATORS"));
    }

    @Autowired
    private PasskeyManager passkeyManager;
    @Autowired
    private UserInfoService userInfoService;
    @Autowired
    private AbstractAuthenticationRealm authenticationRealm;
    @Autowired
    private SessionManager sessionManager;
    @Autowired
    private AuthTokenService authTokenService;

    private UsernamePasswordAuthenticationToken createOnlineTicket(UserInfo userInfo) {
        try {
            LoginCredential loginCredential = new LoginCredential();
            loginCredential.setUsername(userInfo.getUsername());
            loginCredential.setPassword("");

            Set<GrantedAuthority> grantedAuthoritys = authenticationRealm.grantAuthority(userInfo);

            for (GrantedAuthority administratorsAuthority : grantedAdministratorsAuthoritys) {
                if (grantedAuthoritys.contains(administratorsAuthority)) {
                    grantedAuthoritys.add(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_ALL_USER"));
                    break;
                }
            }

            SignPrincipal signPrincipal = new SignPrincipal(userInfo);
            signPrincipal.setAuthenticated(true);

            UsernamePasswordAuthenticationToken authenticationToken =
                    new UsernamePasswordAuthenticationToken(signPrincipal, "password", grantedAuthoritys);
            authenticationToken.setDetails(new WebAuthenticationDetails(WebContext.getRequest()));

            IdGeneratorFactory idGeneratorFactory = new IdGeneratorFactory();
            String sessionId = idGeneratorFactory.generate();
            Session session = new Session(sessionId, authenticationToken);
            session.setLastAccessTime(LocalDateTime.now());

            signPrincipal.setSessionId(session.getId());
            userInfo.setSessionId(session.getId());

            for (GrantedAuthority administratorsAuthority : grantedAdministratorsAuthoritys) {
                if (grantedAuthoritys.contains(administratorsAuthority)) {
                    signPrincipal.setRoleAdministrators(true);
                    _logger.trace("ROLE ADMINISTRATORS Authentication .");
                }
            }
            _logger.debug("Granted Authority {}", grantedAuthoritys);

            signPrincipal.setGrantedAuthorityApps(authenticationRealm.queryAuthorizedApps(
                    userInfo, signPrincipal.isRoleAdministrators()));

            sessionManager.create(session.getId(), session);

            session.setAuthentication(authenticationToken);

            AuthorizationUtils.setAuthentication(authenticationToken);

            return authenticationToken;
        } catch (Exception e) {
            _logger.error("创建在线票据失败", e);
            throw new IllegalStateException(
                    "Unable to create Passkey authentication session for user " + userInfo.getId(), e);
        }
    }

    @PostMapping("/begin")
    public ResponseEntity<?> beginAuthentication(
            @RequestBody(required = false) Map<String, Object> request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {

        _logger.debug("Begin Passkey authentication request received");

        try {
            String userId = null;

            if (request != null) {
                userId = (String) request.get("userId");
            }

            if (userId == null || userId.isEmpty()) {
                _logger.debug("Checking for registered passkeys in usernameless authentication");
                boolean hasPasskeys = hasAnyRegisteredPasskeys();
                _logger.debug("Has registered passkeys: {}", hasPasskeys);

                if (!hasPasskeys) {
                    _logger.warn("No Passkeys registered in the system for usernameless authentication");
                    return ResponseEntity.badRequest()
                            .body(new Message<>(Message.ERROR, "系统中还没有注册任何 Passkey，请先注册 Passkey 后再使用此功能"));
                } else {
                    _logger.debug("Found registered passkeys, proceeding with authentication");
                }
            }

            Map<String, Object> options = passkeyManager.beginAuthentication(userId);

            HttpSession session = httpRequest.getSession();
            session.setAttribute("passkey_auth_options", options);

            _logger.info("Passkey authentication options generated for user: {}", userId != null ? userId : "anonymous");
            return ResponseEntity.ok(new Message<>(Message.SUCCESS, "认证选项生成成功", options));

        } catch (RuntimeException e) {
            _logger.warn("Passkey authentication failed: {}", e.getMessage());
            return ResponseEntity.badRequest()
                    .body(new Message<>(Message.ERROR, e.getMessage()));
        } catch (Exception e) {
            _logger.error("Error beginning Passkey authentication", e);
            return ResponseEntity.internalServerError()
                    .body(new Message<>(Message.ERROR, "生成认证选项失败: " + e.getMessage()));
        }
    }

    @PostMapping("/finish")
    public ResponseEntity<?> finishAuthentication(
            @RequestBody Map<String, Object> request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {

        _logger.debug("Finish Passkey authentication request received");

        try {
            Map<String, Object> result = passkeyManager.finishAuthentication(request);

            if (result != null && Boolean.TRUE.equals(result.get("success"))) {
                String userId = (String) result.get("userId");
                String credentialId = (String) result.get("credentialId");

                LambdaQuery<UserInfo> query = new LambdaQuery<>();
                query.eq(UserInfo::getId, userId);
                query.eq(UserInfo::getStatus, ConstsStatus.ACTIVE);
                UserInfo userInfo = userInfoService.get(query);
                if (userInfo == null) {
                    _logger.error("User not found for userId: {}", userId);
                    return ResponseEntity.badRequest()
                            .body(new Message<>(Message.ERROR, "用户信息不存在"));
                }

                UsernamePasswordAuthenticationToken authenticationToken = createOnlineTicket(userInfo);

                SignPrincipal principal = (SignPrincipal) authenticationToken.getPrincipal();
                String sessionId = principal.getSessionId();

                AuthJwt authJwtObj = authTokenService.genAuthJwt(authenticationToken);
                String authJwt = authJwtObj != null ? authJwtObj.getToken() : null;

                HttpSession httpSession = httpRequest.getSession();
                httpSession.setAttribute("passkey_authenticated", true);
                httpSession.setAttribute("passkey_user_id", userId);
                httpSession.setAttribute("passkey_credential_id", credentialId);
                httpSession.setAttribute("passkey_auth_time", System.currentTimeMillis());

                httpSession.removeAttribute("passkey_auth_options");

                _logger.info("Passkey authentication completed successfully for user: {} ({})", userInfo.getUsername(), userId);

                Map<String, Object> responseData = new java.util.HashMap<>();
                responseData.put("userInfo", userInfo);
                responseData.put("onlineTicket", sessionId);

                if (authJwtObj != null) {
                    responseData.put("id", authJwtObj.getId());
                    responseData.put("username", authJwtObj.getUsername());
                    responseData.put("displayName", authJwtObj.getDisplayName());
                    responseData.put("email", authJwtObj.getEmail());
                    responseData.put("token", authJwtObj.getToken());
                    responseData.put("ticket", authJwtObj.getTicket());
                    responseData.put("authorities", authJwtObj.getAuthorities());
                    responseData.put("passwordSetType", authJwtObj.getPasswordSetType());
                    responseData.put("remeberMe", authJwtObj.getRemeberMe());
                    responseData.put("expiresIn", authJwtObj.getExpiresIn());
                    responseData.put("refreshToken", authJwtObj.getRefreshToken());
                    responseData.put("instId", authJwtObj.getInstId());
                    responseData.put("instName", authJwtObj.getInstName());
                } else {
                    responseData.put("id", userId);
                    responseData.put("username", userInfo.getUsername());
                    responseData.put("displayName", userInfo.getDisplayName());
                    responseData.put("email", userInfo.getEmail());
                    responseData.put("authorities", new ArrayList<>());
                }
                responseData.put("userId", userId);
                responseData.put("authTime", System.currentTimeMillis());

                String redirectUrl = (String) httpSession.getAttribute("redirect_url");
                if (redirectUrl != null) {
                    httpSession.removeAttribute("redirect_url");
                    responseData.put("redirectUrl", redirectUrl);
                    return ResponseEntity.ok(new Message<>(Message.SUCCESS, "Passkey认证成功，即将跳转", responseData));
                } else {
                    responseData.put("redirectUrl", "/index");
                    return ResponseEntity.ok(new Message<>(Message.SUCCESS, "Passkey认证成功", responseData));
                }

            } else {
                _logger.warn("Passkey authentication failed");
                return ResponseEntity.badRequest()
                        .body(new Message<>(Message.ERROR, "Passkey认证失败，请重试"));
            }

        } catch (Exception e) {
            _logger.error("Error finishing Passkey authentication", e);
            return ResponseEntity.internalServerError()
                    .body(new Message<>(Message.ERROR, "认证验证失败: " + e.getMessage()));
        }
    }

    private boolean hasAnyRegisteredPasskeys() {
        try {
            return passkeyManager.hasAnyRegisteredPasskeys();
        } catch (Exception e) {
            _logger.error("Error checking for registered passkeys", e);
            // Fail closed when checking whether any Passkey is registered.
            return false;
        }
    }

    @GetMapping("/status")
    public ResponseEntity<?> getAuthenticationStatus(
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {

        _logger.debug("Get Passkey authentication status request received");

        try {
            HttpSession session = httpRequest.getSession(false);

            Map<String, Object> status = new java.util.HashMap<>();

            if (session != null) {
                Boolean authenticated = (Boolean) session.getAttribute("passkey_authenticated");
                String userId = (String) session.getAttribute("passkey_user_id");
                Long authTime = (Long) session.getAttribute("passkey_auth_time");

                status.put("authenticated", authenticated != null && authenticated);
                status.put("userId", userId);
                status.put("authTime", authTime);

                // Expire Passkey authentication after 30 minutes.
                if (authTime != null) {
                    long currentTime = System.currentTimeMillis();
                    long authDuration = currentTime - authTime;
                    boolean expired = authDuration > 30 * 60 * 1000;

                    status.put("expired", expired);
                    status.put("remainingTime", expired ? 0 : (30 * 60 * 1000 - authDuration));

                    if (expired) {
                        session.removeAttribute("passkey_authenticated");
                        session.removeAttribute("passkey_user_id");
                        session.removeAttribute("passkey_credential_id");
                        session.removeAttribute("passkey_auth_time");

                        status.put("authenticated", false);
                        status.put("userId", null);
                        status.put("authTime", null);
                    }
                } else {
                    status.put("expired", false);
                    status.put("remainingTime", 0);
                }
            } else {
                status.put("authenticated", false);
                status.put("userId", null);
                status.put("authTime", null);
                status.put("expired", false);
                status.put("remainingTime", 0);
            }

            _logger.debug("Passkey authentication status: {}", status.get("authenticated"));
            return ResponseEntity.ok(new Message<>(Message.SUCCESS, "获取状态成功", status));

        } catch (Exception e) {
            _logger.error("Error getting Passkey authentication status", e);
            return ResponseEntity.internalServerError()
                    .body(new Message<>(Message.ERROR, "获取认证状态失败: " + e.getMessage()));
        }
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout(
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {

        _logger.debug("Passkey logout request received");

        try {
            HttpSession session = httpRequest.getSession(false);

            if (session != null) {
                String userId = (String) session.getAttribute("passkey_user_id");

                session.removeAttribute("passkey_authenticated");
                session.removeAttribute("passkey_user_id");
                session.removeAttribute("passkey_credential_id");
                session.removeAttribute("passkey_auth_time");
                session.removeAttribute("passkey_auth_options");

                _logger.info("Passkey logout completed for user: {}", userId);
            }

            return ResponseEntity.ok(new Message<>(Message.SUCCESS, "注销成功"));

        } catch (Exception e) {
            _logger.error("Error during Passkey logout", e);
            return ResponseEntity.internalServerError()
                    .body(new Message<>(Message.ERROR, "注销失败: " + e.getMessage()));
        }
    }

    @PostMapping("/verify")
    public ResponseEntity<?> verifyAuthentication(
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {

        _logger.debug("Verify Passkey authentication request received");

        try {
            HttpSession session = httpRequest.getSession(false);

            if (session == null) {
                return ResponseEntity.badRequest()
                        .body(new Message<>(Message.ERROR, "会话不存在"));
            }

            Boolean authenticated = (Boolean) session.getAttribute("passkey_authenticated");
            String userId = (String) session.getAttribute("passkey_user_id");
            Long authTime = (Long) session.getAttribute("passkey_auth_time");

            if (authenticated == null || !authenticated || userId == null || authTime == null) {
                return ResponseEntity.badRequest()
                        .body(new Message<>(Message.ERROR, "未认证或认证信息不完整"));
            }

            long currentTime = System.currentTimeMillis();
            long authDuration = currentTime - authTime;
            boolean expired = authDuration > 30 * 60 * 1000;

            if (expired) {
                session.removeAttribute("passkey_authenticated");
                session.removeAttribute("passkey_user_id");
                session.removeAttribute("passkey_credential_id");
                session.removeAttribute("passkey_auth_time");

                return ResponseEntity.badRequest()
                        .body(new Message<>(Message.ERROR, "认证已过期"));
            }

            Map<String, Object> result = new java.util.HashMap<>();
            result.put("valid", true);
            result.put("userId", userId);
            result.put("authTime", authTime);
            result.put("remainingTime", 30 * 60 * 1000 - authDuration);

            _logger.debug("Passkey authentication verified for user: {}", userId);
            return ResponseEntity.ok(new Message<>(Message.SUCCESS, "认证有效", result));

        } catch (Exception e) {
            _logger.error("Error verifying Passkey authentication", e);
            return ResponseEntity.internalServerError()
                    .body(new Message<>(Message.ERROR, "验证认证状态失败: " + e.getMessage()));
        }
    }
}
