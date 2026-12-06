# BrainID 架构模型证据索引

对应模型：`brainid.structurizr.dsl`（系统上下文 / 容器 / 组件视图）。
状态：current（当前状态）。
置信度：high = 代码/配置/构建文件直接确认；medium = 多个部分信号一致但无直接运行时确认；low = 仅命名或目录推断。

## 节点证据

| ID | 节点 | 关键声明 | 证据 | 置信度 |
| --- | --- | --- | --- | --- |
| `person.endUser` | End User | 通过 BrainID 登录并在用户中心维护个人资料 | README.md:28-32；brainid-web/apps/uc；brainid/src/main/java/cn/tolim/brainid/sso/uc（UcProfileController 等） | high |
| `person.administrator` | Administrator | 在管理台维护应用、身份、组织、角色与访问授权 | README.md:30-32, 112-114；brainid-mgpt 包结构 | high |
| `person.integrator` | Application Integrator | 注册应用并消费 REST / SCIM / gRPC API | README.md:58-69, 116-124；brainid-openapi/src/main/proto/brainid/idm/v1/idm.proto | high |
| `system.enterpriseApp` | Enterprise Application | 通过 OIDC / SAML 2.0 / CAS 或 SDK 委派登录 | README.md:28-32, 116-124；brainid-platform/README.md | high |
| `system.businessSystem` | Business System | 通过 REST / SCIM / gRPC 消费身份数据，或接收 CDC webhook | brainid-openapi/build.gradle:37-38；mgpt `sync`/`scimclient` 包；db/ddl/brainid_sync_cdc.sql | medium |
| `system.imDirectory` | DingTalk / Feishu / WeCom | 企业 IM 目录同步源 | brainid-mgpt/build.gradle:40-42；brainid-communal-synchronizers/{dingtalk,feishu,workweixin} | high |
| `system.socialProviders` | Social Login Providers | 钉钉 / 飞书 / 微信开放平台 / 企业微信适配器 | brainid/build.gradle:38；auth-social 模块中 AuthDingTalkRequest.java、AuthFeishuRequest.java、AuthWeChatOpenRequest.java、AuthWeComRequest.java | high（适配器存在）/ medium（运行时启用取决于配置） |
| `system.smtpServer` | SMTP Mail Server | OTP 与通知邮件投递 | brainid/src/main/resources/config/application-sso.properties:96-107；application-mgpt.properties:55-67 | high |
| `system.objectStorage` | Object Storage | OSS / S3 / MinIO 文件存储 | brainid-communal-storage 中 AliyunOssStorageService.java、AwsS3StorageService.java、MinioStorageService.java | high |
| `system.ldapClient` | LDAP Client | 读取可选内嵌 LDAP 目录 | application-sso.properties:129-132；sso/directory（DirectoryServerService 等） | high（功能存在）/ medium（默认关闭，`BRAINID_DIRECTORY_ENABLED:false`） |
| `system.radiusClient` | RADIUS Client | 使用可选 RADIUS 认证端点 | application-sso.properties:134-141；sso/radius（RadiusAuthenticator 等） | high（功能存在）/ medium（默认关闭，`BRAINID_RADIUS_ENABLED:false`） |
| `container.web` | brainid-web | 三个 React SPA + 共享 @brainid/api-client | brainid-web/package.json:5-9, 10-25；brainid-web/apps/{oauth,mgpt,uc}；brainid-web/packages/api-client | high |
| `container.gateway` | brainid-gateway | :9000，Spring Cloud Gateway WebFlux，路径路由 + CORS | brainid-gateway/src/main/resources/config/application.properties:1-32；brainid-gateway/build.gradle:14-20 | high |
| `container.authServer` | brainid | :9527，登录 / OAuth2/OIDC / SAML / CAS / UC / LDAP / RADIUS | application-sso.properties:1-141；brainid/build.gradle:24-71；sso 包结构 | high |
| `container.mgpt` | brainid-mgpt | :9526，管理后端（身份/应用/角色/同步等） | application-mgpt.properties:1；cn/tolim/brainid/mgpt/* 包；brainid-mgpt/build.gradle:24-78 | high |
| `container.openapi` | brainid-openapi | :9525，REST + SCIM 2.0；gRPC :9530 可选 | application-openapi.properties:1, 135-137；brainid-openapi/build.gradle:31-67；proto/brainid/idm/v1/idm.proto | high |
| `container.database` | PostgreSQL | 共享 brainid schema | application-sso.properties:70-82；README.md:72-77；deploy/compose.yaml:22-40 | high |
| `container.redis` | Redis | 会话、ticket、OTP 与限流计数 | README.md:74-75；application-sso.properties:87-94；deploy/compose.yaml:42-63 | high |
| `container.communal` | brainid-communal | 三服务共享的构建期库集合 | settings.gradle:3-33；三个服务的 build.gradle 依赖声明 | high |
| `component.oauth/mgpt/uc SPA` | 三个 SPA | 分别对应登录 / 管理 / 用户中心 | brainid-web/apps/*/vite.config.ts、package.json；README.md:93-104 | high |
| `component.signIn/authz/federation/userCenter/sessionLifecycle` | brainid 内部模块 | 登录、OAuth2、SAML/CAS、UC、验证码与会话 | sso/interactive、sso/oauth、sso/protocol、sso/uc、sso/lifecycle 包；build.gradle:34-46 | high |
| `component.directory/radius` | 可选协议端点 | LDAP 与 RADIUS | sso/directory、sso/radius；application-sso.properties:129-141 | high |
| `component.identityOrg/appAuthorization` | mgpt 领域模块 | 身份组织与应用授权管理 | mgpt/{identity,organization,group,application,authorization,permission,access,action} | high |
| `component.securitySession/auditEvents` | mgpt 领域模块 | 登录会话风险、审计事件 | mgpt/{login,security,session,risk,history,event,eventsourcing} | high |
| `component.syncProvisioning` | mgpt 领域模块 | 连接器、CDC、SCIM client、webhook | mgpt/{synchronization,sync,scimclient}；db/ddl/brainid_sync.sql、brainid_sync_cdc.sql | high |
| `component.notificationLifecycle/operations` | mgpt 领域模块 | 通知、生命周期、仪表盘/文件/任务 | mgpt/{notification,lifecycle,dashboard,file,schedule}；db/ddl/brainid_notification.sql、brainid_lifecycle.sql | high |
| `component.restIdm/scimApi/grpcApi` | openapi 内部模块 | REST、SCIM、gRPC | brainid-openapi/build.gradle:37-38, 51-56；identitys-rest / identitys-scim 模块 | high |

