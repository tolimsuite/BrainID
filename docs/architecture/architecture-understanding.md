# BrainID 系统架构理解（当前状态）

- 范围：本仓库当前分支的已实现结构（current-state），不含目标态设计。
- 建模方法：`system-modeler` 场景 + C4（Structurizr DSL 为规范源）+ Mermaid 快速预览。
- 关联工件：
  - 规范模型：`docs/architecture/brainid.structurizr.dsl`（Qoder 中用 Structurizr DSL 查看器打开）
  - 快速预览：`docs/architecture/brainid-container-overview.mmd`
  - 证据索引：`docs/architecture/system-model.evidence.md`

## 1. 系统是什么

BrainID 是自托管（self-hosted）的统一身份与访问管理平台：应用把登录交给 BrainID，不再自行实现登录页、保存密码或维护用户表；授权集中为 RBAC，应用在管理台注册后维护自己的资源与权限码，管理员通过角色、角色成员和「组-应用访问清单」授权（README.md:28-32）。

从业务上可拆为三块能力：

1. 统一认证 / 单点登录：OAuth 2.0 / OIDC 授权服务、SAML 2.0 IdP、CAS、JWT / Token-based 端点、会话与多活跃会话管理。
2. 身份与组织管理：用户、组织、用户组、应用凭据、目录同步（钉钉 / 飞书 / 企业微信）、SCIM 出入站供给、生命周期与邀请、MFA / Passkey / 社交账号绑定。
3. 集中授权与管理：应用注册、资源与权限码、角色与成员、组-应用访问、登录审计、风险控制、通知、仪表盘。

主要角色：终端用户（登录、自助中心）、管理员（管理台）、应用集成方（注册应用、接 API）。外部系统：企业应用（SSO 依赖方）、下游业务系统（REST / SCIM / gRPC / webhook）、企业 IM 目录、社交登录提供方、SMTP、对象存储（OSS / S3 / MinIO）、LDAP 客户端、RADIUS 客户端。

## 2. 运行时容器（L2）

| 容器 | 端口 | 职责 | 技术 |
| --- | --- | --- | --- |
| `brainid-web` | 4200 / 4201 / 4202 | 三个 React SPA：`oauth`（托管登录）、`mgpt`（管理台）、`uc`（用户中心），共享 `@brainid/api-client`（由 OpenAPI 生成） | React / TypeScript / Vite / nginx |
| `brainid-gateway` | 9000 | 唯一 HTTP 入口；按路径把 `/apis/brainid.tolim.cn/v1alpha1/**` 路由到三个后端，统一 CORS | Spring Cloud Gateway（WebFlux） |
| `brainid` | 9527 | 托管登录、OAuth 2.0 / OIDC 授权服务、SAML 2.0 IdP、CAS / JWT / Token 端点、用户中心 API、会话；可选内嵌 LDAP（:1389）与 RADIUS（:1812） | Spring Boot 4.2 / Java 25 |
| `brainid-mgpt` | 9526 | 管理后端：应用、身份、组织、组、角色、权限、访问、会话、同步（含 CDC）、SCIM client、通知、生命周期、审计、定时任务 | Spring Boot 4.2 / Java 25 |
| `brainid-openapi` | 9525（gRPC 9530） | 应用凭据保护的 REST 与 SCIM 2.0 端点；可选 gRPC IDM API | Spring Boot 4.2 / Java 25 / gRPC |
| `brainid-communal` | — | 三个服务共享的构建期库集合（数据模型、加密、数据源、Web、安全、锁、幂等、存储、认证、协议、身份 REST/SCIM、同步器）；不单独部署 | Java libraries |
| PostgreSQL | 5432 | 共享 `brainid` schema | PostgreSQL 18 |
| Redis | 6379 | 会话、congress ticket、OTP 码与 OTP 限流计数 | Redis 8 |

网关路由规则（brainid-gateway/src/main/resources/config/application.properties:10-20）：

- `brainid`：`authz/**`、`oauth2/**`、`oauth/v20/**`、`connect/**`、`metadata/**`、`sign/**`、`uc/**`、`auth/token/refresh`、`logout/saml`、`force/logout`、`onlineticket/**`。
- `brainid-openapi`：`open/idm/**`。
- `brainid-mgpt`：其余 `/v1alpha1/**` 兜底。

注意：LDAP 1389、RADIUS 1812、gRPC 9530 是协议直连端口，不经过网关；三者默认均关闭，需要显式开启（application-sso.properties:129-141、application-openapi.properties:135-137）。

## 3. 服务内部分解（L3）

- `brainid`（包名保留 `cn.tolim.brainid.sso`）：
  - 交互登录：登录、验证码、OTP、强制注销、组织域名路由（sso/interactive）
  - 授权服务：OAuth 2.0 / OIDC 授权、令牌、吊销、CIBA 与设备批准（sso/oauth + communal protocol-oauth20 / authorize）
  - 联邦协议：SAML 2.0、CAS、JWT、Token-based（communal protocol-*）
  - 用户中心 API：资料、密码、MFA、Passkey、社交绑定（sso/uc）
  - 会话与生命周期：验证码、邀请、congress ticket、会话持久化（sso/lifecycle）
  - 可选协议端点：内嵌 LDAP 目录（sso/directory，UnboundID）、RADIUS（sso/radius）
