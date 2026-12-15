# 变更日志

BrainID 的重要变更记录在此。

## [Unreleased]

### 新增功能

- 面向业务应用新增 CAS 2.0/3.0 与 SAML 2.0 协议支持，覆盖 CAS 登录/登出、服务票据校验、
  Proxy Ticket 签发与校验，以及 SAML 元数据、SP 发起与 IdP 发起的 SSO 和单点登出。
- CAS 支持 PGT 回调、Redis 存储 PGT/PT、PGT 与票据有效期配置，以及代理目标服务注册校验。
- SAML 支持请求签名校验、带内嵌 `KeyInfo` 的断言与响应签名、基于 RSA-OAEP 与 AES-256 的
  断言加密、重放保护，以及 SP 签名与加密证书配置。
- 管理控制台支持 CAS 与 SAML 应用配置，包括协议端点、允许的服务地址、票据有效期、NameID
  配置及 SP 证书。
- 安全基础设置中的会话有效时间现已支持修改，并作用于认证服务、门户和管理控制台会话，允许范围
  为 300 至 604800 秒。

### 体验优化

- 所有应用协议模板新增中英文描述，管理控制台中的应用描述改为按当前界面语言返回。

### 问题修复

- SAML LogoutResponse 的 Destination 校验改为使用配置的 SP SLO 地址，不再错误地使用 IdP SLO
  地址。
- 门户在 OIDC 登录完成后会恢复此前被中断的 GET 或 POST 协议请求，包括以自动提交表单重放已保存
  的 POST 参数。
- 行为审计事件分组、事件类型名称、审计目标类型、邮件与短信模板名称和描述、默认邮件模板内容、
  邮件安全验证选项，以及应用协议、组织类型、身份源等后端枚举显示名称现在跟随当前界面语言
  返回，不再在中文界面显示英文。

### 其他变更

- 新增基于 Apereo CAS Client 4.1.1 与 OpenSAML SP 侧流程的自动化联调测试，覆盖服务票据、
  代理票据、签名 AuthnRequest、加密断言与 SLO。
- 新增 1.4.0 至 1.4.2 数据库迁移，用于 CAS/SAML 配置存储与 SAML 加密字段。
- CAS 票据使用哈希键存储于 Redis 并一次性消费，受票据有效期保护；PGT 回调限制在允许的 service
  同源地址内，代理目标服务必须是已注册的 CAS 服务地址。
- SAML 请求通过签名算法白名单、防 XSW 的签名配置校验、重放缓存与 LogoutRequest 强制签名进行
  校验；断言与响应可使用配置的 SP 证书进行签名与加密。
- 当要求请求签名时，SAML 元数据会声明 `WantAuthnRequestsSigned`。
- 更新日志统一按新增功能、体验优化、问题修复、其他变更分类，GitHub Release 发布说明改为带分类
  锚点和完整变更链接的中英双语格式。
 - 飞书发布通知改为结构化卡片，按新增功能、体验优化、问题修复、其他变更分组折叠展示，默认展开
   第一个分组并支持点击展开和收起。

## [0.1.0-beta.2] - 2026-12-14

### 问题修复

- OIDC 授权码兑换在跨实例间串行化，refresh token 使用常量时间比较，轮换后清理失效关联键，
  登出与改密流程会删除已保存的 OIDC 授权。
- 账号、组织、管理员、应用账号、身份绑定与会话操作在查询、默认项、更新与删除时均校验归属
  与应用范围。
- 审计载荷在持久化与索引前对密码、OTP、令牌、密钥、Cookie 与会话标识脱敏。
- 1Panel compose 不再内联生产凭据，启动时必须提供全部七个密钥环境变量；曾出现在历史版本中
  的凭据必须在部署前轮换。
- 密码重置流程在同一事务中执行密码策略、记录密码历史并清除强制改密状态；验证码重置密码禁止
  复用当前密码，账号改密会撤销会话及相关 OIDC 授权。
- 同步的外部用户与组织 ID 按身份源隔离，删除组织时同步清理成员与访问策略。钉钉与飞书回调
  返回准确的 HTTP 错误并在处理失败时交由提供方重试；飞书 URL 校验只返回 challenge，业务事件
  返回空确认。
- 长时间运行的 `@Lock` 操作会原子续租 Redis 锁，并在 Redis 短暂故障后继续重试；极短 TTL
  也会生成正的续租间隔。
- 审计索引失败不再丢弃 PostgreSQL 主记录，被审计方法抛出异常时也会清理审计上下文。
- 版本更新会使所有 Java 编译任务失效，避免增量编译后带版本号的 API 路由、OpenAPI 路径与生成
  客户端出现版本混用。
- Portal 与 MGT 会区分 401 和瞬态故障：仅 401 跳转 OIDC，5xx 与超时展示可重试的不可用页面。
  会话初始化不再触发重复 OIDC 跳转，管理端改为通过分页接口读取应用分组。
- 内置 nginx 规范化转发头，并在重定向中使用 `BRAINID_HTTPS_PUBLIC_PORT`；部署脚本按同一端口
  推导公开地址，通用 compose 也发布对应端口配置。

### 其他变更

- CI 现会安装 Java 25，并拒绝生成的 API 客户端及 Web workspace 版本文件发生漂移。
  `npm run version:sync` 与 `npm run version:check` 依据 `VERSIONS` 管理这些版本元数据文件。
- 回归测试覆盖 OIDC 授权码兑换与 refresh token 轮换、密码重置、账号归属边界、身份源回调、
  Redis 锁续租、审计脱敏与 Web 会话恢复。

## [0.1.0-beta.1] - 2026-12-14

