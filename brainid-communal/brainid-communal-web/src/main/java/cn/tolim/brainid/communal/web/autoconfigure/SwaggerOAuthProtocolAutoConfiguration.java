package cn.tolim.brainid.communal.web.autoconfigure;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.HeaderParameter;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.parameters.QueryParameter;
import io.swagger.v3.oas.models.parameters.RequestBody;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import org.springdoc.core.customizers.GlobalOpenApiCustomizer;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;

import java.util.ArrayList;
import java.util.List;

@AutoConfiguration
@ConditionalOnProperty(name = "springdoc.api-docs.enabled", havingValue = "true")
public class SwaggerOAuthProtocolAutoConfiguration {

    static final String OAUTH_PATH = ApiVersion.PREFIX + "/authz/oauth/v20";
    static final String TOKEN_PATH = OAUTH_PATH + "/token";
    static final String AUTHORIZE_PATH = OAUTH_PATH + "/authorize";
    static final String TOKEN_REQUEST_SCHEMA = "OAuth2TokenRequest";

    private static final String FORM_URLENCODED = "application/x-www-form-urlencoded";
    private static final String SCHEMA_REF_PREFIX = "#/components/schemas/";

    private static final List<String> GRANT_TYPES = List.of(
            "authorization_code",
            "refresh_token",
            "client_credentials",
            "password",
            "urn:ietf:params:oauth:grant-type:device_code",
            "urn:ietf:params:oauth:grant-type:token-exchange",
            "urn:ietf:params:oauth:grant-type:jwt-bearer",
            "urn:openid:params:grant-type:ciba");

    private static final List<String> TOKEN_PARAMETERS = List.of(
            "grant_type", "code", "redirect_uri", "client_id", "client_secret",
            "refresh_token", "device_code", "subject_token", "subject_token_type",
            "requested_token_type", "audience", "scope", "username", "password",
            "assertion", "client_assertion", "client_assertion_type");

    private static final List<String> AUTHORIZE_PARAMETERS = List.of(
            "client_id", "response_type", "redirect_uri", "scope", "state", "nonce",
            "code_challenge", "code_challenge_method", "request", "request_uri",
            "approval_prompt", "login_hint", "max_age");

    @Bean
    GlobalOpenApiCustomizer oauthProtocolCustomizer() {
        return this::customize;
    }

    void customize(OpenAPI openApi) {
        if (openApi.getPaths() == null || !openApi.getPaths().containsKey(TOKEN_PATH)) {
            return;
        }
        openApi.getComponents().addSchemas(TOKEN_REQUEST_SCHEMA, tokenRequestSchema());
        documentTokenPath(openApi.getPaths().get(TOKEN_PATH));
        documentAuthorizePath(openApi);
    }

    private void documentTokenPath(PathItem tokenPath) {
        Operation get = tokenPath.getGet();
        if (get != null) {
            get.setParameters(tokenQueryParameters());
        }
        Operation post = tokenPath.getPost();
        if (post != null) {
            post.setParameters(List.of(dpopHeader()));
            post.setRequestBody(new RequestBody()
                    .required(true)
                    .content(new Content().addMediaType(FORM_URLENCODED,
                            new MediaType().schema(new Schema<>()
                                    .$ref(SCHEMA_REF_PREFIX + TOKEN_REQUEST_SCHEMA)))));
        }
    }

    private void documentAuthorizePath(OpenAPI openApi) {
        if (openApi.getPaths().containsKey(AUTHORIZE_PATH)) {
            return;
        }
        Operation authorize = new Operation()
                .operationId("oauthAuthorize")
                .summary("OAuth 2.0 / OIDC 授权端点")
                .description("授权码与隐式授权端点，支持 PKCE、PAR(request_uri)、JAR(request) 与 CIBA login_hint。")
                .addTagsItem("OAuth 2.0 认证")
                .responses(new ApiResponses()
                        .addApiResponse("302", new ApiResponse()
                                .description("重定向到登录页或客户端 redirect_uri"))
                        .addApiResponse("400", new ApiResponse()
                                .description("授权请求无效")));
        for (String name : AUTHORIZE_PARAMETERS) {
            authorize.addParametersItem(authorizeParameter(name));
        }
        openApi.getPaths().addPathItem(AUTHORIZE_PATH, new PathItem().get(authorize));
    }

    private List<Parameter> tokenQueryParameters() {
        List<Parameter> parameters = new ArrayList<>();
        for (String name : TOKEN_PARAMETERS) {
            StringSchema schema = new StringSchema();
            if ("grant_type".equals(name)) {
                GRANT_TYPES.forEach(schema::addEnumItem);
            }
            parameters.add(new QueryParameter()
                    .name(name)
                    .required("grant_type".equals(name))
                    .schema(schema));
        }
        parameters.add(dpopHeader());
        return parameters;
    }

    private Parameter authorizeParameter(String name) {
        StringSchema schema = new StringSchema();
        if ("code_challenge_method".equals(name)) {
            schema.addEnumItem("S256");
            schema.addEnumItem("plain");
        }
        return new QueryParameter()
                .name(name)
                .required("client_id".equals(name) || "response_type".equals(name))
                .schema(schema);
    }

    private Parameter dpopHeader() {
        return new HeaderParameter()
                .name("DPoP")
                .description("DPoP proof JWT (RFC 9449)，令牌绑定到 cnf.jkt")
                .schema(new StringSchema());
    }

    private Schema<?> tokenRequestSchema() {
        ObjectSchema schema = new ObjectSchema();
        for (String name : TOKEN_PARAMETERS) {
            StringSchema property = new StringSchema();
            if ("grant_type".equals(name)) {
                GRANT_TYPES.forEach(property::addEnumItem);
            }
            schema.addProperty(name, property);
        }
        schema.addRequiredItem("grant_type");
        return schema;
    }
}