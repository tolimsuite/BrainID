package cn.tolim.brainid.communal.data.syncclient;

import java.util.List;

public record ScimGroupSource(
        String id,
        String displayName,
        List<ScimGroupMemberSource> members) {
}