### 新增功能

- 登录与 OTP 端点按客户端 IP 使用 Redis 计数限流，叠加于账号锁定与按收件人的 OTP 节流之上；
  每分钟阈值可通过 `brainid.security.rate-limit-login`、`brainid.security.rate-limit-otp-send`
  与 `brainid.security.rate-limit-otp-verify` 调整。
- 密码改用 Argon2 哈希（`{argon2}`）；既有 bcrypt 与 pbkdf2 哈希仍可校验。

### 问题修复

- 分页请求在边界校验：每页数量限制为 1-200，排序与筛选列表有数量上限，排序字段名必须为标识符
  格式。
- 管理端邮件模板预览改为在沙箱 iframe 中渲染，不再向页面注入原始 HTML。
- 定时维护任务通过 Redis 锁保证跨实例互斥，且锁键不再依赖内存中的 Bean 标识；用户自动解锁任务
  只加载已到解锁时间的用户。
- 门户与管理后台改为根据各自配置的公开基础地址生成 OIDC 回调地址，代理与令牌交换时不再丢失
  非默认端口。
- 第一方 CORS 允许 `PUT`、`PATCH` 与 `DELETE`，强制改密流程可以正常完成。
- 内置 nginx 在 HTTP 与 TLS 配置中都保留调用方 `Host` 与 `X-Forwarded-Host` 中的端口。
- 通用 compose 栈在应用容器内解析本地 `*.localhost` 域名。
- 存储文件端点经由统一错误边界报告失败，不再把基础设施错误信息返回给客户端。
- 所有应用关闭 open-in-view，请求不再全程持有事务。
- 废弃的 `RandomStringUtils` 静态方法替换为显式的 secure 实例 API。

### 其他变更

- 补充了 Redis 版 OIDC 授权服务、存储端点、分页校验、密码编码、锁键稳定性与邮件模板预览的
  自动化测试。
- 安全配置默认项与带前缀的 Redis 序列化器下沉到 core 与 support 模块共享，不再在每个应用中
  重复实现。

## [0.1.0-alpha.4] - 2026-12-12

### 新增功能

- 自包含访问令牌与 ID Token 新增 `user_type` claim（`user` 或 `admin`），userinfo 端点同样返回，
  第三方系统可据此区分类别。

### 体验优化

- 新增系统管理员改为从用户列表中选择已有用户提升，而不是创建新账号；移除管理员时账号回退为
  普通用户。
- 组织与用户列表不再包含管理员，管理员只出现在系统管理员页面。

## [0.1.0-alpha.3] - 2026-12-12

### 新增功能

- 门户与管理后台每 25 秒静默检查一次会话状态；在另一个窗口退出后，受影响的页面约半分钟内
  自动跳转登录，不再等到下一次用户操作。

### 问题修复

- 内置 nginx 不再转发 `X-Forwarded-Port`；此前在外部 TLS 代理后面该头是容器内部的 `8080`，
  导致应用生成的 `redirect_uri` 形如 `https://portal.example:8080/...`，无法通过 auth 服务的
  OIDC redirect 校验。
- 门户的账号绑定链接改为指向 auth 服务的绝对地址；此前绑定弹窗在门户域名下打开相对路径
  `/apis/.../authn/...`，显示门户的 404 页面。
- 未登录访客在会话状态确认前不再看到管理后台/门户的页面框架；路由守卫改为显示全屏加载，
  随后跳转登录页。

## [0.1.0-alpha.2] - 2026-12-12

### 问题修复

- 内置 nginx 不再用容器内的协议覆盖 `X-Forwarded-Proto`，而是透传上游代理的取值；外部代理终止
  TLS 时应用能正确推导 https 公开地址，修复授权端点因 OIDC `redirect_uri` 不一致返回 400 的问题。

## [0.1.0-alpha.1] - 2026-12-12

首次公开发布。

### 新增功能

- `brainid-auth` 单点登录服务与 OpenID Connect 提供方：密码、邮箱/短信验证码、钉钉与飞书
  登录、身份绑定，以及登录 SPA。
- `brainid-portal` 与 `brainid-mgt` 作为 OIDC 客户端，各自维护本地会话，支持 RP 发起退出与
  OIDC 后端通道退出，两个应用共享用户表。
- `brainid-mgt` 管理控制台：账号、用户组、身份源、应用、审计、认证方式、安全、会话监控与设置。
- `brainid-open-api`：OpenAPI 访问令牌，以及在构建中校验的仓库内 OpenAPI 契约。
- 身份源同步与审计模块。
- 后端异常、日志与 Bean Validation 消息本地化（`messages.properties` /
  `messages_en.properties`），以及共享的前端 `@brainid/site-i18n` 语言包。
- Web 工作区（`brainid-web`）：`@brainid/site-ui`、`@brainid/site-utils`、
  `@brainid/site-authentication` 与生成的 `@brainid/api-client`。
- 单容器部署：四个 boot jar、构建后的 SPA 与 nginx 由 supervisord 统一托管，以非特权用户
  运行，支持 TLS 模板、就绪探针，并在首次启动时生成随机初始管理员密码。
- GitHub Actions CI：后端构建与测试、OpenAPI 契约漂移检查、Web 类型检查与单元测试、
  Playwright E2E 冒烟测试，以及 Semgrep/Trivy/gitleaks 扫描。
- 发版流水线：将容器镜像发布到阿里云容器镜像服务。

### 其他变更

- 密码使用会话密钥经 AES-GCM 加密后提交；应用之间不共享会话，SSO 仅通过 OIDC 重定向完成。
- 容器以非特权用户运行，项目基于 GPL-3.0 许可发布。
