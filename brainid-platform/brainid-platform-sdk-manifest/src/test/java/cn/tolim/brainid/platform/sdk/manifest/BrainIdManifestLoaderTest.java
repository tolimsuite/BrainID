package cn.tolim.brainid.platform.sdk.manifest;

import cn.tolim.brainid.platform.sdk.manifest.model.BrainIdManifest;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BrainIdManifestLoaderTest {

    private final BrainIdManifestLoader loader = new BrainIdManifestLoader();

    @Test
    void yamlManifestIsLoadedAndValidated() {
        BrainIdManifest manifest = loader.loadYaml("""
                appId: order
                appName: Order
                version: "1"
                apiPermissions:
                  - code: api:order:read
                    name: Read orders
                    method: GET
                    path: /api/orders
                menuPermissions:
                  - code: menu:order
                    name: Orders
                    path: /orders
                buttonPermissions:
                  - code: feature:order:refund
                    name: Refund order
                    parent: menu:order
                dataPermissions:
                  - code: dataset:order
                    name: Order dataset
                    dataset: order
                    actions:
                      - read
                      - export
                    fields:
                      - owner_id
                      - department_id
                      - phone
                """);

        assertThat(manifest.appId()).isEqualTo("order");
        assertThat(manifest.appName()).isEqualTo("Order");
        assertThat(manifest.apiPermissions()).singleElement()
                .satisfies(permission -> {
                    assertThat(permission.code()).isEqualTo("api:order:read");
                    assertThat(permission.method()).isEqualTo("GET");
                    assertThat(permission.path()).isEqualTo("/api/orders");
                });
        assertThat(manifest.menuPermissions()).singleElement()
                .satisfies(menu -> assertThat(menu.code()).isEqualTo("menu:order"));
        assertThat(manifest.buttonPermissions()).singleElement()
                .satisfies(button -> assertThat(button.parent()).isEqualTo("menu:order"));
        assertThat(manifest.dataPermissions()).singleElement()
                .satisfies(data -> {
                    assertThat(data.code()).isEqualTo("dataset:order");
                    assertThat(data.dataset()).isEqualTo("order");
                    assertThat(data.actions()).containsExactly("read", "export");
                    assertThat(data.fields()).containsExactly(
                            "owner_id", "department_id", "phone");
                });
    }

    @Test
    void jsonManifestIsLoaded() {
        BrainIdManifest manifest = loader.loadJson("""
                {
                  "appId": "order",
                  "appName": "Order",
                  "apiPermissions": [
                    {
                      "code": "api:order:read",
                      "name": "Read orders",
                      "method": "GET",
                      "path": "/api/orders"
                    }
                  ]
                }
                """);

        assertThat(manifest.apiPermissions()).singleElement()
                .satisfies(permission -> assertThat(permission.code())
                        .isEqualTo("api:order:read"));
    }

    @Test
    void duplicatePermissionIsRejected() {
        assertThatThrownBy(() -> loader.loadYaml("""
                appId: order
                appName: Order
                apiPermissions:
                  - code: api:order:read
                    name: Read
                    method: GET
                    path: /api/orders
                  - code: api:order:read
                    name: Read again
                    method: GET
                    path: /api/orders
                """))
                .isInstanceOf(BrainIdManifestException.class)
                .hasMessageContaining("duplicated");
    }

    @Test
    void buttonParentMustExist() {
        assertThatThrownBy(() -> loader.loadYaml("""
                appId: order
                appName: Order
                buttonPermissions:
                  - code: feature:order:refund
                    name: Refund
                    parent: menu:missing
                """))
                .isInstanceOf(BrainIdManifestException.class)
                .hasMessageContaining("button parent");
    }

    @Test
    void dataFieldMustBeLowerSnakeCase() {
        assertThatThrownBy(() -> loader.loadYaml("""
                appId: order
                appName: Order
                dataPermissions:
                  - code: dataset:order
                    name: Order dataset
                    dataset: order
                    actions: [read]
                    fields: [ownerId]
                """))
                .isInstanceOf(BrainIdManifestException.class)
                .hasMessageContaining("data field");
    }
}
