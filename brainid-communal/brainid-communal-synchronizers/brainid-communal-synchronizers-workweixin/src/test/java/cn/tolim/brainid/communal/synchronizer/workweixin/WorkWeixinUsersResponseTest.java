package cn.tolim.brainid.communal.synchronizer.workweixin;

import cn.tolim.brainid.communal.core.util.codec.JsonUtils;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class WorkWeixinUsersResponseTest {

    @Test
    void deserializesUserListAndPrimaryDepartment() {
        String json = """
                {
                  "errcode": 0,
                  "userlist": [
                    {
                      "userid": "u-1",
                      "name": "Alice",
                      "email": "alice@example.com",
                      "mobile": "13800000000",
                      "department": [1, 2],
                      "main_department": 1,
                      "status": 1
                    }
                  ]
                }
                """;

        WorkWeixinUsersResponse response = JsonUtils.stringToObject(json, WorkWeixinUsersResponse.class);

        assertThat(response.getErrcode()).isZero();
        assertThat(response.getUserlist()).singleElement().satisfies(user -> {
            assertThat(user.getUserid()).isEqualTo("u-1");
            assertThat(user.getName()).isEqualTo("Alice");
            assertThat(user.getDepartment()).containsExactly(1L, 2L);
            assertThat(user.getMain_department()).isEqualTo(1L);
        });
    }
}
