# 变更日志

BrainID 的重要变更记录在此。

## [Unreleased]

暂无变更。

## [0.1.0-beta.1] - 2026-12-14

### 新增

- 登录与 OTP 端点按客户端 IP 使用 Redis 计数限流，叠加于账号锁定与按收件人的 OTP 节流之上；
  每分钟阈值可通过 `brainid.security.rate-limit-login`、`brainid.security.rate-limit-otp-send`
  与 `brainid.security.rate-limit-otp-verify` 调整。
- 密码改用 Argon2 哈希（`{argon2}`）；既有 bcrypt 与 pbkdf2 哈希仍可校验。
- 补充了 Redis 版 OIDC 授权服务、存储端点、分页校验、密码编码、锁键稳定性与邮件模板预览的
  自动化测试。

### 变更

- 分页请求在边界校验：每页数量限制为 1-200，排序与筛选列表有数量上限，排序字段名必须为标识符
  格式。
- 管理端邮件模板预览改为在沙箱 iframe 中渲染，不再向页面注入原始 HTML。
- 定时维护任务通过 Redis 锁保证跨实例互斥，且锁键不再依赖内存中的 Bean 标识；用户自动解锁任务
  只加载已到解锁时间的用户。
- 安全配置默认项与带前缀的 Redis 序列化器下沉到 core 与 support 模块共享，不再在每个应用中
  重复实现。

### 修复

- 门户与管理后台改为根据各自配置的公开基础地址生成 OIDC 回调地址，代理与令牌交换时不再丢失
  非默认端口。
- 第一方 CORS 允许 `PUT`、`PATCH` 与 `DELETE`，强制改密流程可以正常完成。
- 内置 nginx 在 HTTP 与 TLS 配置中都保留调用方 `Host` 与 `X-Forwarded-Host` 中的端口。
- 通用 compose 栈在应用容器内解析本地 `*.localhost` 域名。
- 存储文件端点经由统一错误边界报告失败，不再把基础设施错误信息返回给客户端。
- 所有应用关闭 open-in-view，请求不再全程持有事务。
- 废弃的 `RandomStringUtils` 静态方法替换为显式的 secure 实例 API。

## [0.1.0-alpha.4] - 2026-12-12

### 新增

- 自包含访问令牌与 ID Token 新增 `user_type` claim（`user` 或 `admin`），userinfo 端点同样返回，
  第三方系统可据此区分类别。

### 变更

- 新增系统管理员改为从用户列表中选择已有用户提升，而不是创建新账号；移除管理员时账号回退为
  普通用户。
- 组织与用户列表不再包含管理员，管理员只出现在系统管理员页面。

## [0.1.0-alpha.3] - 2026-12-12

### 新增

- 门户与管理后台每 25 秒静默检查一次会话状态；在另一个窗口退出后，受影响的页面约半分钟内
  自动跳转登录，不再等到下一次用户操作。

### 修复

- 内置 nginx 不再转发 `X-Forwarded-Port`；此前在外部 TLS 代理后面该头是容器内部的 `8080`，
  导致应用生成的 `redirect_uri` 形如 `https://portal.example:8080/...`，无法通过 auth 服务的
  OIDC redirect 校验。
- 门户的账号绑定链接改为指向 auth 服务的绝对地址；此前绑定弹窗在门户域名下打开相对路径
  `/apis/.../authn/...`，显示门户的 404 页面。
- 未登录访客在会话状态确认前不再看到管理后台/门户的页面框架；路由守卫改为显示全屏加载，
  随后跳转登录页。

## [0.1.0-alpha.2] - 2026-12-12

### 修复

- 内置 nginx 不再用容器内的协议覆盖 `X-Forwarded-Proto`，而是透传上游代理的取值；外部代理终止
  TLS 时应用能正确推导 https 公开地址，修复授权端点因 OIDC `redirect_uri` 不一致返回 400 的问题。

## [0.1.0-alpha.1] - 2026-12-12

首次公开发布。

### 新增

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

### 安全

- 密码使用会话密钥经 AES-GCM 加密后提交；应用之间不共享会话，SSO 仅通过 OIDC 重定向完成。
- 容器以非特权用户运行，项目基于 GPL-3.0 许可发布。
