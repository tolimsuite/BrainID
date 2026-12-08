package cn.tolim.brainid.synchronizer.dingtalk.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;

import cn.tolim.brainid.synchronizer.dingtalk.model.DingTalkTopUser;
import cn.tolim.brainid.synchronizer.dingtalk.error.DingTalkApiException;
import cn.tolim.brainid.synchronizer.dingtalk.error.DingTalkResponseException;
import cn.tolim.brainid.synchronizer.dingtalk.error.DingTalkTokenException;
import cn.tolim.brainid.synchronizer.dingtalk.error.DingTalkTransportException;
import cn.tolim.brainid.synchronizer.dingtalk.model.DingTalkDepartment;
import cn.tolim.brainid.synchronizer.dingtalk.model.DingTalkUserPage;
import cn.tolim.brainid.synchronizer.dingtalk.model.DingTalkUserQuery;
import cn.tolim.brainid.synchronizer.dingtalk.token.DingTalkAccessToken;
import cn.tolim.brainid.synchronizer.dingtalk.token.DingTalkTokenSource;
import cn.tolim.brainid.synchronizer.dingtalk.token.StubDingTalkTokenSource;
import org.junit.jupiter.api.Test;

class TopDingTalkDirectoryClientTest {

    private static final String BASE_URL = "https://oapi.dingtalk.com";

    @Test
    void requestsSubDepartmentsOfParentDepartment() {
        RecordingDingTalkTopTransport transport = new RecordingDingTalkTopTransport()
                .respond(200, """
                        {"errcode":0,"errmsg":"ok","result":[
                          {"dept_id":2,"name":"Engineering"},
                          {"dept_id":3,"name":"Sales"}
                        ]}
                        """);

        List<DingTalkDepartment> departments = client(transport).listSubDepartments(1);

        assertThat(departments)
                .extracting(DingTalkDepartment::departmentId)
                .containsExactly(2L, 3L);
        RecordingDingTalkTopTransport.RecordedRequest request = transport.onlyRequest();
        assertThat(request.url()).isEqualTo(
                BASE_URL + "/topapi/v2/department/listsub?access_token=stub-token-1");
        assertThat(request.body()).isEqualTo("{\"dept_id\":1}");
    }

    @Test
    void requestsUsersOfDepartmentPage() {
        RecordingDingTalkTopTransport transport = new RecordingDingTalkTopTransport()
                .respond(200, """
                        {"errcode":0,"errmsg":"ok","result":{"has_more":true,"next_cursor":20,"list":[
                          {"userid":"user-1","unionid":"union-1","name":"Alice","email":"alice@example.com",
                           "mobile":"13800000000","active":true},
                          {"userid":"user-2","name":"Bob","active":false}
                        ]}}
                        """);

        DingTalkUserPage page = client(transport).listDepartmentUsers(
                new DingTalkUserQuery(5, 10, 25, "zh_CN", "custom"));

        assertThat(page.hasMore()).isTrue();
        assertThat(page.nextCursor()).isEqualTo(20L);
        assertThat(page.users()).containsExactly(
                new DingTalkTopUser(
                        "user-1", "union-1", "Alice", "alice@example.com", "13800000000", Boolean.TRUE),
                new DingTalkTopUser("user-2", null, "Bob", null, null, Boolean.FALSE));
        RecordingDingTalkTopTransport.RecordedRequest request = transport.onlyRequest();
        assertThat(request.url()).isEqualTo(
                BASE_URL + "/topapi/v2/user/list?access_token=stub-token-1");
        assertThat(request.body()).isEqualTo(
                "{\"dept_id\":5,\"cursor\":10,\"size\":25,\"language\":\"zh_CN\","
                        + "\"order_field\":\"custom\"}");
    }

    @Test
    void reportsLastPageWithoutNextCursor() {
        RecordingDingTalkTopTransport transport = new RecordingDingTalkTopTransport()
                .respond(200, """
                        {"errcode":0,"errmsg":"ok","result":{"has_more":false,"list":[]}}
                        """);

        DingTalkUserPage page = client(transport).listDepartmentUsers(
                new DingTalkUserQuery(1, 0, 100, "zh_CN", "custom"));

        assertThat(page.hasMore()).isFalse();
        assertThat(page.nextCursor()).isZero();
        assertThat(page.users()).isEmpty();
    }

