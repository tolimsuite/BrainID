# BrainID 功能对照清单（vs MaxKey / Casdoor / Zitadel）

- BrainID 基线：`0.1.0-alpha.1`（本仓库当前分支，代码级核对）
- 参考基线：MaxKey `4.2.1`（gradle.properties）、Casdoor 与 Zitadel 为本地检出代码库（未锁定发布 tag），均为静态分析
- 方法：逐项核对源码、路由、DDL、配置与前端路由；不以 README 宣传为准。
- 说明：参考系统标注「商业版 / 企业版 / 预览」的能力按「部分支持」计，并在单元格内注明。

图例：

| 标记 | 含义 |
| --- | --- |
| ✅ | 原生实现 |
| ◐ | 部分支持：受限、需配置、仅元数据、预览或商业版 |
| ❌ | 未实现 |
| — | 不适用 / 未核实 |

阅读方式：每一行是一个可对照的 IAM 能力项；BrainID 列给出对应实现位置或缺口说明。

覆盖度速览（按 192 个能力行等权计数，仅供参考，不代表各能力权重或产品质量）：

| 系统 | ✅ | ◐ | ❌ | — |
| --- | --- | --- | --- | --- |
| BrainID | 130 | 25 | 37 | 0 |
| MaxKey | 106 | 26 | 60 | 0 |
| Casdoor | 149 | 36 | 7 | 0 |
| Zitadel | 106 | 21 | 59 | 6 |

注：Casdoor 的 ◐ 中约一半为商业版/企业版能力；Zitadel 的「—」为目录同步等参考系统不涉及的场景。

---

## A. 协议与标准端点

| 能力 | MaxKey | Casdoor | Zitadel | BrainID | BrainID 对应位置 / 说明 |
| --- | --- | --- | --- | --- | --- |
| OAuth 2.0 授权码 | ✅ | ✅ | ✅ | ✅ | `protocol-oauth20` `AuthorizationCodeTokenGranter` |
| PKCE（S256） | ✅ | ✅ | ✅ | ✅ | 客户端 `pkce` 配置 + 授权请求校验 |
| OAuth 2.0 隐式 | ✅ | ✅ | ✅ | ✅ | `ImplicitTokenGranter` |
| OAuth 2.0 密码模式 | ✅ | ✅ | ❌ | ✅ | `ResourceOwnerPasswordTokenGranter` |
| OAuth 2.0 客户端凭证 | ✅ | ✅ | ✅ | ✅ | `ClientCredentialsTokenGranter` |
| 刷新令牌 | ✅ | ✅ | ✅ | ✅ | `RefreshTokenGranter` + Redis/JDBC 令牌注册表 |
| 设备码（RFC 8628） | ❌ | ✅ | ✅ | ✅ | `DeviceAuthorizationEndpoint` / `DeviceCodeTokenGranter` |
| CIBA | ❌ | ✅ | ❌ | ✅ | `CibaBackchannelEndpoint` + `CibaApprovalController` |
| Token Exchange（RFC 8693） | ❌ | ✅ | ✅ | ✅ | `TokenExchangeTokenGranter` |
| JWT Bearer（RFC 7523） | ❌ | ✅ | ✅ | ❌ | 无 `jwt-bearer` grant（JWT 仅作应用 SSO 协议） |
| PAR（RFC 9126） | ❌ | ✅ | ❌ | ✅ | `PushedAuthorizationRequestEndpoint` + `brainid_oauth_par` |
| DPoP（RFC 9449） | ❌ | ✅ | ❌ | ✅ | `DpopProofValidator` + 重放防护 |
| 动态客户端注册（RFC 7591） | ◐ 仅元数据 | ✅ | ✅ | ✅ | `DynamicClientRegistrationEndpoint` |
| Token 内省 | ✅ | ✅ | ✅ | ✅ | `IntrospectEndpoint` |
| Token 撤销（RFC 7009） | ◐ 仅元数据 | ✅ | ✅ | ✅ | `RevocationEndpoint` |
| Discovery / JWKS | ✅ | ✅ | ✅ | ✅ | `OpenidConfigurationEndpoint` / `OauthJwksEndpoint` |
| OIDC id_token / userinfo / scope | ✅ | ✅ | ✅ | ✅ | `OIDCIdTokenEnhancer` / `UserInfoOIDCEndpoint`（profile/email） |
| OIDC 端会话登出 end_session | ✅ | ◐ 仅后通道 | ✅ | ◐ 仅元数据 | discovery 暴露字段，未实现端点 |
| OIDC 后通道登出 | ❌ | ✅ | ✅ | ❌ | 无 |
| OAuth 同意页 / 审批 | ✅ | ✅ | ❌ | ✅ | `OAuth20AccessConfirmationEndpoint` |
| SAML 2.0 IdP SSO（SP 发起） | ✅ | ✅ | ✅ | ✅ | `SingleSignOnEndpoint` |
| SAML IdP 发起登录 / 元数据 / 断言签名 | ✅ | ✅ | ✅ | ✅ | `IdpInitEndpoint`、`SamlMetadataEndpoint` |
| SAML 单点登出（SLO） | ✅ | ✅ | ◐ | ✅ | `LogoutSamlEndpoint` |
| SAML 2.0 SP（作为 RP 联邦外部 IdP） | ◐ 仅工具类 | ✅ | ✅ | ❌ | `consumer` 类未接线到登录流 |
| CAS 1.0 / 2.0 / 3.0 + Proxy | ✅ | ✅ | ❌ | ✅ | `Cas*AuthorizeEndpoint`、`Cas20ProxyAuthorizeEndpoint` |
| JWT SSO 应用协议 | ✅ | ✅ | ❌ | ✅ | `JwtAuthorizeEndpoint` |
| Token-based（POST/Cookie） | ✅ | ◐ | ❌ | ✅ | `TokenBasedAuthorizeEndpoint` |
| Form-based 表单代填 | ✅ | ◐ | ❌ | ✅ | `FormBasedAuthorizeEndpoint` + 适配器 |
| 扩展 API（EXT）适配 | ✅ | ◐ | ❌ | ✅ | `ExtendedApiAuthorizeEndpoint` + 适配器 |
| SCIM 2.0 服务端 | ✅ | ✅ | ◐ 预览，Users+Bulk | ✅ | `ScimUser/Group/OrganizationController` |
| SCIM 出站供给 | ❌ | ✅ | ❌ | ✅ | `ScimConnectionsController` + SCIM client |
| LDAP 目录服务端 | ❌ | ◐ 只读 Bind/Search | ❌ | ◐ 只读 Bind/Search | `sso/directory`（UnboundID 内存目录） |
| RADIUS 服务端 | ❌ | ✅ | ❌ | ◐ 仅 PAP | `sso/radius`（PAP + Message-Authenticator） |
| Kerberos / SPNEGO | ❌ 仅开关 | ✅ | ❌ | ❌ | 仅 `LoginConfig` 开关 |
| WS-Federation | ❌ 仅开关 | ❌ | ❌ | ❌ | 仅 `LoginConfig` 开关 |
| 反向代理 / Forward-Auth | ❌ | ✅ | ❌ | ❌ | 无 |
| gRPC API | ❌ | ❌ | ✅ | ✅ | `brainid-openapi/grpc`（User/Org/Group/Policy） |
| REST 管理 API | ✅ | ✅ | ✅ | ✅ | `brainid-openapi/identity` + `brainid-mgpt` |
| 机器身份（client credentials / JWT profile / PAT） | ◐ | ✅ | ✅ | ◐ | 应用凭据 + client_credentials；无 PAT / JWT profile |
| OIDC 客户端接入 SDK | ❌ | ✅ 多语言 | ✅ Go/TS | ◐ 仅 Java | `brainid-platform`（Servlet / Spring 过滤器） |

