package cn.tolim.brainid.mgt.monitor.web;

public record RedisKeyInfo(String name, String type, long ttlSeconds) {
}