package cn.tolim.brainid.mgt.user.service;

import java.util.List;
import java.util.Map;

import cn.tolim.brainid.mgt.user.persistence.UserAdminMapper.UserAccountRow;
import cn.tolim.brainid.mgt.user.persistence.UserAdminMapper.UserBindingRow;
import cn.tolim.brainid.mgt.user.persistence.UserAdminMapper.UserLoginRow;
import cn.tolim.brainid.mgt.user.web.UserBindingView;
import cn.tolim.brainid.mgt.user.web.UserLoginRecord;
import cn.tolim.brainid.mgt.user.web.UserSummary;

final class UserViews {

    private UserViews() {
    }

    static UserSummary summary(UserAccountRow row, Map<Long, List<String>> organizationNames) {
        return new UserSummary(
                row.id(),
                row.loginName(),
                row.displayName(),
                row.status(),
                row.source(),
                row.phone(),
                row.email(),
                organizationNames.getOrDefault(row.id(), List.of()),
                row.createdAt(),
                row.lastLoginAt(),
                row.loginCount() == null ? 0 : row.loginCount());
    }

    static UserBindingView binding(UserBindingRow row) {
        return new UserBindingView(row.provider(), row.externalId());
    }

    static UserLoginRecord loginRecord(UserLoginRow row) {
        return new UserLoginRecord(
                row.occurredAt(), row.eventCode(), row.method(), row.channel(), row.provider());
    }
}