## B. 登录与认证

| 能力 | MaxKey | Casdoor | Zitadel | BrainID | BrainID 对应位置 / 说明 |
| --- | --- | --- | --- | --- | --- |
| 账号密码登录 | ✅ | ✅ | ✅ | ✅ | `NormalAuthenticationProvider` |
| 图形验证码 | ✅ TEXT/算术 | ✅ 7 类 | ❌ | ✅ TEXT/算术 | `LoginConfig.captchaType` |
| 邮箱 OTP | ✅ | ✅ | ✅ | ✅ | `MailOtpAuthn` |
| 短信 OTP | ✅ | ✅ | ✅ | ✅ | 阿里云/腾讯云/网易云信 `SmsOtpAuthn*` |
| TOTP | ✅ | ✅ | ✅ | ✅ | `TimeBasedOtpAuthn` |
| HOTP | ✅ | ❌ | ❌ | ✅ | `HotpOtpAuthn` + `authntype=HOTP` |
| MFA 恢复码 | ❌ | ✅ | ✅ | ✅ | `RecoveryCodeService` + `brainid_recovery_codes` |
| Passkey / WebAuthn | ✅ | ✅ | ✅ | ✅ | `PasskeyManager` + `brainid_user_passkeys` |
| 无密码（Magic Link / 验证码登录） | ❌ | ✅ | ❌ | ❌ | 仅 Passkey 无密码路径 |
| 社交登录 | ✅ 27 家 | ✅ 70+ | ✅ 13 类 IdP | ◐ 4 家内置 | 微信开放/企业微信/钉钉/飞书 |
| 通用 OIDC / OAuth 上游 IdP 联邦 | ❌ | ✅ | ✅ | ❌ | 无通用上游 IdP 配置 |
| LDAP / AD 认证 | ✅ | ◐ | ✅ IdP | ✅ | `LdapAuthenticationRealm`（标准 LDAP + AD） |
| 二维码登录 | ✅ | ✅ | ❌ | ✅ | `ScanCodeAuthenticationProvider` / `QrCodeLoginEndpoint` |
| 人脸识别登录 | ❌ | ✅ | ❌ | ❌ | 无 |
| 证件核验 / IDV | ❌ | ✅ | ❌ | ❌ | 无 |
| 设备信任 / 设备姿态 | ❌ | ✅ | ❌ | ❌ | 无 |
| 应用级二次密码 | ✅ | ❌ | ❌ | ✅ | `AppAuthenticationProvider` + `apploginpassword` |
| 记住登录 | ✅ | ✅ | ◐ | ✅ | `RemeberMeManager` + `brainid_remember_me` |
| 静默 / 信托登录 | ✅ Congress | ◐ | ❌ | ✅ | `CongressService` + `/sign/login/trust` |
| Header / BASIC / X509 认证入口 | ✅ | ◐ | ❌ | ✅ | `BasicEntryPoint` / `HttpHeaderEntryPoint` / `HttpCertsEntryPoint` |
| 账号锁定 | ✅ | ✅ | ✅ | ✅ | 密码策略 `attempts/duration` + `islocked` |
| 密码策略（复杂度/历史/字典/QWERTY/有效期） | ✅ | ✅ | ◐ 无历史与字典 | ✅ | `brainid_cnf_password_policy` 全字段 |
| MFA 强制策略 | ◐ 全局开关 | ✅ 应用/组织 + Step-up | ✅ force_mfa | ◐ 全局开关 | `brainid.login.mfa` + 用户自管 MFA |
| Step-up MFA | ❌ | ✅ | ◐ | ❌ | 无按操作提权 |
| 风险 / 自适应认证 | ❌ | ◐ 商业版 | ❌ | ✅ | `LoginRiskService` 高风险阻断 + 评分因子 |
| 多活跃会话 | ✅ | ✅ | ✅ | ✅ | `SessionManager`（Redis/内存） |
| 会话策略（并发上限 / 空闲超时） | ◐ | ✅ | ◐ | ◐ | 无并发上限与空闲策略配置 |
| 强制下线 | ✅ | ✅ | ✅ | ✅ | `ForceLogoutController` / `SessionController` |
| 域发现 / 组织路由 | ❌ | ◐ 组织选择 | ✅ | ◐ | `OrgDomainRouting` + 组织域名登记 |
| 自助注册 | ✅ | ✅ | ✅ | ❌ | 无注册端点（仅邀请入驻） |
| 邀请入驻 | ❌ | ✅ | ✅ | ✅ | `InvitationsController` + `InvitationAcceptance` |
| 邮箱 / 手机验证 | ✅ | ✅ | ✅ | ✅ | `/uc/verification/*` |
| 密码找回 | ✅ | ✅ | ✅ | ✅ | `/sign/login/password/send|reset` |
| 多账号选择登录 | ❌ | ◐ | ✅ | ❌ | 无 |