    @Test
    void acceptsTextualHasMoreAndNextCursor() {
        RecordingDingTalkTopTransport transport = new RecordingDingTalkTopTransport()
                .respond(200, """
                        {"errcode":0,"errmsg":"ok","result":{"has_more":"true","next_cursor":"30","list":[]}}
                        """);

        DingTalkUserPage page = client(transport).listDepartmentUsers(
                new DingTalkUserQuery(1, 0, 100, "zh_CN", "custom"));

        assertThat(page.hasMore()).isTrue();
        assertThat(page.nextCursor()).isEqualTo(30L);
    }

    @Test
    void surfacesErrcodeAndErrmsgWithoutToken() {
        RecordingDingTalkTopTransport transport = new RecordingDingTalkTopTransport()
                .respond(200, """
                        {"errcode":60003,"errmsg":"department not found","request_id":"r-1"}
                        """);

        assertThatThrownBy(() -> client(transport).listSubDepartments(99))
                .isInstanceOfSatisfying(DingTalkApiException.class, error -> {
                    assertThat(error.errcode()).isEqualTo(60003);
                    assertThat(error.errmsg()).isEqualTo("department not found");
                    assertThat(error.tokenError()).isFalse();
                    assertThat(error.getMessage()).doesNotContain("stub-token-1");
                });
    }

    @Test
    void refreshesTokenAndRetriesAfterUnauthorized() {
        RecordingDingTalkTopTransport transport = new RecordingDingTalkTopTransport()
                .respond(401, "")
                .respond(200, """
                        {"errcode":0,"errmsg":"ok","result":[]}
                        """);
        StubDingTalkTokenSource tokenSource = tokenSource("stub-token-1", "stub-token-2");

        List<DingTalkDepartment> departments =
                new TopDingTalkDirectoryClient(transport, tokenSource, BASE_URL).listSubDepartments(1);

        assertThat(departments).isEmpty();
        assertThat(transport.requests()).hasSize(2);
        assertThat(transport.requests().get(0).url()).contains("access_token=stub-token-1");
        assertThat(transport.requests().get(1).url()).contains("access_token=stub-token-2");
        assertThat(tokenSource.invalidated()).extracting(DingTalkAccessToken::value)
                .containsExactly("stub-token-1");
    }

    @Test
    void refreshesTokenAndRetriesAfterTokenErrcode() {
        RecordingDingTalkTopTransport transport = new RecordingDingTalkTopTransport()
                .respond(200, """
                        {"errcode":40014,"errmsg":"invalid access_token"}
                        """)
                .respond(200, """
                        {"errcode":0,"errmsg":"ok","result":[]}
                        """);
        StubDingTalkTokenSource tokenSource = tokenSource("stub-token-1", "stub-token-2");

        List<DingTalkDepartment> departments =
                new TopDingTalkDirectoryClient(transport, tokenSource, BASE_URL).listSubDepartments(1);

        assertThat(departments).isEmpty();
        assertThat(transport.requests()).hasSize(2);
        assertThat(transport.requests().get(1).url()).contains("access_token=stub-token-2");
        assertThat(tokenSource.invalidated()).extracting(DingTalkAccessToken::value)
                .containsExactly("stub-token-1");
    }

    @Test
    void failsWhenRefreshedTokenIsRejectedWithUnauthorized() {
        RecordingDingTalkTopTransport transport = new RecordingDingTalkTopTransport()
                .respond(401, "")
                .respond(401, "");
        StubDingTalkTokenSource tokenSource = tokenSource("stub-token-1", "stub-token-2");

        assertThatThrownBy(() -> new TopDingTalkDirectoryClient(transport, tokenSource, BASE_URL)
                .listSubDepartments(1))
                .isInstanceOf(DingTalkTokenException.class)
                .hasMessageContaining("HTTP status 401")
                .hasMessageNotContaining("stub-token-1");
        assertThat(tokenSource.invalidated()).extracting(DingTalkAccessToken::value)
                .containsExactly("stub-token-1", "stub-token-2");
    }

    @Test
    void failsWhenRefreshedTokenIsRejectedWithTokenErrcode() {
        RecordingDingTalkTopTransport transport = new RecordingDingTalkTopTransport()
                .respond(200, """
                        {"errcode":42001,"errmsg":"access_token timed out"}
                        """)
                .respond(200, """
                        {"errcode":42001,"errmsg":"access_token timed out"}
                        """);
        StubDingTalkTokenSource tokenSource = tokenSource("stub-token-1", "stub-token-2");

        assertThatThrownBy(() -> new TopDingTalkDirectoryClient(transport, tokenSource, BASE_URL)
                .listSubDepartments(1))
                .isInstanceOfSatisfying(DingTalkApiException.class, error -> {
                    assertThat(error.errcode()).isEqualTo(42001);
                    assertThat(error.tokenError()).isTrue();
                });
        assertThat(tokenSource.invalidated()).hasSize(2);
    }

