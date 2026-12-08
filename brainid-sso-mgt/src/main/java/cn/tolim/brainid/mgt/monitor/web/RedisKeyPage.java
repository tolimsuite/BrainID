package cn.tolim.brainid.mgt.monitor.web;

import java.util.List;

public record RedisKeyPage(String cursor, boolean finished, List<RedisKeyInfo> keys) {
}