## 关系证据

| ID | 关系 | 证据 | 置信度 |
| --- | --- | --- | --- |
| `edge.web-to-gateway` | SPA → 网关 `/apis/brainid.tolim.cn/v1alpha1/**` | README.md:36-56；brainid-web 开发配置/代理；gateway CORS 与路由配置 | high |
| `edge.gateway-to-authServer` | 网关 → brainid（sign/authz/connect/metadata/uc 等路径） | brainid-gateway application.properties:10-12 | high |
| `edge.gateway-to-openapi` | 网关 → openapi（/open/idm/**） | application.properties:14-16 | high |
| `edge.gateway-to-mgpt` | 网关 → mgpt（其余 /v1alpha1/** 兜底） | application.properties:18-20 | high |
| `edge.enterpriseApp-to-gateway` | 企业应用经网关完成 OIDC/SAML/CAS 登录 | README.md:42-50；application-sso.properties:41-68, 96-99 | high |
| `edge.businessSystem-to-gateway` | REST/SCIM 调用经网关 | application.properties:14-20；README.md:62-63 | medium |
| `edge.businessSystem-to-openapi-grpc` | gRPC 直连 openapi :9530 | application-openapi.properties:135-137；grpc 依赖与 proto | medium（gRPC 默认关闭） |
| `edge.ldapClient-to-authServer` | LDAP 客户端直连 :1389 | application-sso.properties:129-132 | medium（默认关闭） |
| `edge.radiusClient-to-authServer` | RADIUS 客户端直连 :1812 | application-sso.properties:134-141 | medium（默认关闭） |
| `edge.services-to-db` | 三个服务共用一个 PostgreSQL schema | 三个 application-*.properties 中相同 JDBC 配置；deploy/compose.yaml:4-10 | high |
| `edge.services-to-redis` | 三个服务共用 Redis | 相同 Redis 配置；README.md:74-75 | high |
| `edge.authServer-to-smtp` | OTP 邮件 | application-sso.properties:96-107；sso/lifecycle VerificationDeliveryService | high |
| `edge.mgpt-to-smtp` | 通知邮件 | application-mgpt.properties:55-67；mgpt/notification | medium（通知渠道合集未逐一核实） |
| `edge.mgpt-to-imDirectory` | IM 目录同步 | brainid-mgpt/build.gradle:32, 40-42；synchronizers 模块与 mgpt/synchronization | high（依赖存在）/ medium（运行时任务调度） |
| `edge.mgpt-to-objectStorage` | 文件上传到对象存储 | communal-storage 实现；application-mgpt.properties:133-134 文件限制 | medium |
| `edge.mgpt-to-businessSystem` | CDC webhook / SCIM 出站供给 | mgpt/sync（SyncWebhook*、RealtimeSynchronizationPoller）；mgpt/scimclient | medium |
| `edge.authServer-to-socialProviders` | 社交/企业登录委派 | auth-social 适配器；brainid/build.gradle:38 | medium（取决于配置） |
| `edge.services-to-communal` | 服务打包共享库 | brainid、brainid-mgpt、brainid-openapi 的 build.gradle 项目依赖 | high |

## 视图与端口证据

| 声明 | 证据 |
| --- | --- |
| 网关 :9000、brainid :9527、mgpt :9526、openapi :9525 | 各 application*.properties 的 `server.port`；deploy/compose.yaml:65-164 |
| 前端生产端口 4200/4201/4202 | deploy/compose.yaml:166-189 |
| 开发端口 4200/4201/4202 | README.md:93-104 |
| gRPC :9530 默认关闭 | application-openapi.properties:135-137（`GRPC_ENABLED:false`） |
| LDAP :1389 默认关闭 | application-sso.properties:129-132 |
| RADIUS :1812 默认关闭 | application-sso.properties:134-141 |
| SAML 默认关闭 | deploy/compose.yaml:79（`SAML_ENABLED:"false"`） |
| PostgreSQL 18 + Redis 8 | deploy/compose.yaml:22-63 |
| 数据域 DDL（授权/生命周期/MFA/OAuth 扩展/事件/风险/通知/同步/CDC/动作/租户/事件溯源） | db/ddl/*.sql；deploy/database/init/01-14*.sql |