    @Test
    void failsOnNonSuccessHttpStatusWithoutResponseBody() {
        RecordingDingTalkTopTransport transport = new RecordingDingTalkTopTransport()
                .respond(500, "internal-error-body");

        assertThatThrownBy(() -> client(transport).listSubDepartments(1))
                .isInstanceOf(DingTalkTransportException.class)
                .hasMessageContaining("HTTP status 500")
                .hasMessageNotContaining("internal-error-body");
    }

    @Test
    void failsOnUnreadableResponseBody() {
        RecordingDingTalkTopTransport transport = new RecordingDingTalkTopTransport()
                .respond(200, "not-json");

        assertThatThrownBy(() -> client(transport).listSubDepartments(1))
                .isInstanceOf(DingTalkResponseException.class)
                .hasMessageContaining("unreadable response body");
    }

    @Test
    void failsWhenErcodeIsMissing() {
        RecordingDingTalkTopTransport transport = new RecordingDingTalkTopTransport()
                .respond(200, """
                        {"errmsg":"ok","result":[]}
                        """);

        assertThatThrownBy(() -> client(transport).listSubDepartments(1))
                .isInstanceOf(DingTalkResponseException.class)
                .hasMessageContaining("is missing errcode");
    }

    @Test
    void failsWhenResultIsMissing() {
        RecordingDingTalkTopTransport transport = new RecordingDingTalkTopTransport()
                .respond(200, """
                        {"errcode":0,"errmsg":"ok"}
                        """);

        assertThatThrownBy(() -> client(transport).listSubDepartments(1))
                .isInstanceOf(DingTalkResponseException.class)
                .hasMessageContaining("is missing result");
    }

    @Test
    void failsWhenUserListIsMissing() {
        RecordingDingTalkTopTransport transport = new RecordingDingTalkTopTransport()
                .respond(200, """
                        {"errcode":0,"errmsg":"ok","result":{"has_more":false}}
                        """);

        assertThatThrownBy(() -> client(transport).listDepartmentUsers(
                new DingTalkUserQuery(1, 0, 100, "zh_CN", "custom")))
                .isInstanceOf(DingTalkResponseException.class)
                .hasMessageContaining("missing the user list");
    }

    @Test
    void failsWhenHasMoreIsNotBoolean() {
        RecordingDingTalkTopTransport transport = new RecordingDingTalkTopTransport()
                .respond(200, """
                        {"errcode":0,"errmsg":"ok","result":{"has_more":"yes","list":[]}}
                        """);

        assertThatThrownBy(() -> client(transport).listDepartmentUsers(
                new DingTalkUserQuery(1, 0, 100, "zh_CN", "custom")))
                .isInstanceOf(DingTalkResponseException.class)
                .hasMessageContaining("has_more")
                .hasMessageContaining("is not a boolean");
    }

    @Test
    void failsWhenDepartmentIdIsNotNumeric() {
        RecordingDingTalkTopTransport transport = new RecordingDingTalkTopTransport()
                .respond(200, """
                        {"errcode":0,"errmsg":"ok","result":[{"dept_id":"not-a-number"}]}
                        """);

        assertThatThrownBy(() -> client(transport).listSubDepartments(1))
                .isInstanceOf(DingTalkResponseException.class)
                .hasMessageContaining("dept_id")
                .hasMessageContaining("is not an integer");
    }

    private static TopDingTalkDirectoryClient client(DingTalkTopTransport transport) {
        return new TopDingTalkDirectoryClient(
                transport, tokenSource("stub-token-1"), BASE_URL);
    }

    private static StubDingTalkTokenSource tokenSource(String... values) {
        DingTalkAccessToken[] tokens = new DingTalkAccessToken[values.length];
        for (int i = 0; i < values.length; i++) {
            tokens[i] = new DingTalkAccessToken(values[i], Instant.parse("2030-01-01T00:00:00Z"));
        }
        return new StubDingTalkTokenSource(tokens);
    }
}