- `brainid-mgpt` 领域包：identity / organization / group、application / authorization / permission / access / action、login / security / session / risk、synchronization / sync / scimclient、notification / lifecycle、history / event / eventsourcing、dashboard / file / schedule。
- `brainid-openapi`：`identitys-rest`（REST IDM）、`identitys-scim`（SCIM 2.0）、gRPC（proto: `brainid/idm/v1/idm.proto`）。
- `brainid-platform`：面向 Java 应用的 OIDC 客户端 SDK（`sdk-core`、`sdk-sso`、`sdk-spring`），嵌入客户应用，不是 BrainID 运行时容器。

## 4. 前端结构

`brainid-web` 为 npm workspaces：`apps/oauth`、`apps/mgpt`、`apps/uc` 三个 Vite React 应用；共享 `packages/api-client`（OpenAPI 生成）、`authentication`、`i18n`、`share-ui`、`share-utils`。生产由 nginx 容器按 4200/4201/4202 映射三个站点（deploy/compose.yaml:166-189）。

## 5. 关键业务路径（结构推断的候选流程）

以下流程由路由、控制器、配置共同支撑，细节（分支、失败态、时序）尚未逐行核实，降级为候选路径；需要时交给 flow-visualizer 出时序图。

1. SSO 登录：浏览器访问企业应用 → 重定向到 BrainID `/authz/oauth/v20/authorize`（经网关）→ `oauth` SPA / brainid 完成登录（验证码、OTP、MFA 或社交登录）→ 建立会话（Redis）→ 回跳 `redirect_uri`；未提供 `redirect_uri` 时以一次性 congress ticket 移交给用户中心（README.md:106-110）。
2. 管理配置：管理员登录 `mgpt` 自己的登录页（不经 oauth 登录页）→ 管理台调用网关 → `brainid-mgpt` 维护应用、身份、角色、权限与访问清单（README.md:108-114）。
3. 应用接入与授权：应用注册 OIDC `client_id` / `client_secret`（公共客户端用 PKCE）→ 资源下维护权限码 → 管理员以角色/成员/组-应用访问授权 → 管理 API 提供 `functionList` 等资源列表用于菜单与按钮渲染（README.md:112-114）。
4. 目录同步与供给：`brainid-mgpt` 连接器从钉钉/飞书/企业微信拉取组织与用户 → 写入 PostgreSQL；CDC change feed 与 webhook 对外推送变化；SCIM client 向下游应用出站供给（brainid-mgpt/build.gradle:40-42；mgpt/sync、mgpt/scimclient；db/ddl/brainid_sync_cdc.sql）。
5. 可选协议接入：网络设备/VPN 走 RADIUS（:1812）；目录型遗留应用走内嵌 LDAP（:1389）；Java 应用可嵌入 `brainid-platform-sdk-spring` 过滤器（README.md:116-124）。

## 6. 数据与状态

- PostgreSQL 为单一共享 schema，三个后端共用同一连接配置（各 application-*.properties 的 datasource 段）。`db/ddl` 显示的数据域：authorization、lifecycle、mfa、oauth extensions、events、risk、notification、sync、sync CDC、actions、actions HTTP、tenancy、eventsourcing、file upload。
- Redis 存会话、congress ticket、OTP 码与 OTP 限流计数；`SERVER_PERSISTENCE=2`（默认）时使用 Redis（README.md:74-75、deploy/compose.yaml:5）。
- 会话语义：用户可有多个活跃会话；注销只结束当前会话；access/refresh token 绑定该会话（README.md:108-110）。
- `brainid_tenancy.sql` 说明数据模型含租户结构，但租户边界语义（隔离方式、使用范围）尚未核实，属于结构性证据，不等于已确认的多租户运行行为。

## 7. 证据强度与未知项

高置信（代码/配置直接确认）：容器划分与端口、网关路由与 CORS、三服务共享 PostgreSQL/Redis、SCIM/REST/gRPC 模块位置、同步器与存储实现、SPA 结构、协议模块集合。

中置信（结构存在，运行时行为未验证）：

- 社交登录、SAML、LDAP、RADIUS、gRPC 均默认关闭或依赖配置，实际启用状态取决于部署环境。
- CDC webhook 与 SCIM 出站供给的触发频率、失败重试、幂等策略未核实。
- 对象存储的实际使用点（哪些业务上传走哪个 provider）未逐一核实。

未知 / 待验证：

- 多租户/组织隔离的真实边界与强制方式（只有 DDL 结构证据）。
- 通知渠道全集（代码可见通知模板/日志，邮件已确认；短信等渠道未核实）。
- 生产部署编排（仓库仅有 Docker Compose；是否有 K8s/云编排不在仓库内）。
- 管理台 `mgpt` 登录与 `brainid` 会话的信任机制细节（README 只说明 mgpt 有自己的登录页）。

如需继续：可用 `flow-visualizer` 出登录/授权时序图，用 `deployment-topology-analyzer` 出 Compose 部署拓扑，用 `dependency-impact-analyzer` 评估跨模块改动影响。

## 8. 维护方式

- 结构变化后优先更新 `brainid.structurizr.dsl`（规范源），再同步 `brainid-container-overview.mmd` 与本文档。
- DSL 可在 Qoder 中以 Structurizr DSL 查看器预览；Mermaid 文件在 Markdown 预览中直接渲染。
- OpenAPI 文档由构建生成：`./gradlew :api-docs:generateOpenApiDocs` 与 `:api-docs:validateOpenApiDocs`（README.md:126-134）。