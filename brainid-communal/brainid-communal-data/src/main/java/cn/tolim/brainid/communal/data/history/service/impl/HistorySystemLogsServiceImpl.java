package cn.tolim.brainid.communal.data.history.service.impl;

import cn.tolim.brainid.communal.core.util.codec.JsonUtils;
import cn.tolim.brainid.communal.data.access.entity.Access;
import cn.tolim.brainid.communal.data.account.entity.Accounts;
import cn.tolim.brainid.communal.data.account.entity.ChangePassword;
import cn.tolim.brainid.communal.data.history.entity.HistorySystemLogs;
import cn.tolim.brainid.communal.data.history.mapper.HistorySystemLogsMapper;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.permissions.entity.Permission;
import cn.tolim.brainid.communal.data.permissions.entity.Resources;
import cn.tolim.brainid.communal.data.permissions.entity.RoleMember;
import cn.tolim.brainid.communal.data.permissions.entity.Roles;
import cn.tolim.brainid.communal.data.social.entity.SocialsProvider;
import cn.tolim.brainid.communal.data.synchronizer.entity.Synchronizers;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import java.util.Date;

@Repository
public class HistorySystemLogsServiceImpl extends JpaServiceImpl<HistorySystemLogsMapper, HistorySystemLogs, String> implements HistorySystemLogsService {
    static final Logger _logger = LoggerFactory.getLogger(HistorySystemLogsServiceImpl.class);

    @Override
    public void insert(String topic, Object entity, String action, String result, UserInfo operator) {
        String message = "";
        if (entity != null) {
            if (entity instanceof UserInfo userInfo) {
                message = buildMsg(userInfo);
            } else if (entity instanceof Organizations organization) {
                message = buildMsg(organization);
            } else if (entity instanceof ChangePassword changePassword) {
                message = buildMsg(changePassword);
            } else if (entity instanceof Accounts account) {
                message = buildMsg(account);
            } else if (entity instanceof Roles role) {
                message = buildMsg(role);
            } else if (entity instanceof RoleMember roleMember) {
                message = buildMsg(roleMember);
            } else if (entity instanceof Access access) {
                message = buildMsg(access);
            } else if (entity instanceof Resources resource) {
                message = buildMsg(resource);
            } else if (entity instanceof Synchronizers synchronizer) {
                message = buildMsg(synchronizer);
            } else if (entity instanceof SocialsProvider socialsProvider) {
                message = buildMsg(socialsProvider);
            } else if (entity instanceof Permission permission) {
                message = buildMsg(permission);
            } else if (entity instanceof String) {
                message = entity.toString();
            }

        }

        insert(topic, message, action, result, operator, entity);
    }

    @Override
    public void insert(String topic, String message, String action, String result, UserInfo operator, Object entity) {
        HistorySystemLogs systemLog = new HistorySystemLogs();
        systemLog.setId(systemLog.generateId());
        systemLog.setTopic(topic);
        systemLog.setMessage(message);
        systemLog.setMessageAction(action);
        systemLog.setMessageResult(result);
        systemLog.setUserId(operator.getId());
        systemLog.setUsername(operator.getUsername());
        systemLog.setDisplayName(operator.getDisplayName());
        systemLog.setInstId(operator.getInstId());
        systemLog.setJsonCotent(JsonUtils.toString(entity));
        systemLog.setExecuteTime(new Date());
        _logger.trace("System Log {}", systemLog);
        getMapper().insert(systemLog);
    }

    public String buildMsg(UserInfo userInfo) {
        return new StringBuilder()
                .append(userInfo.getDisplayName())
                .append("[")
                .append(userInfo.getUsername())
                .append("]")
                .toString();
    }

    public String buildMsg(Organizations org) {
        return new StringBuilder()
                .append(org.getOrgName())
                .append("[")
                .append(org.getOrgCode())
                .append("]")
                .toString();
    }

    public String buildMsg(Accounts account) {
        return new StringBuilder()
                .append(account.getRelatedUsername())
                .append("[")
                .append(account.getDisplayName()).append(",")
                .append(account.getUsername()).append(",")
                .append(account.getAppName())
                .append("]")
                .toString();
    }

    public String buildMsg(ChangePassword changePassword) {
        return new StringBuilder()
                .append(changePassword.getDisplayName())
                .append("[")
                .append(changePassword.getUsername())
                .append("]")
                .toString();
    }

    public String buildMsg(Roles g) {
        return new StringBuilder()
                .append(g.getRoleName())
                .toString();
    }

    public String buildMsg(RoleMember rm) {
        return new StringBuilder()
                .append(rm.getRoleName())
                .append("[")
                .append(rm.getUsername()).append(",")
                .append(rm.getDisplayName())
                .append("]")
                .toString();
    }

    public String buildMsg(Access permission) {
        return new StringBuilder()
                .append(permission.getGroupName())
                .append("[")
                .append(permission.getAppName())
                .append("]")
                .toString();
    }

    public String buildMsg(Permission privilege) {
        return new StringBuilder()
                .append(privilege.getGroupId())
                .append("[")
                .append(privilege.getResourceId())
                .append("]")
                .toString();
    }


    public String buildMsg(Resources r) {
        return new StringBuilder()
                .append(r.getResourceName())
                .append("[")
                .append(r.getResourceType())
                .append("]")
                .toString();
    }


    public String buildMsg(Synchronizers s) {
        return new StringBuilder()
                .append(s.getName())
                .append("[")
                .append(s.getSourceType()).append(",")
                .append(s.getScheduler()).append(",")
                .append("]")
                .toString();
    }

    public String buildMsg(SocialsProvider s) {
        return new StringBuilder()
                .append(s.getProviderName())
                .append("[")
                .append(s.getProvider())
                .append("]")
                .toString();
    }

}
