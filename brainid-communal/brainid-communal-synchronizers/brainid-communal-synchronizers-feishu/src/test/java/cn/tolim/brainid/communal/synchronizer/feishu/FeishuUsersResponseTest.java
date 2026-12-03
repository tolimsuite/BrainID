package cn.tolim.brainid.communal.synchronizer.feishu;

import cn.tolim.brainid.communal.core.util.codec.JsonUtils;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FeishuUsersResponseTest {

    @Test
    void deserializesUserPageAndNestedFields() {
        String json = """
                {
                  "code": 0,
                  "data": {
                    "has_more": true,
                    "page_token": "next-page",
                    "items": [
                      {
                        "user_id": "u-1",
                        "name": "Alice",
                        "email": "alice@example.com",
                        "mobile": "13800000000"
                      }
                    ]
                  }
                }
                """;

        FeishuUsersResponse response = JsonUtils.stringToObject(json, FeishuUsersResponse.class);

        assertThat(response.getCode()).isZero();
        assertThat(response.getData().isHas_more()).isTrue();
        assertThat(response.getData().getPage_token()).isEqualTo("next-page");
        assertThat(response.getData().getItems()).singleElement().satisfies(user -> {
            assertThat(user.getUser_id()).isEqualTo("u-1");
            assertThat(user.getName()).isEqualTo("Alice");
            assertThat(user.getEmail()).isEqualTo("alice@example.com");
        });
    }
}
