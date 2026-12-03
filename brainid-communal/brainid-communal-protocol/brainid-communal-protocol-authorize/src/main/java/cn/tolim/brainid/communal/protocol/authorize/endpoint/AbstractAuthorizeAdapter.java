package cn.tolim.brainid.communal.protocol.authorize.endpoint;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.core.constant.web.ConstsBoolean;
import cn.tolim.brainid.communal.crypto.cert.CertSigner;
import cn.tolim.brainid.communal.crypto.codec.Base64Utils;
import cn.tolim.brainid.communal.crypto.keystore.KeyStoreLoader;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.crypto.signature.ReciprocalUtils;
import cn.tolim.brainid.communal.data.account.entity.Accounts;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.apache.commons.codec.binary.Hex;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.web.servlet.ModelAndView;

import java.nio.charset.StandardCharsets;

public abstract class AbstractAuthorizeAdapter {
    static final Logger _logger = LoggerFactory.getLogger(AbstractAuthorizeAdapter.class);

    protected Apps app;

    protected UserInfo userInfo;

    protected Accounts account;

    protected SignPrincipal principal;

    public static String getValueByUserAttr(UserInfo userInfo, String userAttr) {
        String value = "";
        if (StringUtils.isBlank(userAttr)) {
            value = userInfo.getUsername();
        } else if ("username".equalsIgnoreCase(userAttr)) {
            value = userInfo.getUsername();
        } else if ("userId".equalsIgnoreCase(userAttr)) {
            value = userInfo.getId();
        } else if ("email".equalsIgnoreCase(userAttr)) {
            value = userInfo.getEmail();
        } else if ("mobile".equalsIgnoreCase(userAttr)) {
            value = userInfo.getMobile();
        } else if ("workEmail".equalsIgnoreCase(userAttr)) {
            value = userInfo.getWorkEmail();
        } else if ("windowsAccount".equalsIgnoreCase(userAttr)) {
            value = userInfo.getWindowsAccount();
        } else if ("employeeNumber".equalsIgnoreCase(userAttr)) {
            value = userInfo.getEmployeeNumber();
        } else {
            value = userInfo.getId();
        }

        if (StringUtils.isBlank(value)) {
            value = userInfo.getUsername();
        }

        return value;
    }

    protected String resolveAuthorizeView(String configuredView, String defaultView) {
        if (StringUtils.isBlank(configuredView)) {
            return defaultView;
        }
        String candidate = "authorize/" + configuredView;
        if (!configuredView.matches("[A-Za-z0-9_-]+(/[A-Za-z0-9_-]+)*")
                || !new ClassPathResource("templates/views/" + candidate + ".ftl").exists()) {
            _logger.warn("Ignoring unavailable or unsafe authorize view {}", candidate);
            return defaultView;
        }
        return candidate;
    }

    public abstract Object generateInfo();

    public ModelAndView authorize(ModelAndView modelAndView) {
        return modelAndView;
    }

    public Object sign(Object data, String signatureKey, String signature) {
        if (ConstsBoolean.isTrue(app.getIsSignature())) {
            KeyStoreLoader keyStoreLoader = WebContext.getBean("keyStoreLoader", KeyStoreLoader.class);
            try {
                byte[] signData = CertSigner.sign(data.toString().getBytes(StandardCharsets.UTF_8),
                        keyStoreLoader.getKeyStore(), keyStoreLoader.getAlias(),
                        keyStoreLoader.getKeystorePassword());

                return Base64Utils.base64UrlEncode(data.toString().getBytes(StandardCharsets.UTF_8))
                        + "." + Base64Utils.base64UrlEncode(signData);
            } catch (Exception e) {
                _logger.error("Unable to sign authorization data", e);
                throw new IllegalStateException("Unable to sign authorization data", e);
            }

        } else {
            _logger.debug("data not need sign .");
            return data;
        }
    }

    public Object encrypt(Object data, String algorithmKey, String algorithm) {

        algorithmKey = PasswordReciprocal.getInstance().decoder(algorithmKey);
        _logger.debug("algorithm : {}", algorithm);
        data = new String(Hex.encodeHex(data.toString().getBytes(StandardCharsets.UTF_8)));
        byte[] encodeData = ReciprocalUtils.encode(data.toString(), algorithmKey, algorithm);
        String tokenString = Base64Utils.base64UrlEncode(encodeData);

        return tokenString;
    }

    public String serialize() {
        return "";
    }

    ;

    public void setPrincipal(SignPrincipal principal) {
        this.principal = principal;
        this.userInfo = principal.getUserInfo();
    }

    public void setApp(Apps app) {
        this.app = app;
    }

    public void setAccount(Accounts account) {
        this.account = account;
    }

}
