package cn.tolim.brainid.communal.web.autoconfigure;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.parameters.QueryParameter;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SwaggerOAuthProtocolAutoConfigurationTest {

    @Test
    void documentsAuthorizeAndTokenEndpoints() {
        Operation get = new Operation()
                .operationId("getAuthzOauthV20Token")
                .addParametersItem(new QueryParameter().name("parameters"));
        Operation post = new Operation()
                .operationId("postAuthzOauthV20Token")
                .addParametersItem(new QueryParameter().name("parameters"));
        OpenAPI openApi = new OpenAPI()
                .components(new Components())
                .path(SwaggerOAuthProtocolAutoConfiguration.TOKEN_PATH,
                        new PathItem().get(get).post(post));

        new SwaggerOAuthProtocolAutoConfiguration().oauthProtocolCustomizer().customise(openApi);

        Operation authorize = openApi.getPaths()
                .get(SwaggerOAuthProtocolAutoConfiguration.AUTHORIZE_PATH)
                .getGet();
        assertThat(authorize.getOperationId()).isEqualTo("oauthAuthorize");
        assertThat(authorize.getTags()).containsExactly("OAuth 2.0 认证");
        assertThat(authorize.getParameters()).extracting(Parameter::getName)
                .contains("client_id", "response_type", "request", "request_uri",
                        "code_challenge");
        assertThat(parameter(authorize, "client_id").getRequired()).isTrue();
        assertThat(enumValues(parameter(authorize, "code_challenge_method").getSchema()))
                .containsExactly("S256", "plain");
        assertThat(authorize.getResponses()).containsKeys("302", "400");

        assertThat(get.getParameters()).extracting(Parameter::getName)
                .doesNotContain("parameters")
                .contains("grant_type", "DPoP");
        assertThat(parameter(get, "grant_type").getRequired()).isTrue();

        Schema<?> tokenRequest = post.getRequestBody().getContent()
                .get("application/x-www-form-urlencoded").getSchema();
        assertThat(tokenRequest.get$ref())
                .isEqualTo("#/components/schemas/OAuth2TokenRequest");
        assertThat(post.getParameters()).extracting(Parameter::getName)
                .containsExactly("DPoP");

        ObjectSchema schema = (ObjectSchema) openApi.getComponents().getSchemas()
                .get(SwaggerOAuthProtocolAutoConfiguration.TOKEN_REQUEST_SCHEMA);
        assertThat(schema.getRequired()).containsExactly("grant_type");
        assertThat(schema.getProperties()).containsKeys("grant_type", "code",
                "subject_token", "subject_token_type", "requested_token_type");
        assertThat(((Schema<?>) schema.getProperties().get("grant_type")).getEnum())
                .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.LIST)
                .contains("urn:ietf:params:oauth:grant-type:token-exchange",
                        "urn:ietf:params:oauth:grant-type:device_code",
                        "urn:openid:params:grant-type:ciba");
    }

    @Test
    void leavesApplicationsWithoutTheOAuthTokenEndpointUntouched() {
        OpenAPI openApi = new OpenAPI().components(new Components());

        new SwaggerOAuthProtocolAutoConfiguration().oauthProtocolCustomizer().customise(openApi);

        assertThat(openApi.getPaths()).isNull();
        assertThat(openApi.getComponents().getSchemas()).isNull();
    }

    private Parameter parameter(Operation operation, String name) {
        return operation.getParameters().stream()
                .filter(parameter -> name.equals(parameter.getName()))
                .findFirst()
                .orElseThrow();
    }

    @SuppressWarnings("unchecked")
    private List<String> enumValues(Schema<?> schema) {
        return (List<String>) schema.getEnum();
    }
}