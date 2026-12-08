package cn.tolim.brainid.synchronizer.dingtalk.model;

public record DingTalkTopUser(
        String userId,
        String unionId,
        String name,
        String email,
        String mobile,
        Boolean active) {
}