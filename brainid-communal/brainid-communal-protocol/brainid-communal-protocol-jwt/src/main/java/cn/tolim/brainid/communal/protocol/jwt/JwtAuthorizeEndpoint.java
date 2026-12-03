package cn.tolim.brainid.communal.protocol.jwt;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.authentication.core.condition.ConditionalOnProtocolEndpoints;
import cn.tolim.brainid.communal.authentication.core.web.AuthorizationUtils;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.core.constant.web.ConstsBoolean;
import cn.tolim.brainid.communal.core.constant.web.ContentType;
import cn.tolim.brainid.communal.core.util.reflect.Instance;
import cn.tolim.brainid.communal.crypto.jose.JWKSetKeyStore;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.entity.AppsJwtDetails;
import cn.tolim.brainid.communal.data.apps.service.AppsJwtDetailsService;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.protocol.authorize.endpoint.AbstractAuthorizeAdapter;
import cn.tolim.brainid.communal.protocol.authorize.endpoint.AuthorizeBaseEndpoint;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.beanutils.BeanUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.ModelAndView;

import java.lang.reflect.InvocationTargetException;

@Tag(name = "2-5-JWT令牌接口")
@ConditionalOnProtocolEndpoints
@Controller
public class JwtAuthorizeEndpoint extends AuthorizeBaseEndpoint {

    static final Logger _logger = LoggerFactory.getLogger(JwtAuthorizeEndpoint.class);

    @Autowired
    AppsJwtDetailsService jwtDetailsService;

    @Operation(summary = "JWT应用ID认证接口", description = "应用ID")
    @GetMapping(ApiVersion.PREFIX + "/authz/jwt/{id}")
    public ModelAndView authorize(
            HttpServletRequest request,
            HttpServletResponse response,
            @PathVariable String id,
            @CurrentUser UserInfo currentUser) {
        ModelAndView modelAndView = new ModelAndView();
        Apps application = getApp(id);
        if (!canAccessApplication(application)) {
            return applicationAccessRefusedView(application);
        }
        AppsJwtDetails jwtDetails = jwtDetailsService.get(application.getId(), true);
        _logger.debug("jwtDetails {}", jwtDetails);
        jwtDetails.setAdapter(application.getAdapter());
        jwtDetails.setIsAdapter(application.getIsAdapter());

        AbstractAuthorizeAdapter adapter;
        if (ConstsBoolean.isTrue(jwtDetails.getIsAdapter())) {
            Object jwtAdapter = Instance.newInstance(jwtDetails.getAdapter());
            try {
                BeanUtils.setProperty(jwtAdapter, "jwtDetails", jwtDetails);
            } catch (IllegalAccessException | InvocationTargetException e) {
                _logger.error("setProperty error . ", e);
            }
            adapter = (AbstractAuthorizeAdapter) jwtAdapter;
        } else {
            adapter = new JwtAdapter(jwtDetails);
        }

        adapter.setPrincipal(AuthorizationUtils.getPrincipal());

        adapter.generateInfo();
        adapter.sign(null, jwtDetails.getSignatureKey(), jwtDetails.getSignature());
        if (StringUtils.isNotBlank(jwtDetails.getAlgorithm())
                && !"none".equalsIgnoreCase(jwtDetails.getAlgorithm())) {
            adapter.encrypt(null, jwtDetails.getAlgorithmKey(), jwtDetails.getAlgorithm());
        }

        return adapter.authorize(modelAndView);
    }

    @Operation(summary = "JWT JWK元数据接口", description = "参数brainid_metadata_APPID")
    @GetMapping(value = ApiVersion.PREFIX + "/metadata/jwt/" + WebConstants.BRAINID_METADATA_PREFIX + "{appid}.{mediaType}")
    @ResponseBody
    public String metadata(HttpServletRequest request,
                           HttpServletResponse response,
                           @PathVariable("appid") String appId,
                           @PathVariable String mediaType) {
        AppsJwtDetails jwtDetails = jwtDetailsService.get(appId, true);
        if (jwtDetails != null) {
            String jwkSetString = "";
            if (!"none".equalsIgnoreCase(jwtDetails.getSignature())) {
                jwkSetString = jwtDetails.getSignatureKey();
            }
            if (!"none".equalsIgnoreCase(jwtDetails.getAlgorithm())) {
                if (StringUtils.isBlank(jwkSetString)) {
                    jwkSetString = jwtDetails.getAlgorithmKey();
                } else {
                    jwkSetString = jwkSetString + "," + jwtDetails.getAlgorithmKey();
                }
            }

            JWKSetKeyStore jwkSetKeyStore = new JWKSetKeyStore("{\"keys\": [" + jwkSetString + "]}");
            if (StringUtils.isNotBlank(mediaType)
                    && "xml".equalsIgnoreCase(mediaType)) {
                response.setContentType(ContentType.APPLICATION_XML_UTF8);
            } else {
                response.setContentType(ContentType.APPLICATION_JSON_UTF8);
            }
            return jwkSetKeyStore.toString(mediaType);

        }
        return appId + " not exist. \n" + WebContext.version();
    }
}