## C. 用户、组织与租户

| 能力 | MaxKey | Casdoor | Zitadel | BrainID | BrainID 对应位置 / 说明 |
| --- | --- | --- | --- | --- | --- |
| 用户 CRUD | ✅ | ✅ | ✅ | ✅ | `UsersController` |
| 批量导入 | ✅ Excel | ✅ xlsx 多资源 | ✅ API 导入 | ✅ Excel 用户导入 | `UsersController.importUsers` |
| 批量导出 | ❌ | ✅ | ◐ 实例级导出 | ❌ | 仅导入 |
| 自定义属性 | ✅ `extendattr` | ✅ Custom/Properties | ✅ metadata / Schema(实验) | ✅ `extraattribute` | 固定列 + 扩展字段 |
| 用户组（静态） | ✅ | ✅ | ✅ | ✅ | `brainid_groups` + `GroupMembersController` |
| 动态组 | ✅ | ◐ 虚拟组 | ❌ | ✅ | `GroupsService.refreshDynamicGroups` |
| 组层级 | ◐ | ✅ ParentId | ❌ | ✅ | `parentid/codepath` |
| 组 → 角色映射 | ✅ 角色成员支持组 | ✅ role.Groups | ❌ | ❌ | `role_member.type` 仅 USER/USER-DYNAMIC |
| 组织树 / 部门层级 | ✅ | ◐ 仅组树 | ◐ 组织平级 | ✅ | `brainid_organizations` 树 + `organizations_cast` |
| 职位 / 职级 / 经理 / HR 字段 | ✅ | ◐ 字符串 | ◐ metadata | ✅ | `userinfo` 的 jobtitle/joblevel/managerid 等 |
| 多租户 / 实例 | ✅ instId | ✅ Organization | ✅ Instance + Org | ✅ | `brainid_institutions` + 全表 `instid` |
| 租户品牌（Logo / 标题 / 域名） | ◐ | ✅ | ✅ | ✅ | 机构配置：logo/fronttitle/consoledomain |
| 组织域名验证 | ❌ | ❌ | ✅ | ◐ | `brainid_org_domains.verified`（无自动 DNS/邮件验证） |
| 个人中心 | ✅ | ✅ | ✅ | ✅ | `apps/uc`：资料/密码/MFA/Passkey/社交/审批 |
| 用户应用门户（我的应用） | ✅ | ✅ | ❌ | ❌ | UC 无应用列表模块 |
| 代登录 / 冒充 | ❌ | ✅ | ✅ | ❌ | 无 |
| 账号合并 | ❌ | ✅ | ❌ | ❌ | 无 |
| 用户状态机（禁用/锁定/删除） | ✅ | ✅ | ✅ | ✅ | `updateStatus` / `islocked` / 软删除 |
| 生命周期审批（JML 工作流） | ❌ | ◐ 注册审批 | ❌ | ❌ | 仅邀请入驻 |
| GDPR 自助导出 / 删除 | ❌ | ◐ | ◐ | ❌ | 无自助导出/注销 |
| 用户标签 | ❌ | ✅ | ❌ | ❌ | 无 |
| SCIM EnterpriseUser 扩展 | ✅ | ✅ | ◐ | ✅ | `ScimEnterpriseUser` / `ScimEnterprise` |

