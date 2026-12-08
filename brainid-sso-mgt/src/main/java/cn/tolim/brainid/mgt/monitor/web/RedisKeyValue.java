package cn.tolim.brainid.mgt.monitor.web;

public record RedisKeyValue(String key, String type, long ttlSeconds, String value) {
}