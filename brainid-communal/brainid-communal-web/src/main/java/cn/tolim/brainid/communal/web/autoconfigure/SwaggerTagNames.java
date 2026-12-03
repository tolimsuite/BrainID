package cn.tolim.brainid.communal.web.autoconfigure;

import java.util.Map;

final class SwaggerTagNames {

    private static final Map<String, String> NAMES = Map.ofEntries(
            Map.entry("access-controller", "访问控制"),
            Map.entry("accounts-controller", "账户"),
            Map.entry("adapter-controller", "适配器"),
            Map.entry("application-controller", "应用"),
            Map.entry("application-manifest-controller", "应用清单"),
            Map.entry("auth-token-refresh-point", "令牌刷新"),
            Map.entry("authorization-decision-controller", "授权决策"),
            Map.entry("authorization-simulation-controller", "授权模拟"),
            Map.entry("authorize-credential-endpoint", "授权凭证"),
            Map.entry("cas-details-controller", "CAS 详情"),
            Map.entry("connectors-controller", "连接器"),
            Map.entry("dashboard-controller", "仪表盘"),
            Map.entry("data-policy-controller", "数据策略"),
            Map.entry("email-senders-controller", "邮件发送"),
            Map.entry("extended-api-details-controller", "扩展 API 详情"),
            Map.entry("file-upload-controller", "文件上传"),
            Map.entry("form-based-details-controller", "表单认证详情"),
            Map.entry("group-members-controller", "组成员"),
            Map.entry("groups-controller", "用户组"),
            Map.entry("history-controller", "历史记录"),
            Map.entry("institutions-controller", "机构"),
            Map.entry("jwt-details-controller", "JWT 详情"),
            Map.entry("ldap-context-controller", "LDAP 上下文"),
            Map.entry("login-controller", "登录"),
            Map.entry("logout-controller", "登出"),
            Map.entry("o-auth-20-access-confirmation-endpoint", "OAuth 2.0 授权确认"),
            Map.entry("o-auth-20-details-controller", "OAuth 2.0 详情"),
            Map.entry("organizations-controller", "组织"),
            Map.entry("password-policy-controller", "密码策略"),
            Map.entry("permission-controller", "权限"),
            Map.entry("permission-role-controller", "权限角色"),
            Map.entry("resources-controller", "资源"),
            Map.entry("revocation-endpoint", "令牌撤销"),
            Map.entry("role-member-controller", "角色成员"),
            Map.entry("roles-controller", "角色"),
            Map.entry("session-controller", "会话"),
            Map.entry("sign-controller", "登录"),
            Map.entry("sms-provider-controller", "短信服务商"),
            Map.entry("social-sign-on-endpoint", "社交登录"),
            Map.entry("socials-provider-controller", "社交服务商"),
            Map.entry("synchronizer-mappings-controller", "同步映射"),
            Map.entry("synchronizers-controller", "同步器"),
            Map.entry("token-based-details-controller", "Token 认证详情"),
            Map.entry("token-key-endpoint", "令牌密钥"),
            Map.entry("users-controller", "用户"));

    private SwaggerTagNames() {
    }

    static String translate(String name) {
        return NAMES.getOrDefault(name, name);
    }
}