## D. 应用与客户端管理

| 能力 | MaxKey | Casdoor | Zitadel | BrainID | BrainID 对应位置 / 说明 |
| --- | --- | --- | --- | --- | --- |
| 应用 CRUD | ✅ | ✅ | ✅ | ✅ | `ApplicationController` |
| OIDC 客户端配置 | ✅ | ✅ | ✅ | ✅ | `OAuth20DetailsController` + `brainid_apps_oauth_client_details` |
| SAML 应用配置 | ✅ | ✅ | ✅ | ✅ | `SAML20DetailsController`（SP ACS/EntityID/NameID/签名/加密） |
| CAS 应用配置 | ✅ | ✅ | ❌ | ✅ | `CasDetailsController` |
| JWT / Token / Form / EXT 应用类型 | ✅ | ◐ | ❌ | ✅ | `JwtDetailsController` 等 + 适配器 |
| 客户端密钥生成 / 重置 | ✅ | ✅ | ✅ | ✅ | `/applications/generate/secret/{type}` + RSA JWK |
| 应用适配器（登录提交适配） | ✅ | ◐ 脚本 | ❌ | ✅ | `brainid_apps_adapters` + `AdapterController` |
| 组 → 应用访问控制 | ✅ | ✅ | ◐ 项目授权 | ✅ | `AccessController`（appsInGroup / add / delete） |
| 应用级角色 | ✅ | ◐ | ✅ 项目角色 | ✅ | `brainid_roles.appid` |
| 应用 API 权限（读/写） | ◐ | ✅ | ✅ | ✅ | `brainid_apps.openapiright` |
| 应用市场 / 模板 | ❌ | ✅ | ❌ | ❌ | 无 |
| 应用登录页 UI 定制 | ◐ | ✅ | ✅ 私有标签 | ◐ 机构品牌 | 机构级 logo/标题，无应用级主题编辑器 |
| 应用反向代理 / 站点托管 | ❌ | ✅ | ❌ | ❌ | 无 |
| 应用证书 / JWK 管理 | ✅ | ✅ | ✅ WebKey | ✅ | SAML 证书 + OAuth RSA JWK + JWKS |
| 应用分类 / 标签 | ✅ | ✅ | ✅ | ✅ | `category/vendor/tags` 字段 |

## E. 授权与权限模型

