package cn.tolim.brainid.sso.forwardauth;

import java.util.List;

public record ForwardAuthIdentity(
        String user,
        String userId,
        String instId,
        String email,
        List<String> roles) {
}