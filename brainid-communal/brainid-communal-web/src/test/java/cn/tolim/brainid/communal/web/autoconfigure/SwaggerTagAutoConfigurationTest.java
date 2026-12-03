package cn.tolim.brainid.communal.web.autoconfigure;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.tags.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SwaggerTagAutoConfigurationTest {

    @Test
    void translatesGeneratedControllerTagsToChinese() {
        Operation operation = new Operation()
                .operationId("listAccounts")
                .addTagsItem("accounts-controller")
                .addTagsItem("unknown-controller");
        OpenAPI openApi = new OpenAPI()
                .path("/accounts", new PathItem().get(operation))
                .addTagsItem(new Tag().name("adapter-controller"));

        new SwaggerTagAutoConfiguration().chineseTagCustomizer().customise(openApi);

        assertThat(operation.getTags()).containsExactly("账户", "unknown-controller");
        assertThat(openApi.getTags()).extracting(Tag::getName).containsExactly("适配器");
    }
}