| 能力 | MaxKey | Casdoor | Zitadel | BrainID | BrainID 对应位置 / 说明 |
| --- | --- | --- | --- | --- | --- |
| RBAC（角色/成员/权限/资源） | ✅ | ✅ | ✅ | ✅ | roles / role_member / permission / resources |
| 资源与权限码树 | ✅ | ✅ | ◐ 项目角色 | ✅ | `ResourcesController`（tree / resourceaction） |
| 组 → 角色授权 | ✅ | ✅ | ❌ | ❌ | 角色成员仅用户 |
| 组 → 应用授权 | ✅ | ✅ | ◐ | ✅ | `brainid_access` 清单 |
| 策略引擎（条件 / ABAC） | ❌ | ✅ Casbin（ABAC 商业版） | ❌ | ✅ | `brainid_policy`（ptype/v0-v5 + conditionexpr）+ `/policies/enforce` |
| 权限校验 API | ◐ | ✅ enforce/batch | ✅ | ✅ | REST `/policies/enforce` + gRPC `PolicyService` |
| 用户授权 / 项目授权（Grants） | ◐ 角色成员 | ✅ permission 绑定 | ✅ UserGrant/ProjectGrant | ✅ | `brainid_user_grants` / `brainid_project_grants` |
| 角色嵌套 / 继承 | ◐ | ✅ | ◐ | ❌ | 无 role→role |
| 动态角色 | ✅ | ◐ | ❌ | ✅ | `category/filters` + USER-DYNAMIC |
| 菜单 / 按钮权限清单 | ◐ | ◐ | ❌ | ✅ | 资源 `functionList` |
| 授权审批 | ❌ | ✅ | ❌ | ❌ | 无（仅 OAuth/CIBA 同意审批） |
| 三权分立 / SoD / 访问复核 | ❌ | ◐ 企业版 | ❌ | ❌ | 无 |
| OAuth scope 与资源权限映射 | ✅ | ✅ | ✅ | ◐ | scope 与资源/权限码分开维护 |
| 权限模型管理（Casbin model/adapter） | ❌ | ✅ | ❌ | ❌ | 无自定义模型管理 |

## F. 目录同步与身份供给

| 能力 | MaxKey | Casdoor | Zitadel | BrainID | BrainID 对应位置 / 说明 |
| --- | --- | --- | --- | --- | --- |
| JDBC / 数据库同步 | ✅ | ✅ | ❌ | ✅ | `JdbcSynchronizerService` |
| LDAP / AD 同步 | ✅ | ✅ | ❌ | ✅ | `LdapSynchronizerService` / `ActiveDirectorySynchronizerService` |
| 钉钉 / 飞书 / 企业微信同步 | ✅ | ✅ | ❌ | ✅ | `synchronizer-{dingtalk,feishu,workweixin}` |
| Azure AD / Google Workspace / Okta / Keycloak 同步 | ❌ | ✅ | ❌ | ❌ | 仅 AD/LDAP |
| 定时调度 | ✅ Quartz | ✅ cron | — | ✅ | `ManagementScheduledJobs` + 同步器调度 |
| 增量同步 | ✅ 过滤条件 | ✅ | — | ✅ | `incremental_column` + `brainid_sync_checkpoints` |
| CDC 变更捕获 | ❌ | ◐ 实验代码 | — | ✅ | PG `pg_notify` 触发器 + 实时轮询 + webhook |
| Webhook 事件推送 | ❌ | ✅ | ✅ Action V2 | ✅ | `WebhooksController` + 投递记录/重放 |
| SCIM 出站供给 | ❌ | ✅ | ❌ | ✅ | `ScimConnectionApplicationService` + 同步日志 |
| 同步字段映射 / 对象关联 | ✅ | ◐ | — | ✅ | `SynchronizerMappingsController` + `synchro_association` |
| 同步历史 | ✅ | ◐ | — | ✅ | `history_synchronizer` / `history_connector` |
| 数据迁移工具 | ❌ | ✅ | ✅ mirror | ❌ | 无 |

## G. 审计、风控与通知

| 能力 | MaxKey | Casdoor | Zitadel | BrainID | BrainID 对应位置 / 说明 |
| --- | --- | --- | --- | --- | --- |
| 登录审计 | ✅ | ✅ | ✅ | ✅ | `brainid_history_login` + `HistoryController` |
| 应用访问审计 | ✅ | ◐ records | ✅ | ✅ | `brainid_history_login_apps` |
| 操作 / 系统审计 | ✅ | ✅ | ✅ 事件 | ✅ | `brainid_history_system_logs` + `brainid_event` |
| 事件溯源 / 投影 | ❌ | ❌ | ✅ | ✅ | `eventsourcing`：domain_event / aggregate_snapshot / projection_checkpoint |
| 在线会话 | ✅ | ✅ | ✅ | ✅ | `SessionController` |
| Dashboard | ✅ | ✅ | ✅ | ✅ | 登录量/在线/应用等 + `SecurityDashboardController` |
| 安全仪表盘 | ◐ | ✅ | ◐ | ✅ | `/dashboard/security` |
| IP 规则 / 白名单 | ◐ 配置项 | ✅ | ❌ | ✅ | `brainid_ip_rules`（CIDR 规则） |
| 接口限流 | ❌ | ✅ | ❌ 仅配额 | ✅ | `brainid_rate_limits` + `RateLimitPathClassifier` |
| 配额 | ❌ | ✅ | ✅ | ✅ | `brainid_quotas` + `/quotas` |
| 登录风险评分 | ❌ | ◐ 商业版 | ❌ | ✅ | `brainid_login_risk` + 高风险阻断 |
| 通知模板（邮件/短信） | ◐ 仅 OTP | ✅ | ✅ | ✅ | `brainid_notification_template`（EMAIL/SMS，多语言） |
| 通知渠道广度 | ◐ | ✅ 22 类 | ✅ SMTP/SMS/Webhook | ◐ | 仅 EMAIL + SMS（阿里云/腾讯云/云信） |
| Webhook 订阅与投递 | ❌ | ✅ | ✅ | ✅ | 事件订阅 + deliveries + replay + verify |
| SIEM / Syslog 外发 | ❌ | ◐ 社区 syslog / 企业版 | ✅ logstore | ❌ | 无 |
| Prometheus / OTel 指标 | ◐ Actuator + Spring Boot Admin | ✅ | ✅ | ◐ 仅 Actuator 健康检查 | 无 Prometheus/OTel 导出 |
| IP 地理位置库 | ✅ ip2region | ✅ ip17mon | ❌ | ✅ | communal-web 的 GeoIP2 / ip2region 提供器 |

