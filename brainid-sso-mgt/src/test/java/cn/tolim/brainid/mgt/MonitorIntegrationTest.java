package cn.tolim.brainid.mgt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;
import cn.tolim.brainid.core.session.error.SessionErrorCodes;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

class MonitorIntegrationTest extends MgtIntegrationTestSupport {

    @Test
    void returnsTheHostMonitorOverviewForAnAuthenticatedSession() throws Exception {
        Session login = login();

        this.mockMvc.perform(get(ApiVersion.path("mgt/monitor/host"))
                        .header(login.tokenName(), login.tokenValue()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.processUptimeSeconds").isNotEmpty())
                .andExpect(jsonPath("$.host.hostname").isNotEmpty())
                .andExpect(jsonPath("$.cpu.totalPercent").isNumber())
                .andExpect(jsonPath("$.trend").isArray());
    }

    @Test
    void returnsTheRedisMonitorOverviewForAnAuthenticatedSession() throws Exception {
        Session login = login();

        this.mockMvc.perform(get(ApiVersion.path("mgt/monitor/redis"))
                        .header(login.tokenName(), login.tokenValue()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.connectedClients").isNumber())
                .andExpect(jsonPath("$.maxClients").isNumber())
                .andExpect(jsonPath("$.usedMemory").isNotEmpty())
                .andExpect(jsonPath("$.commands").isArray())
                .andExpect(jsonPath("$.trend").isArray());
    }

    @Test
    void returnsTheApiRequestBoardForAnAuthenticatedSession() throws Exception {
        Session login = login();

        this.mockMvc.perform(get(ApiVersion.path("mgt/dashboard/overview"))
                        .header(login.tokenName(), login.tokenValue()))
                .andExpect(status().isOk());

        this.mockMvc.perform(get(ApiVersion.path("mgt/monitor/api-requests"))
                        .header(login.tokenName(), login.tokenValue())
                        .queryParam("range", "7d"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.todayRequests").isNotEmpty())
                .andExpect(jsonPath("$.monthRequests").isNotEmpty())
                .andExpect(jsonPath("$.totalRequests").isNotEmpty())
                .andExpect(jsonPath("$.granularity").value("day"))
                .andExpect(jsonPath("$.trend.length()").value(7))
                .andExpect(jsonPath("$.durationBuckets.length()").value(4))
                .andExpect(jsonPath("$.topPaths[?(@.path == '" + ApiVersion.path("mgt/dashboard/overview")
                        + "')].requests").isNotEmpty());
    }

    @Test
    void rejectsUnknownApiRequestBoardRanges() throws Exception {
        Session login = login();

        this.mockMvc.perform(get(ApiVersion.path("mgt/monitor/api-requests"))
                        .header(login.tokenName(), login.tokenValue())
                        .queryParam("range", "quarter"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));
    }

    @Test
    void listsApiRequestLogsAndDeletesOneById() throws Exception {
        Session login = login();

        this.mockMvc.perform(get(ApiVersion.path("mgt/dashboard/overview"))
                        .header(login.tokenName(), login.tokenValue()))
                .andExpect(status().isOk());

        MvcResult listed = this.mockMvc.perform(get(ApiVersion.path("mgt/monitor/api-request-logs"))
                        .header(login.tokenName(), login.tokenValue())
                        .queryParam("path", ApiVersion.path("mgt/dashboard/overview"))
                        .queryParam("sort", "time")
                        .queryParam("page", "1")
                        .queryParam("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.total").isNotEmpty())
                .andExpect(jsonPath("$.items[0].method").value("GET"))
                .andExpect(jsonPath("$.items[0].path").value(ApiVersion.path("mgt/dashboard/overview")))
                .andExpect(jsonPath("$.items[0].adminId").value(String.valueOf(this.accountId)))
                .andReturn();

        String id = this.jsonMapper.readTree(listed.getResponse().getContentAsString())
                .get("items").get(0).get("id").asText();
        this.mockMvc.perform(post(ApiVersion.path("mgt/monitor/api-request-logs/delete"))
                        .header(login.tokenName(), login.tokenValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content("{\"ids\":[\"" + id + "\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value("1"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/monitor/api-request-logs"))
                        .header(login.tokenName(), login.tokenValue())
                        .queryParam("requestId", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value("0"))
                .andExpect(jsonPath("$.items.length()").value(0));
    }

    @Test
    void rejectsInvalidApiRequestLogFilters() throws Exception {
        Session login = login();

        this.mockMvc.perform(get(ApiVersion.path("mgt/monitor/api-request-logs"))
                        .header(login.tokenName(), login.tokenValue())
                        .queryParam("requestId", "not-a-number"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));

        this.mockMvc.perform(post(ApiVersion.path("mgt/monitor/api-request-logs/delete-range"))
                        .header(login.tokenName(), login.tokenValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));
    }

    @Test
    void exportsApiRequestLogsAsCsv() throws Exception {
        Session login = login();

        this.mockMvc.perform(get(ApiVersion.path("mgt/dashboard/overview"))
                        .header(login.tokenName(), login.tokenValue()))
                .andExpect(status().isOk());

        MvcResult exported = this.mockMvc.perform(get(ApiVersion.path("mgt/monitor/api-request-logs/export"))
                        .header(login.tokenName(), login.tokenValue())
                        .queryParam("path", ApiVersion.path("mgt/dashboard/overview")))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "text/csv;charset=UTF-8"))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("attachment")))
                .andReturn();

        String csv = exported.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(csv)
                .startsWith("\uFEFFrequest_id,occurred_at,method,path,status,duration_ms")
                .contains(ApiVersion.path("mgt/dashboard/overview"));
    }

    @Test
    void rejectsAnonymousApiRequestBoardRequests() throws Exception {
        this.mockMvc.perform(get(ApiVersion.path("mgt/monitor/api-requests")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(SessionErrorCodes.LOGIN_REQUIRED));
    }

    @Test
    void listsAndReadsRedisKeys() throws Exception {
        this.redisTemplate.opsForValue().set("board:test:key", "hello");

        Session login = login();

        this.mockMvc.perform(get(ApiVersion.path("mgt/monitor/redis/keys"))
                        .header(login.tokenName(), login.tokenValue())
                        .queryParam("pattern", "board:test:*")
                        .queryParam("count", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keys[0].name").value("board:test:key"))
                .andExpect(jsonPath("$.keys[0].type").value("string"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/monitor/redis/keys/value"))
                        .header(login.tokenName(), login.tokenValue())
                        .queryParam("key", "board:test:key"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("string"))
                .andExpect(jsonPath("$.value").value("hello"));
    }

    @Test
    void createsUpdatesAndDeletesRedisKeys() throws Exception {
        Session login = login();

        this.mockMvc.perform(post(ApiVersion.path("mgt/monitor/redis/keys"))
                        .header(login.tokenName(), login.tokenValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "key", "board:test:crud", "value", "v1", "ttlSeconds", 120))))
                .andExpect(status().isNoContent());

        this.mockMvc.perform(get(ApiVersion.path("mgt/monitor/redis/keys"))
                        .header(login.tokenName(), login.tokenValue())
                        .queryParam("pattern", "board:test:crud")
                        .queryParam("exact", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keys[0].name").value("board:test:crud"))
                .andExpect(jsonPath("$.keys[0].type").value("string"));

        this.mockMvc.perform(put(ApiVersion.path("mgt/monitor/redis/keys/value"))
                        .header(login.tokenName(), login.tokenValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "key", "board:test:crud", "value", "v2"))))
                .andExpect(status().isNoContent());

        this.mockMvc.perform(get(ApiVersion.path("mgt/monitor/redis/keys/value"))
                        .header(login.tokenName(), login.tokenValue())
                        .queryParam("key", "board:test:crud"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.value").value("v2"));

        this.mockMvc.perform(put(ApiVersion.path("mgt/monitor/redis/keys/ttl"))
                        .header(login.tokenName(), login.tokenValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "key", "board:test:crud", "ttlSeconds", -1))))
                .andExpect(status().isNoContent());

        this.mockMvc.perform(delete(ApiVersion.path("mgt/monitor/redis/keys"))
                        .header(login.tokenName(), login.tokenValue())
                        .queryParam("key", "board:test:crud"))
                .andExpect(status().isNoContent());

        this.mockMvc.perform(get(ApiVersion.path("mgt/monitor/redis/keys/value"))
                        .header(login.tokenName(), login.tokenValue())
                        .queryParam("key", "board:test:crud"))
                .andExpect(status().isNotFound());

        this.redisTemplate.opsForValue().set("board:test:batch1", "a");
        this.redisTemplate.opsForValue().set("board:test:batch2", "b");
        this.mockMvc.perform(post(ApiVersion.path("mgt/monitor/redis/keys/delete"))
                        .header(login.tokenName(), login.tokenValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "keys", java.util.List.of("board:test:batch1", "board:test:batch2")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value(2));
    }

    @Test
    void rejectsAnonymousRedisKeyRequests() throws Exception {
        this.mockMvc.perform(get(ApiVersion.path("mgt/monitor/redis/keys")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(SessionErrorCodes.LOGIN_REQUIRED));
        this.mockMvc.perform(get(ApiVersion.path("mgt/monitor/redis/keys/value"))
                        .queryParam("key", "board:test:key"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(SessionErrorCodes.LOGIN_REQUIRED));
    }

    @Test
    void rejectsAnonymousRedisMonitorRequests() throws Exception {
        this.mockMvc.perform(get(ApiVersion.path("mgt/monitor/redis")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(SessionErrorCodes.LOGIN_REQUIRED));
    }

    @Test
    void rejectsAnonymousHostMonitorRequests() throws Exception {
        this.mockMvc.perform(get(ApiVersion.path("mgt/monitor/host")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(SessionErrorCodes.LOGIN_REQUIRED));
    }
}