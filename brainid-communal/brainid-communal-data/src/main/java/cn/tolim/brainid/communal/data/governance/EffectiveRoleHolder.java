package cn.tolim.brainid.communal.data.governance;

import java.util.Set;

public record EffectiveRoleHolder(String userId, String username, String displayName,
                                  Set<String> roleIds) {
}