## H. 管理控制台与用户体验

| 能力 | MaxKey | Casdoor | Zitadel | BrainID | BrainID 对应位置 / 说明 |
| --- | --- | --- | --- | --- | --- |
| 管理控制台 | ✅ | ✅ | ✅ | ✅ | `brainid-web/apps/mgpt` |
| 用户门户 | ✅ | ✅ | ✅ | ✅ | `brainid-web/apps/uc` |
| 国际化 | ✅ 3 种 | ✅ 11 种 | ✅ 22 种 | ◐ 中/英 | 三个 SPA 均 zh_cn/en |
| 主题 / 品牌 | ✅ | ✅ | ✅ | ◐ | 深浅主题 + 机构品牌字段 |
| 对象存储 | ◐ 数据库 | ✅ 12 类 | ◐ 导入/导出支持 S3/GCS | ✅ | 阿里云 OSS / AWS S3 / MinIO |
| 文件上传 | ✅ | ✅ | ◐ | ✅ | `FileUploadController` |
| 定时任务管理 | ✅ | ◐ | — | ✅ | 管理台「定时任务」 |
| 机构 / 租户配置台 | ◐ | ✅ | ✅ | ✅ | `InstitutionsController` + 机构配置页 |
| 多语言通知模板 | ◐ | ✅ | ✅ | ✅ | 模板按 locale 维护 |

## I. 开发者与扩展能力

| 能力 | MaxKey | Casdoor | Zitadel | BrainID | BrainID 对应位置 / 说明 |
| --- | --- | --- | --- | --- | --- |
| OpenAPI / Swagger | ✅ | ✅ | ✅ | ✅ | `api-docs` 自动生成 + 校验任务（333 个端点） |
| 管理 API 广度 | ✅ | ✅ 260+ 路由 | ✅ | ✅ | REST + SCIM + gRPC |
| gRPC / Connect RPC | ❌ | ❌ | ✅ | ✅ | `brainid-openapi/grpc` |
| 官方 SDK | ❌ | ✅ 8 语言 | ✅ Go/TS | ◐ 仅 Java 过滤器 SDK | `brainid-platform` |
| Webhook | ❌ | ✅ | ✅ | ✅ | `/events/webhooks` |
| 脚本扩展 | ◐ SPI | ✅ WASM Actions | ✅ Action V1/V2 | ◐ HTTP Hooks | `brainid_actions`（expression + endpoint + secret），挂接 OIDC/SAML |
| 自定义登录 UI / Session API | ❌ | ◐ | ✅ | ◐ | 独立 SPA 可定制，无公开 Session API |
| MCP / Agent 身份 | ❌ | ✅ | ❌ | ❌ | 无 |
| 事件查询 API | ❌ | ✅ | ✅ | ✅ | `/events`（list/get/deliveries/replay/verify） |
| 扩展点（Provider / Adapter / Synchronizer SPI） | ✅ | ✅ | ✅ | ✅ | Java SPI/自动配置 |

## J. 安全能力

| 能力 | MaxKey | Casdoor | Zitadel | BrainID | BrainID 对应位置 / 说明 |
| --- | --- | --- | --- | --- | --- |
| 密码哈希 | ✅ 多算法 | ✅ 8 种 | ✅ passwap 4 种 | ✅ PBKDF2 默认 + MD5/SM3 等编码器 | `brainid.crypto.password.encoder` |
| 字段加密 | ✅ 对称/非对称 | ◐ 企业版 | ✅ AES | ✅ | `CryptoFacade`：AES-GCM / RSA-OAEP / JWE |
| 密钥 / 证书管理 | ✅ keystore | ✅ 证书 + ACME + HSM(EE) | ✅ WebKey | ◐ | 支持生成与 JWKS，无 UI 轮换/ACME/HSM |
| 签名密钥轮换 | ◐ | ✅ 商业版 | ✅ | ❌ | 无轮换流程 |
| CSRF / CORS / 安全响应头 | ✅ | ✅ | ✅ CSP | ◐ | Spring Security + 网关 CORS；无 CSP 配置 |
| 防暴力破解 | ✅ | ✅ | ✅ | ✅ | 锁定 + 验证码 + OTP 限流 |
| SSRF 防护（出站 URL） | ❌ | ◐ WAF | ✅ denylist | ✅ | `ActionUrlGuard` |
| 幂等 / 防重放 | ◐ | ◐ | ◐ | ✅ | `idempotent` 模块 + DPoP 重放缓存 |
| 审计链 / 防篡改 | ❌ | ◐ 企业版 | ✅ 事件存储 | ◐ | 事件存储，无哈希链 |
| WAF / 规则引擎 | ❌ | ✅ | ❌ | ❌ | 无 |
| 国密（SM2/SM3/SM4） | ✅ SM3 | ◐ 企业版 | ❌ | ✅ SM3 | `SM3` / `SM3PasswordEncoder` |
| 敏感数据脱敏 | ❌ | ✅ | ◐ | ◐ | 日志审计基础脱敏，无字段级策略 |

## K. 部署与架构

| 能力 | MaxKey | Casdoor | Zitadel | BrainID | BrainID 对应位置 / 说明 |
| --- | --- | --- | --- | --- | --- |
| PostgreSQL | ✅ | ✅ | ✅ 唯一生产库 | ✅ 唯一支持库 | `db/ddl`、`deploy/database/init` |
| MySQL / SQL Server / SQLite | ✅ MySQL | ✅ 全支持 | ❌ | ❌ | 仅 PostgreSQL |
| Redis | ✅ | ✅ 可选 | ✅ 可选缓存 | ◐ 默认依赖 | 默认会话/票据/OTP 在 Redis；存在内存实现 |
| 集群 / 高可用 | ✅ 无状态 + Redis | ◐ 依赖 Redis | ✅ 多副本 | ◐ 无状态 + Redis | 无 K8s 编排与容量指南 |
| Docker Compose | ✅ | ✅ | ✅ | ✅ | `deploy/compose.yaml` |
| Kubernetes / Helm | ◐ 占位 | ✅ | ◐ 文档指南，无内置 Helm/Operator | ❌ | 仅 Compose |
| 实例 / 租户管理 | ✅ instId | ✅ Organization | ✅ Instance | ✅ | 机构表 + 配置台；无实例生命周期 API |
| 许可证 | Apache-2.0 | Apache-2.0 + 商业/企业版 | AGPL-3.0 | GPL-3.0 | `LICENSE` |

---

## 结论一：BrainID 相对参考系统的缺口（参考系统有、BrainID 无）

按对「企业 IAM 完整度」的影响排序：

| 优先级 | 缺口 | 对标系统 | 现状与影响 | 建议 |
| --- | --- | --- | --- | --- |
| P1 | 通用 OIDC / OAuth / SAML 上游 IdP 联邦 | Casdoor、Zitadel（SAML SP 两者均支持） | 目前只有 4 家国内社交渠道，无法对接 Azure AD/Okta/Keycloak/企业自建 IdP | 增加通用 OIDC/SAML SP 连接器（JIT 供应、属性映射、域发现） |
| P1 | 自助注册 | MaxKey、Casdoor、Zitadel | 仅管理员创建/邀请，C 端或大规模 B 端入驻成本高 | 增加可开关的注册策略（邮箱验证、审核、域名限定） |
| P1 | 组 → 角色授权 | MaxKey、Casdoor | 角色成员仅用户，无法按部门/组批量授权 | 扩展 `role_member.type` 支持 GROUP，或在 access 层引入组→角色 |
| P2 | OIDC 端会话登出 / 后通道登出 | Casdoor、Zitadel（MaxKey 有 end_session） | discovery 声明了 end_session，但无实现；单点登出不完整 | 实现 `/connect/logout` 与 back-channel logout |
| P2 | 用户批量导出 / 自助数据导出 | Casdoor、Zitadel | 仅有导入；合规迁移与 GDPR 场景受限 | 增加 Excel/CSV 导出与用户自助数据包 |
| P2 | Step-up MFA | Casdoor | 无法对敏感操作按需提权 | 基于会话 challenge 增加 `acr`/step-up 流程 |
| P2 | 用户应用门户 | MaxKey、Casdoor | 登录后无「我的应用」入口 | UC 增加应用列表（基于 access 清单） |
| P3 | 角色嵌套 / 继承 | Casdoor | 大型组织角色复用差 | 增加 role→role 继承或等价策略表达 |
| P3 | 多语言 | Casdoor 11、Zitadel 22 | 仅中/英 | 扩展 i18n 资源（前端 + 通知模板） |
| P3 | 可观测性（Prometheus/OTel） | 三者均支持 | 仅 Actuator health | 接入 Micrometer/Prometheus + OTel |
| P3 | K8s / Helm 交付 | Casdoor、Zitadel | 仅 Compose | 提供 Helm Chart 与生产部署指南 |
| P3 | SIEM / Syslog 外发 | Casdoor（syslog）、Zitadel（logstore） | 事件只能查库/webhook | 增加 syslog/CEF 或 OTel logs 输出 |
| P4 | 应用市场 / 模板 | Casdoor | 接入配置全靠手填 | 提供常用应用模板 |
| P4 | 代登录 / 冒充、账号合并 | Casdoor、Zitadel | 运维支持场景缺失 | 增加受审计的 impersonation |
| P4 | 密钥轮换 / HSM / ACME | Casdoor、Zitadel | 仅生成，无轮换 | 增加 JWKS 多密钥与轮换流程 |
| P4 | 人脸识别 / IDV / 设备信任 | Casdoor | 无 | 有合规场景时再评估 |

## 结论二：BrainID 的独有或领先能力

1. **OAuth 高级能力最全**：CIBA、PAR、DPoP、Token Exchange、动态客户端注册、设备码、撤销/内省一次俱全；Zitadel 缺 PAR/CIBA/DPoP，MaxKey 缺设备码/CIBA/PAR/DPoP/DCR/撤销端点。
2. **认证因子组合最全**：TOTP + HOTP + 恢复码 + Passkey + 邮件/短信 OTP + 应用级二次密码；HOTP 与恢复码的组合在三个参考系统中没有同时具备者。
3. **单产品内同时提供 LDAP 目录服务端与 RADIUS 服务端**（Casdoor 两者都有但 LDAP 只读；MaxKey/Zitadel 均无），适合遗留系统与网络设备接入。
4. **同步与供给链路完整**：JDBC/LDAP/AD/钉钉/飞书/企微同步 + CDC + Webhook + SCIM 出站 + 同步映射/检查点/历史，链路完整度高于 MaxKey（无 CDC/Webhook/SCIM 出站）与 Zitadel（无目录同步/SCIM 出站）。
5. **策略引擎 + 用户/项目授权 + 校验 API 并存**：Casbin 风格的 `brainid_policy` 条件策略 + `user_grants`/`project_grants` + REST/gRPC enforce。
6. **登录风险自适应阻断**已进入登录主链路（非商业版功能）；参考系统中仅 Casdoor 商业版具备。
7. **事件溯源 + 审计事件 + Webhook 订阅**组合，具备对外事件驱动集成基础。
8. **对象存储三选一**（OSS/S3/MinIO）与 Java 应用内嵌 SSO SDK，部署形态对国内环境友好。
9. **幂等与防重放基础设施**（idempotent 模块、DPoP replay guard、ActionUrlGuard）在参考系统中少见。

## 结论三：参考系统中不属于 IAM 核心、未纳入对照的能力

以下能力出现在参考系统但属于扩展/商业化能力，BrainID 当前未实现，是否补齐取决于产品定位：

- Casdoor：支付/计费（15 类支付渠道）、站点反代与 SSL/ACME、MCP Server/Gateway、工单、表单引擎、扫描器、Agent 身份/A2A。
- Zitadel：Action V1 JavaScript 脚本引擎（BrainID 仅 HTTP hooks）、用户 Schema（实验）、实例级 ExportData、Terraform/多语言 SDK 生态。
- MaxKey：报表中心的省份/浏览器/应用分布统计、Spring Boot Admin 集成、IP 地理库。

## 证据与口径说明

- BrainID：`brainid`（登录/协议/UC/LDAP/RADIUS）、`brainid-mgpt`（管理 API）、`brainid-openapi`（REST/SCIM/gRPC）、`brainid-communal`（协议/认证/同步/数据）、`db/ddl` 与 `deploy/database/init`、`api-docs/openapi/v3_0/apis_api_v1alpha1.json`、`brainid-web` 三个 SPA。
- 参考系统：按本地代码库版本静态分析；商业版/企业版能力按其公开代码路径与 license 分层标注，未做运行时验证。
- 「✅」仅表示代码中存在端到端实现；生产可用性还取决于配置、密钥与部署环境。
- BrainID 与 MaxKey 存在代码血缘关系（DDL/包结构可见迁移痕迹），因此两者重叠能力较多；上表只列能力差异，不评价实现质量。