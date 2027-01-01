# 变更日志

BrainID 的重要变更记录在此。

## [1.0.1.1+R2027] - 2027-01-02

### 新增功能

- **首个稳定生产版本**：BrainID 1.0.1.1+R2027 是 大脑 ID（BrainID）首个稳定生产版本。历经 0.1.x 系列预览迭代与本次覆盖认证中心、用户中心、管理后台、开放平台及官方 SDK 的全面安全加固，核心登录、授权、会话、身份源与 OpenAPI 能力已完成端到端验证，具备生产环境部署与升级条件。

### 问题修复

- 加固认证中心、用户中心、管理后台与开放平台的授权与机密处理：Open-API 的 `application:write` 令牌不能再改写自身的 `open_api_scopes`、组织范围或登出回调 URL（必须使用 `system:write` 且只能是调用方持有的子集）；一方 UC/MGT 应用不能被修改或删除；被委派的管理员不能重置或修改内置超级管理员，也不能授予自己不具备的权限；只读的设置/应用/身份源接口改为返回掩码占位符与 `hasSecret`，不再回传解密后的机密（空值或掩码保存会保持原机密）；SCIM 与目录导出默认隐藏管理员账号。旧版 `password` 授权与交互登录使用同一认证策略并始终计入锁定；未知用户路径执行 dummy Argon2；PKCE 默认开启；refresh token 默认轮换；客户端断言校验 `jti` 防重放；隐式流强制 `nonce` 并拒绝通过 `response_mode=query` 传递令牌；OTP 以 HMAC-SHA256 静态存储；应用 `client_secret` 改为 Argon2id 校验器加 AES-256-GCM 信封；“记住我”不再接受 MD5 或后缀 key 的 SHA-256。
- 加固签名密钥与静态加密：Redis 中的内部 OIDC JWK 与各应用证书私钥均以 AES-256-GCM 加密（兼容旧值并惰性迁移），Redis 仅保留公钥与加密信封，建钥原子化，多把活跃密钥按 `kid` 轮换且 `/connect/jwks` 发布全部活跃公钥；外部 256 位主密钥（`BRAINID_SECURITY_AESMASTERKEY` 或 `_FILE`）优先于旧版 `security.aes_secret` 数据库行并在启动时校验；密文使用带版本号的 `v1:` 信封，兼容旧密文并在启动时重新加密；身份源 `appSecret` 静态加密；AES-CBC 严格校验 PKCS#7；文档化厂商协议例外；涉密结构体补充脱敏 `Debug` 与 `zeroize` 缓冲区。
- 加固协议处理与单点注销：SAML SSO/SLO 与统一协议登录共享每 IP 限流；SAML XML 解析限制消息大小（GET 解压与请求大小挂钩、POST 上限 256 KiB）、节点数量、拒绝 DTD、限制元素深度并在有界阻塞任务中执行可失败的限深规范化；SAML `SessionIndex` 改用与登出令牌一致的会话哈希，使 SLO 能匹配 SDK 会话；CAS/Form 登出令牌省略 `sid`（SDK 在无匹配时按 subject 回退删除）；JWT `id_token` 增加唯一 `jti`、`sid` 并回显 `nonce`；SAML CSRF 闸门真实验签而不是只检查 `ds:Signature` 是否存在；待确认同意令牌绑定发起用户并按协议原子消费；SAML 重放缓存故障时 fail-closed；统一登录保留 CAS `service`；新建/修改应用拒绝 Form GET 提交与 MD5 凭据编码；无 `id_token_hint` 的 `/connect/logout` 要求确认页或带 CSRF 的 POST。
- 同步加固三端官方 SDK（Python、Java、Rust）：五种协议的待登录状态 Cookie 绑定浏览器，SAML/JWT 非请求发起流程可显式启用，`jwksUri` 覆盖值仅接受绝对 http/https，JWT 处理 `nonce`/`jti`/`sid`，SAML 重放存储可配置，登出时按 subject 回退删除，Python 拒绝 DOCTYPE，Rust 使用 roxmltree 0.21.3 并限制节点/深度，凭据模型脱敏。
- 加固 Rust 内存、请求资源与构建：四个服务统一增加请求体上限、超时、并发上限与返回 500 的 `CatchPanicLayer`；健康探针绕过并发限制；后台任务记录 join 失败；CSRF 与锁表单缓冲有界；审计中间件减少多余拷贝；browscap 规则集不再 `Box::leak` 57 MB；存储提供方与 HTTP 客户端按设置版本缓存，上传并发有界且 S3 使用零拷贝响应体；MGT 管理员密码哈希移出 Tokio worker；工作区 release profile 启用 thin LTO、`codegen-units = 1`、剥离符号与溢出检查（保留 unwind，避免单个坏请求导致进程重启）。
- 修复可信客户端 IP 解析（issue #166）：MGT、UC 的 OIDC 回调与审计路径改用配置的可信代理网段解析 `X-Forwarded-For`，不再仅信任回环；畸形 CIDR 条目不会获得信任；认证中心启动时对非法可信代理配置报错退出；Redis 限流故障时使用有界进程内每 IP 回退计数；Redis 与 RabbitMQ 通过 `BRAINID_REDIS_TLS` / `BRAINID_RABBITMQ_TLS` 支持 TLS（`rediss://`、`amqps://`）。
- 为 Webhook 与登出通知增加统一出站 URL 策略：除显式开启的回环外强制 HTTPS，解析主机名并默认拒绝回环、私网、链路本地、元数据、CGNAT、组播与保留网段（`BRAINID_SECURITY_OUTBOUNDALLOWLOOPBACK` / `BRAINID_SECURITY_OUTBOUNDALLOWPRIVATE`），固定解析 IP 防止 DNS 重绑定，保持禁用重定向；审计事件投递按订阅应用与组织范围过滤并设配额；导出计数改用静态表映射。
- 加固 Web 边缘与供应链：CSP 移除 `unsafe-eval` 与内联脚本，增加 `object-src 'none'`、`base-uri 'self'`、`form-action 'self'` 并删除未使用的第三方源；nginx 显式配置 TLS 协议/套件、关闭 session ticket 并隐藏版本；弹窗校验 `event.origin` 并以显式 targetOrigin 回发；前端构建禁用 source map 并拒绝输出 `.map`，保留确定性混淆且不启用反调试技巧；部署时 nginx 与 Rust 服务使用不同用户，配合只读根文件系统、丢弃 capabilities、`no-new-privileges`、禁用 core dump、`*_FILE` 机密文件与按摘要固定的基础镜像；CI 运行带自定义 Rust 规则的 Semgrep（WARNING 级）、Trivy 镜像扫描、`cargo audit`/`cargo deny`、`bun audit`、vendor bd-token 任务、SHA 固定的 actions 以及带可用正对照的全历史 gitleaks；本地发布工具覆盖 cosign 签名、SBOM、校验和与签名清单，同时 CI 仍不接触镜像仓库。
- 轮换可达 git 历史中暴露的历史部署凭证（`2abab5bf` 之前的 PostgreSQL、Redis、Elasticsearch 与 OIDC 客户端密钥）；gitleaks 现在在默认规则集上扩展环境变量密文字面量规则并扫描全历史，使用按提交限定的基线让已泄漏提交保持为正对照可见，而新泄漏会阻断 CI。
- 修复 OIDC `password` 与 `refresh_token` 授权（以及授权码兑换）未校验应用访问策略的问题：无应用访问权限的用户无法再通过 `password` 授权获取令牌，撤销应用访问策略后既有 refresh token 不再继续换发新令牌；`password` 授权同时拒绝仍需修改密码（`needChangePassword`）的账号。
- 修复 Open-API 开放平台路由与 OpenAPI 契约不一致：补齐 `GET /account/login_records`、`POST /app/access_request/create`、`DELETE /app/access_request/cancel/{id}`、`GET /app/access_request/my_list`、`DELETE /session/device/remove` 五个此前返回 404 的用户自助接口，并将 `GET /session/list`、`DELETE /session/remove` 恢复为用户自助会话查询与下线（使用用户 OIDC JWT 与 `account:read` / `account:write` scope），不再误接到 MGT 会话管理接口。
- 修复 MGT 管理后台权限与错误处理：非忽略接口返回 HTTP 403 不再强制整页跳转 `/403`（改为提示权限错误，页面路由权限仍由 `RouteGuard` 拦截）；自定义字段定义、应用配置组织树与详情页授权列表等跨权限域请求增加权限守卫并按需懒加载，避免仅拥有本域查看或管理权限的管理员被踢出当前页面。
- 修复 MGT 在线会话监控对当前设备执行下线、按设备下线或全部下线时会连带撤销当前浏览器的认证中心 SSO 会话并触发后端登出回调，从而把当前管理员自身会话一并注销的问题：三类操作现在同时跳过当前 MGT 会话及其关联的认证中心 SSO 会话。
- 修复用户中心登录记录中一次管理后台登录同时显示两条记录、已通过认证中心 SSO 直接进入用户中心的登录不显示的问题：查询仅对时间窗口内成对出现的回调重复事件去重，并新增 `1.13.0` 迁移建立 `brainid_audit (actor_id, event_time)` 索引支撑查询与去重。
- 修复 OIDC 应用 SSO 审计事件（`brainid:event:app:sso`）直接信任 `X-Forwarded-For` 首个地址导致 IP 与归属地可被伪造的问题：统一通过可信代理解析规则结合 `X-Real-IP` 计算真实客户端 IP。
- 修复 `/user/profile/forget_password_code`、`/user/profile/prepare_forget_password`、`/user/profile/forget_password` 在 MGT 未登录场景被登录守卫拦截、在 Open-API 下缺少会话 Cookie 而恒失败的问题：MGT 提供公共重置入口，Open-API 按契约使用用户 JWT 与 `account:write` scope 调用并可按需创建会话 Cookie；验证码发送统一返回成功结果并对未知接收方不发送，消除管理员邮箱/手机号枚举与 500 误报。
- 修复官方 SDK 的 JWKS 验签一致性问题：Java 在缓存中存在同 `kid` 但签名不匹配时强制刷新 JWKS 重试一次（与 Python/Rust 对齐）；Python、Java、Rust 统一在请求 JWKS 前拒绝空字符串、`null` 或非字符串类型的 `kid`，同步更新 `SDK_CONTRACT.md` 与三端测试。
- 修复认证中心 MFA 发送验证码与验证接口只从 URL Query 读取 `method`、`code` 而登录前端通过表单 body 提交，导致短信、邮箱与 TOTP 二次验证全部返回 400 无法完成登录的问题：两个接口现在同时支持表单 body 与 query 参数。
- 修复登录后跳转参数 `redirect` 可被路径归一化（如 `/..//evil.com`）绕过生成 `//evil.com` 协议相对地址、登录后被重定向到站外的问题：对规范化后的路径再次校验，杜绝开放重定向。
- 修复强制修改密码（`need_change_password`）仅在 OIDC 授权码/隐式与 `password` 授权生效的问题：SAML、CAS、JWT、Form 协议与 OIDC 设备授权流在签发凭据前同样检查改密标记并引导至改密流程，改密后可恢复原授权请求；登出流程不受拦截。
- 修复 OIDC 设备授权流未校验应用访问策略的问题：设备码验证批准与 `device_code` 兑换令牌时均检查应用访问权限，无权限用户不能批准设备授权，已批准后被撤销应用权限的用户也无法再兑换令牌。
- 修复 Open-API 禁用用户、修改状态为禁用或删除用户时不终止会话的问题：上述操作现在按 MGT 相同语义吊销会话；认证中心复用 SSO 会话加载用户主体时同步过滤已禁用、锁定或已过期的账号；MGT 硬删用户与 Open-API 软删用户均同步清理第三方身份绑定，避免原钉钉/飞书身份因残留绑定无法重新登录或绑定新账号。
- 修复管理员 RBAC 越权提权：非超级管理员通过角色分配或创建管理员（含省略 `roleIds` 默认分配超管）授予内置超级管理员角色会被拒绝；只有超级管理员才能授予或默认分配 `super_admin` 角色。
- 修复软删除与遗留非部分唯一索引冲突导致二次操作报 500 的问题：新增 `1.13.1` 迁移将用户第三方绑定、应用访问策略、组织编码的唯一索引改为仅作用于未删除记录的 `WHERE is_deleted IS NOT TRUE` 部分唯一索引，使第三方账号解绑后重绑再解绑、应用访问策略移除后重加再移除、组织软删后同编码重建再软删均可正常执行。
- 修复 Open-API 创建组织在未传 `code`（契约中非必填）时写入 `NOT NULL` 列失败的问题：未提供编码时自动生成合法编码，显式提供重复编码时返回参数错误而非内部服务器错误。
- 修复密码策略两处绕过：MGT 与 Open-API 创建用户时将初始密码写入密码历史表（MGT 重置密码同时拒绝与当前密码相同），初始密码不再能被立即重置复用或一次改密后复用；MGT 与 Open-API 创建用户时按目标组织的成员范围匹配 `CUSTOM` 密码策略，组织级初始密码强度要求在建号时即生效。
- 修复出站登出通知与 Webhook 自动跟随重定向导致的安全与投递一致性问题：登出通知不再跟随 302/307 重定向，避免 302 丢失 `logout+jwt` 后仍因目标返回 200 被标记投递成功、以及 307 将签名 JWT 转发给非预期地址；Webhook 投递仅跟随符合安全 URL 规则的同源重定向，阻止跨源转发签名头与事件正文以及绕过非本地 HTTP 限制的盲 SSRF。
- 修复用户合并（`user_merge`）遗漏源用户 MFA 凭据与动态用户组例外的问题：目标用户已有的同方法 MFA 凭据与已配置的组例外优先保留，源用户独有的 MFA 凭据与组例外迁移至目标用户，避免合并后二次验证凭据残留于已删除用户或因缺少排除例外而获得额外应用权限。
- 修复管理后台静态用户组批量添加成员未去重、未校验用户存在的问题：重复或已是成员的 ID 幂等跳过，含不存在用户时整批返回参数错误且不产生界面不可见、阻塞删组的残留成员；同时修复用户详情「登录审计」时间列排序参数未生效的问题。
- 完善 OIDC 授权参数与 MFA 策略一致性：支持 `prompt=login`、`prompt=select_account`、`prompt=consent` 与 `max_age`（强制重认证在登录恢复后不死循环），隐式流未登录携带 `prompt=none` 时按规范回跳客户端 `error=login_required`；MFA 验证通过时重新评估当前认证策略，防止挑战有效期内新增拒绝策略被绕过；延长 SAML 重放缓存保留时间以覆盖请求 `IssueInstant` 允许的最大时间窗口，消除尾部重放窗口。
- 修复管理后台会话监控勾选「批量删除」仅撤销每行主 `sessionId` 而非合并行全部会话的问题：批量下线现在撤销所选行的全部 `sessionIds`；修复强制改密流程丢失登录前 `redirect` 导致授权确认页等原始目标无法恢复的问题（改密页仅携带经过安全校验的站内 `redirect`）。
- 修复官方 SDK 多处跨语言行为与契约不一致：Rust SDK 在 SAML 断言 `SubjectConfirmationData` 存在 `InResponseTo` 时也强制匹配并消费 pending 请求，本地退出同时吊销 `sid` 与 `subject`；Java SDK 拒绝表单用户名字段或 subject 字段与密码字段同名、CAS 响应 `cas:user` 为空但 `attributes.userId` 非空时按契约取 `userId` 建会话；Python SDK 对缺少 `ID` 的 SAML 响应使用内容哈希做重放防护；Rust SDK 的 `with_clock` 同步作用于默认内存 Store，JWKS 拉取串行化以避免并发重复请求与旧响应覆盖新缓存，axum 适配器回调请求体上限与 Java 对齐至 8 MiB（核心解码后 2 MiB 限制不变）。

## [0.1.14-ga] - 2026-12-31

### 新增功能

- 新增 OIDC、SAML、CAS、JWT 与表单协议统一的应用授权确认页：用户首次登录应用前需在带系统品牌、当前账号、应用信息、同意授权 / 拒绝授权与切换账号操作的授权页确认；管理员可在管理后台为应用开关登录授权确认，授权结果按用户与应用持久化。
- 新增应用访问审批流：应用支持「审批授权」模式，用户可在用户中心应用中心浏览应用、提交或取消带申请理由的访问申请，管理员可在管理后台查看待审批申请并通过或驳回；审批通过后自动授予用户应用访问权限，并记录审计事件、同步 OpenAPI 客户端。
- 重构用户中心账户区域为六项菜单：我的应用、基本设置、账号绑定、安全设置、设备管理与登录记录。「我的应用」新增全部 / 已登录过 / 尚未登录筛选与应用登录次数；「设备管理」展示跨应用统一的在线设备，包含会话 Token、设备与系统、IP 与归属地、登录与失效时间及注销操作；「登录记录」分页展示用户中心、管理后台与子应用登录历史及登录方式、结果、设备、IP 归属地与时间。顶部导航保留「我的账户 / 应用中心」胶囊切换（应用中心独立页面位于 `/apps`）。OIDC 子应用成功登录现在会记录应用 SSO 审计事件。

### 体验优化

- 统一服务命名：AUTH 为认证中心、UC 为用户中心、MGT 为管理后台、Open-API 为开放平台，并同步更新界面文案（含英文残留与用户中心表述）、审计事件标签、README 与架构图。
- 管理后台管理员权限支持自动同步刷新：窗口获得焦点、恢复可见及定时重新获取 `/setting/administrator/current`，菜单与页面权限变更无需手动刷新即可生效。
- 应用访问审批新增独立 RBAC 权限（`app:access_request:view` / `app:access_request:manage`），用于访问审批列表与审批操作，并为既有应用查看 / 管理角色回填对应权限。
- 角色权限选择改为树形分组勾选并全量展示权限目录；补齐管理后台菜单、页面、操作按钮与后端管理 API 的权限校验：无管理权限时页面只读展示且不显示写操作，修复创建应用页及认证策略 Tab 的权限错配，邮件 / 短信测试接口改为要求 `setting:manage`。
- 管理后台在线用户会话监控将同一用户跨设备的认证会话与客户端会话合并为一行展示，显示关联的全部设备 ID、会话 ID、应用编码与登录类型，并新增按用户「全部下线」操作（`DELETE /apis/brainid.tolim.cn/v1/session/remove_all`）。

### 问题修复

- 修复管理后台在线用户列表排除当前管理员会话、导致应用编码缺少 `mgt` 与当前设备未标记的问题；当前会话仍会保留在列表中并标记为当前设备，下线操作继续跳过当前会话。

### 其他变更

- 新增 1.11.0 数据库迁移：增加应用授权确认记录表、应用访问申请表及应用 `require_auth_consent` 配置列。
- 新增 1.12.0 数据库迁移：为既有角色回填应用访问审批权限。
- 同步 OpenAPI 契约与 `@brainid/api-client` 至 281 个操作，补充应用访问申请、应用授权确认配置与应用目录状态字段。
- 同步 OpenAPI 契约与 `@brainid/api-client` 至 283 个操作，补充账户登录记录、应用登录次数与登录状态筛选、统一在线会话字段及按用户全部下线接口。

## [0.1.13-ga] - 2026-12-30

### 新增功能

- 新增岗位管理：管理台支持岗位的新增、编辑、启停、删除、排序与成员维护（添加/移除用户），管理接口支持岗位列表、详情、成员分页查询与按用户查询岗位；岗位可作为应用访问授权、认证策略、密码策略的主体，并可在动态用户组规则中按岗位筛选；相关变更记录审计日志并同步 OpenAPI 契约与 API 客户端。
- 新增组织与用户扩展字段：管理员可按用户或组织作用范围定义扩展字段（文本、数字、日期、布尔与下拉选择，可配置必填、选项、排序与启停），管理台提供定义管理并在用户与组织的新建、编辑表单中动态渲染，在用户详情展示扩展字段与所属岗位；用户扩展字段持久化到用户扩展 JSON 并可用于动态用户组自定义字段筛选，组织扩展字段持久化到组织表；用户与组织的创建、更新接口及 Open API 同步支持 `customFields` 校验与读写，相关操作记录审计日志。
- 新增可配置的系统名称与系统图标：管理员可修改部署的系统名称（1–50 个字符，拒绝 HTML 标签与控制字符），上传不超过 2MB 的 PNG/JPG/SVG/ICO 图标（SVG 会校验并拒绝脚本与外部引用）并预览、移除或恢复默认，并可刷新全局配置缓存；系统名称与图标将应用于浏览器标题、favicon、登录页与管理台品牌区、关于页面及邮件模板。auth、UC、MGT 提供公开配置与图标接口，修改接口仅限管理员访问，并记录包含修改前后值的审计日志。
- 新增官方 BrainID 平台 SDK，位于 `platform/`：Python（`oapi-sdk-python`，Python 3.10+，核心零第三方依赖）、Java（`oapi-sdk-java`，Java 17+，纯 JDK 核心）与 Rust（`oapi-sdk-rust`，独立 Cargo package）。三套 SDK 均遵循同一行为契约，完整实现 OIDC（授权码 + PKCE S256）、SAML 2.0、CAS、JWT 与表单五种协议的统一登录；本地会话与 `sid -> 会话` 映射；通过 `/connect/jwks` 验签并校验完整 claims 的退出通知接收端点；L1 挑战应答与 L2 会话检查上线验证；本地退出接管并携带完整参数 302 跳转到 `/connect/logout`；带 `sid`/`sub`/`jti` 吊销检查及可选 introspection 的无状态 Bearer 校验；可选的 RabbitMQ 退出通知消费者；以及支持令牌获取、缓存、401 自动刷新、自省、吊销与轮换的 Open API 客户端。
- 为 SDK 提供框架适配：Python 支持 WSGI、ASGI 与标准库 HTTP 服务器；Java 支持 JDK HttpServer、Jakarta Servlet 与 Spring Boot 3.5 自动配置；Rust 通过 feature 提供 axum 路由、提取器与中间件。
- 新增跨语言 SDK 行为契约 `platform/SDK_CONTRACT.md` 与共享一致性测试夹具 `platform/contract-fixtures/`（仅用于测试的密钥、令牌与 SAML 响应），并提供 `platform/verify.sh` 一键运行三套 SDK 测试。
- 新增细粒度密码策略：管理员可创建多条按优先级匹配的密码策略，支持所有用户或自定义用户范围（用户、用户组、组织）及排除用户，单独配置密码长度、复杂度、有效期提醒、重复字符、用户信息检查、历史密码、非法序列与弱密码规则，未命中时回退全局默认策略；管理台支持列表、编辑、启停、删除与排序，所有改密、重置密码与密码过期任务按生效策略执行，并记录审计事件。
- 新增管理员 RBAC 权限模型：内置超级管理员角色并兼容既有管理员，支持自定义角色、分组权限目录、启用/停用/删除角色及为管理员分配角色；管理台接口集中鉴权并默认拒绝未授权访问，菜单与路由按权限展示和拦截。
- 认证策略支持按策略限制多因素认证方式（短信、邮箱、TOTP）：登录二次验证挑战与验证仅允许全局启用且策略允许的方式，无可用方式时失败关闭；管理台认证策略表单支持选择允许的 MFA 方式。
- 管理台会话监控与用户中心自助会话管理支持查看跨应用、跨设备的 BD-Token 会话，并可按单个会话或设备强制下线，级联撤销相关令牌会话并沿用统一退出通知。
- 新增界面配置：原「系统配置」统一为「界面配置」页面，系统名称与图标作为登录页标题与 Logo 的统一来源；登录页副标题、背景、页脚文案、版权信息、全局主题色均提供默认内容，背景与全局主题色从预设选项中选择，支持默认主题与页脚显示开关，统一保存与恢复默认；公开系统配置接口统一下发，登录页与全局主题按配置生效。

### 体验优化

- 系统配置页面改为与其他设置页面一致的卡片布局，调整表单列宽并保留页面顶部操作按钮。

### 问题修复

- 修复应用列表显示内置 UC / Console 应用且图标显示为 OIDC 模板图标的问题：管理台与用户中心的应用列表、概览应用数量不再计入内置应用，种子应用补齐 BrainID 默认图标。
- 修复关闭 `BRAINID_SESSION_COOKIE_SECURE` 时 `__Secure-` 会话 Cookie 缺少 `Secure` 属性、导致浏览器丢弃登录会话并出现 `EX900005` 数字签名验证失败或重置密码 401 的问题；会话 Cookie 现在始终携带 `Secure`。
- 修复 UC 与管理台 OIDC 登录仅保存单个待处理授权请求，导致多标签页、刷新旧回调或会话轮换后出现 `authorization_request_not_found` 与 Whitelabel 401 页面的问题：会话现在可同时保留多个待处理授权请求，过期回调在已登录时返回首页，未登录时重新发起登录或显示可重试页面。
- 修复账户已锁定后继续尝试登录会累加失败次数并延长锁定时间的问题；输入正确密码的锁定或禁用账户现在会收到明确提示，错误密码仍返回通用登录失败信息。

### 其他变更

- 重写中英文 README 与架构图，覆盖四个 Rust 服务、统一 `/connect` 协议接入面、BD-Token 会话内核、动态用户组、认证策略 / 多因素验证、Open API 集成能力以及官方 Python / Java / Rust SDK。
- 将 SDK 测试夹具加入密钥扫描白名单，修复 SDK 测试中的 Semgrep 问题，并移除仓库中已下线的内部设计文档。
- 更新 `AGENTS.md` 与 `.agents/rules/` 下的全部规则，补充官方平台 SDK、CodeGraph 使用方式与手动 `codegraph sync` 兜底规则、统一 `/connect` 协议接入面、BD-Token 会话模型、版本与验证约定，并修正变更日志、安全和前端规范说明。
- 将本地中间件 Compose 项目重命名为 `brainid-middleware`，显式命名 `brainid-middleware-{postgres,redis,rabbitmq,elasticsearch}` 容器，应用容器命名为 `brainid`，并同步更新 E2E 辅助脚本默认容器名。
- 新增 1.9.0 数据库迁移：增加细粒度密码策略及作用对象表、管理员角色/角色权限/管理员角色关联表、认证策略 `mfa_methods` 列，并初始化内置超级管理员角色与既有管理员授权。
- 新增 1.10.0 数据库迁移：增加岗位与岗位成员表、扩展字段定义表，并为组织表增加 `custom_fields` 列。
- 同步 OpenAPI 契约与 `@brainid/api-client` 至 275 个操作，补充岗位管理、扩展字段、用户/组织 `customFields` 与 `POSITION` 策略主体枚举，并更新审计事件类型、RBAC 权限项与中英文文案。
- 同步 OpenAPI 契约与 `@brainid/api-client` 至 257 个操作，补充密码策略、管理员角色权限、会话设备下线、系统界面配置及新增审计事件类型与中英文文案。

## [0.1.12-ga] - 2026-12-28

### 新增功能

- 新增动态用户组：可按用户属性、账号状态、时间、组织部门（含子部门）和是否绑定第三方身份组合筛选成员，支持「且 / 或」条件组、规则预览、立即刷新、启用停用和只读成员列表；规则、用户或部门变化后会自动重算成员，认证策略和应用访问策略随即生效，Open API 写用户后也会触发刷新。
- 管理台新增动态用户组的新建、规则编辑与预览、启停和刷新入口，并补齐中英文文案；管理接口、审计事件、OpenAPI 契约和 API 客户端同步更新。
- 动态用户组支持异步重算与「计算中」状态、规则变更历史、手动例外名单（手动加入与手动排除）、嵌套用户组条件和自定义扩展字段筛选；成员重算改为后台队列执行，管理页面会显示重算状态并自动刷新，保存规则不再等待全量计算。
- 统一对外协议接入面：OIDC、SAML、CAS、JWT 与表单协议端点全部收敛到 `/connect/{appCode}/...` 命名空间，OIDC 发现文档、SAML metadata、CAS 校验和各协议回调均从应用基址派生；统一登录入口为 `/connect/{appCode}/login`，唯一登出入口为 `/connect/logout`，旧 `/oauth2/*`、`/userinfo`、`/sso/*`、`/apis/.../authorize/*` 路由与 nginx 对应 location 全部下线。
- 新增统一登录入口：`/connect/{appCode}/login` 按应用协议把请求分派到 OIDC、SAML、CAS、JWT 或表单协议的现有处理器，保留协议查询参数、认证请求、会话确认与 CSRF 校验，所有协议仍继续对外支持。
- 全量补齐业务系统 Open API：在保留原有 20 个接口的同时开放 MGT、UC 与 Auth 的 203 个业务接口，覆盖用户组、用户完整生命周期、组织、应用与协议配置、认证策略/MFA/身份提供方、身份源同步、会话与令牌、审计统计、系统设置/存储、管理员、用户自助资料与找回密码；`/app/list` 按令牌类型兼容管理列表与当前用户应用列表。
- Open API 管理能力采用显式 scope 隔离（目录、应用、认证、身份源、会话、审计、统计、设置、管理员、存储、集成），用户自助接口必须使用用户 OIDC JWT 访问令牌，并由 Open API 调用 auth introspection 校验令牌类型与用户状态；管理台应用配置页同步提供全部新 scope 及中英文文案。
- 新增应用访问令牌管理接口：支持令牌自省与过期时间查询、主动吊销和轮换（续期），并且只能操作当前应用自己的令牌。
- 新增业务系统集成能力：支持签名 Webhook 订阅与投递记录、测试投递、导出/重试与审计事件驱动的用户/组织/用户组事件；提供只读 SCIM 2.0 Users/Groups 增量同步、全量/增量目录导出，以及按应用控制 Webhook、SCIM 与导出开关的集成配置。
- 新增统一单点退出：`/connect/logout` 是唯一登出入口，结束中央会话时撤销该账号全部设备、全部应用的会话与授权，并按统一的会话-应用登记向所有参与应用发送 RS256 签名的 `logout+jwt`；退出通知同时通过应用 `logout_notification_url` 的 HTTP POST 与 RabbitMQ `brainid.logout.notification` 发布，支持超时、重试、幂等与逐应用 issuer/audience 校验。
- 新增强制退出通知接入：所有应用（含 UC、MGT）必须配置退出通知 URL，缺失时管理台更新/启用和 OIDC、SAML、CAS、JWT、表单协议登录均被拒绝；UC 与 MGT 由初始化器登记为普通应用记录并接受同一退出契约，不再有内部客户端或专用 `/sso/slo` 接收器。

### 问题修复

- 修复 RabbitMQ 中未绑定 `brainid.logout.notification` 订阅队列时退出通知被误判为失败的问题：事件副本改为非强制路由发布，HTTP 投递状态不再因无订阅者而标为失败。
- 修复 RabbitMQ 发布连接空闲 60 秒后因心跳超时断开的问题：将阻塞的命令等待移出 lapin 运行时，保持心跳与 IO 任务正常运行。

### 其他变更

- 用户组新增类型、筛选规则、启用状态和最近刷新时间字段（1.6.0 数据库迁移）。
- 新增异步重算状态、规则历史、手动例外、会话应用登记与退出通知投递相关的表和字段（1.7.0 数据库迁移）。
- 新增 Open API 集成配置、Webhook 订阅/投递/游标表（1.8.0 数据库迁移），并在 open-api 启动时运行身份源同步与动态用户组刷新/Webhook worker。
- 上线自研 BD-Token 认证授权内核：统一承载应用会话、OIDC/OAuth2 访问与刷新令牌记录、Cookie 槽位信封、SSO/SLO 状态与权限检查，登录态统一存储在 `brainid:bdtoken:v1:` 前缀下；实现位于 `vendor/bd-token`，Rust 集成 crate 为 `brainid-bd-token`，OIDC 适配模块为 `oidc_bdtoken.rs`，环境变量更名为 `BRAINID_OIDC_BDTOKEN_MODE`，数据库存储表更名为 `bd_token_storage`。升级后旧会话与旧令牌不会跨前缀复用，需要重新登录，并请按新名称配置环境变量及迁移旧数据库存储表。
- 用户组模块并入 `brainid-core::user_group`：删除独立的 `brainid-user-group` crate，规则引擎、评估、引用校验、刷新状态机与集成测试迁入 `brainid-core`，MGT 与 open-api 改为直接使用 `brainid_core::user_group`，同步移除相关 workspace 成员和依赖。
- 按仓库注释规范清理 BD-Token 相关 Rust 源码、vendored 清单与 SQL 中的块注释、文档注释、作者标签、横幅和模板化注释；删除过期的迁移规划文档与 PoC 文件。
- 移除 UC/MGT 内置 OIDC 客户端注册、签名 S2S SLO 推送与 `/sso/slo` 接收端，更新部署 compose、nginx 模板、e2e 脚本、fixture seed 与迁移契约文档以匹配统一协议路由、强制退出通知和 MQ 退出事件。
- 更新单元测试、集成测试、OpenAPI 客户端校验与部署回归测试，覆盖统一 `/connect` 路由、强制退出通知门槛与投递、MQ 消息格式以及合并后的 `brainid_core::user_group` 模块。
- OpenAPI 契约与 `@brainid/api-client` 同步扩展至 228 个操作，补充集成接口、令牌管理接口、鉴权声明及 Open API 能力说明文档；open-api 增加路由器构建、权限映射与集成能力单元测试。
- 稳定滑动会话过期时间断言以消除 CI 时序抖动，并在依赖合并后同步 `Cargo.lock`。
- 升级工作区与 Web 依赖，包括 lapin 4、rand 0.10、getrandom 0.4、p256 0.14、x509-parser 0.18、roxmltree 0.21、toml 1.2、num-bigint 0.5、antd、@umijs/max、axios 与 rimraf。

## [0.1.11-ga] - 2026-12-24

### 新增功能

- 新增浅色、深色与跟随系统主题：认证服务、用户中心和管理台均可切换主题并记住选择，表单、弹窗、提示和图表会随主题同步适配。

### 体验优化

- 重做认证登录页：采用左右大圆角分栏，左侧以品牌视频作为静音、自动、无缝循环背景，仅保留品牌与「一个身份，连接每一次访问」标题；右侧保留全部登录与认证流程。胶囊式标签、输入框和主按钮统一使用 BrainID 暖橙主题，并适配手机、亮暗主题与减少动态效果。
- 为认证、用户中心和管理台统一暖灰与 BrainID 暖橙视觉：集中管理颜色、圆角、阴影、间距与克制动效，重做用户中心账户页以及管理台的侧栏、顶栏、卡片、用户菜单和主题/语言入口，并兼顾窄屏导航。
- 管理台仪表盘卡片与图表适配亮暗主题，优化信息层级与自适应布局，修复图表溢出并让图表随容器变化自动调整尺寸。
- 统一登录和重置密码流程的控件细节：让顶部品牌与工具组对齐、去掉品牌白底胶囊，并统一验证码、新密码等输入框的图标、按钮与页面样式。
- 改善键盘操作与主题容错：用户菜单支持点击和 Enter/Space 键打开，错误备用页保持当前主题，损坏的本地主题偏好会安全回退到跟随系统。

### 问题修复

- 修复同一用户重新登录后，在用户中心注销时因旧 ID Token 的会话 ID 与当前会话不一致而返回 `invalid_token` 的问题；现在注销仍校验客户端、回调地址和当前用户，并正常结束当前会话。
- 修复忘记密码验证码与新密码输入框、身份绑定密码框残留的蓝色双色图标，改用主题中性描边色；同时修复侧栏折叠图标对齐、滚动条位置、组织树弹层配色及错误页、重置密码页的主题样式。

### 其他变更

- 更新前端开发规范与已批准依赖，记录共享主题、动效、图标与状态管理的接入约定，并将管理台图表库切换为 `@ant-design/plots`。

## [0.1.10-ga] - 2026-12-24

### 问题修复

- 修复 OIDC 安全与协议一致性问题：开启 PKCE 不再自动允许 `none` 客户端认证，已保存配置中的该豁免会被剔除；停用应用不再能继续刷新令牌；ID Token、access token 与 logout token 的 `sub` 统一为不可变的用户 ID；设备授权会重新校验应用访问策略，并在 POST 中要求 CSRF 确认，已有同意不再跳过确认页；implicit 流程执行同意检查；ID Token 的 `sid` 绑定本次授权会话；password grant 失败不再区分用户名是否存在；refresh token 重放会撤销整个令牌族。
- 修复登录与会话安全：伪造的 remember-me Cookie 不再累加账号失败次数，自动登录时轮换会话 ID；OTP 登录按邮件或手机号渠道匹配账号；TOTP 失败次数按用户持久累计；未知登录地区按区域外策略处理；修改或重置密码会吊销 auth 的 SSO 会话；`/user/update` 不能再修改内置管理员；审计记录不再保存原始 session ID。
- 修复 UC 协议端点：协议 SLO 的 GET 请求改为只读确认页，POST 需要 CSRF 或已签名的协议凭证；协议端点限制请求体大小与参数白名单，并按 IP 限流；匿名 JWKS 刷新增加冷却且不阻塞登录 JWKS；SAML LogoutResponse 校验 IdP 的 SLO Destination；SAML 文本节点合并与规范化保持一致；签名 SAML SSO POST 与签名 LogoutRequest 保留。
- 修复 OpenAPI 与同步服务：app-account 列表与创建强制组织范围；access_token 限流键统一 client_id 大小写；同步用户未设置默认密码时随机生成，不再使用字面量 `null`，同步与审计日志不再输出密码哈希和个人数据；乱序回调可重试，飞书缺手机号容错，审计队列有界。
- 修复 MGT：审计多选筛选、排序与 RFC3339 时间范围生效；会话有效期与并发上限设置实际生效；管理员重置密码改为 JSON body；管理员部分更新不再意外清空联系方式；应用账号密码兼容 URL-safe Base64；密码策略拒绝 min>max；GeoIP 可切回系统默认。
- 修复基础层与部署：RabbitMQ 会话撤销与配置刷新改为每实例独立队列，缺失处理器不再静默 ACK；带锁路由只在需要时读取请求体并限制为 2MiB；全局响应不再全量缓冲；数据库与 RabbitMQ 凭据不再回退到硬编码默认值。
- 补齐剩余协议边界：已认证浏览器的协议 SSO POST 缺少 CSRF token 时改为同源确认页并保留原始字段，匿名请求仍继续登录流程，已签名 SAML AuthnRequest 可直接放行；匿名会话限流通过 Redis 跨实例共享并使用配置的可信代理 IP 解析；SAML `ForceAuthn` 会触发重新认证且不会循环，`IsPassive` 返回已签名的 `NoPassive` 响应。
- 修复前端：UC/MGT 注销失败不再返回自动登录入口；忘记密码仅在服务端确实成功时提示成功；时间范围带时区；UserSelect 多选不清空候选；Dashboard 丢弃过期响应；初始语言写入 cookie；密码策略前端联动校验；GeoIP 系统默认可回退。

### 其他变更

- 管理员重置密码接口的 `id` 与 `password` 从 query 参数改为 JSON body，相关 OpenAPI 契约和 api-client 已同步更新。
- 修正 migration README 中仍写 1.1.0–1.5.0 的过期范围说明。
- 升级到 0.1.10 后，请在所有旧实例下线后使用 `cargo run -p brainid-rabbitmq --example prune_legacy_queues` 清理 RabbitMQ 中遗留的旧共享队列 `brainid.config.refresh`、`brainid.session.revoked` 与 `brainid.config.refresh.retry`（默认只读检查；`--apply` 仅以 `if_unused` 保护删除零消费者队列）。新版本为每个实例声明独立队列并广播事件，旧队列会持续收到消息但不再被消费。数据库与 RabbitMQ 凭据现在必须显式配置，缺失时启动失败，不再回退到 `brainid/brainid`。

## [0.1.9-ga] - 2026-12-24

### 问题修复

- 修复 SAML 签名校验可被 Signature Wrapping 绕过、Exclusive C14N 规范化与标准实现不兼容的问题；在严格校验签名引用、算法与 Transform 的同时，兼容 Java/OpenSAML 的 WithComments C14N 与 ECDSA-SHA256/384/512 签名。
- 按 0.1.7 兼容 OAuth2 交互：仅申请 `openid` 时 ID Token 的 `sub` 仍使用 username，已有设备授权跳过确认页，implicit 支持旧 nonce/`response_mode=query` 行为，refresh token 重放不再撤销整个令牌族；retired token 的撤销与自省安全返回；支持读取旧 Java `OAuth2Authorization` Redis JSON。password grant 失败计入账号锁定改为 `BRAINID_AUTH_PASSWORD_GRANT_LOCKOUT` 可选项（默认关闭），IP 限流仍生效。
- 恢复 0.1.7 的 Form MD5 凭据编码与 SameSite=None 默认值；MGT `PUT /user/update` 重新应用提交的 `status` 并在停用时撤销会话；自动解锁保留手工锁定保护，同时兼容升级前按 `update_time` 判断的旧自动锁定记录。
- 修复 OTP 校验并发重放、会话终止漏掉认证服务 JSON 会话、并发会话上限可经 OIDC 授权绕过、自动解锁会解除手工锁定，以及 OTP 依赖错误被误报为验证码错误的问题。
- 修复 OIDC 应用允许列表无法清空、邮件/对象存储与钉钉/飞书身份源密文未按 `security.aes_secret` 解密（身份源保存时重新加密，API 保持明文）、身份源 `portal`→`uc` 审计记录和 UC 旧 Cookie 槽位无法读取、已保存的 CSP 设置未生效，以及密码复杂度规则实际放宽的问题。
- 修复对象存储上传/下载 provider 均未实现，以及 OpenAPI 客户端上传文件把 File 放进 query 参数导致上传失败的问题。
- 修复 CAS 一次性票据可并发重放并为 Redis 6.0/6.1 提供原子 Lua 回退、UC 本地会话不复核账号状态、身份源 webhook 时间窗过短/缺少重放保护及旧版飞书回调元数据缺失，以及 UC 的 OTP 发送恒失败导致联系方式变更不可用的问题；钉钉事件回调按 AppKey 解密，不再强制要求 CorpId，同时兼容以 CorpId 作为解密归属键。
- 修复审计 IP 可通过 X-Forwarded-For 伪造、只填一端的时间过滤被忽略、审计写入失败被静默丢弃、Elasticsearch/短信客户端缺少超时与 Elasticsearch 凭据未使用的问题；Elasticsearch 超时恢复为 Java 的 10s/30s，反序时间范围恢复返回空结果，GeoIP 设置键统一为 `geoip.config`。
- 修复 RabbitMQ 会话撤销与配置刷新队列在离线时丢失、失败消息被确认丢弃的问题；修复同步锁失去续租后仍继续写入、身份源停用后定时任务残留的问题。
- 修复 OpenAPI 用户创建/删除与用户更新/详情非事务（更新与详情现为同一事务）、app account 创建错误拒绝未配置组织范围的 0.1.7 客户端、access_token 端点响应兼容旧版 200 envelope 且带可配置限流/退避，以及 MGT OIDC JWKS 未知 kid 不主动刷新的问题。
- 修复 MGT 用户详情内联修改状态绕过停用会话撤销、组织访问策略级联提交扩大授权、认证策略只能管理第一条、筛选参数失效、登录邮箱校验前后端不一致以及用户选择器失败后状态不清除等前端问题。
- 修复 MGT 初始化并发竞争、Dockerfile 与 CI Node 版本不一致、通用 compose 提供已知默认密钥、TLS 模式 8080 仍返回静态页面、迁移锁与 bootstrap 并发，以及 bootstrap 下载依赖未校验等部署问题；MGT/UC 渲染页面与 nginx 静态页补齐 CSP。
- 统一后端日志与错误文案到双语 i18n 资源，并将协议代码中直接使用的密码学库调用收敛至共享 facade。
- 修复第三方登录读取身份提供方 JSON 配置时按 TEXT 解码，导致点击飞书/钉钉登录后跳回登录页的问题。
- 修复用户软删除仍占用手机号、邮箱与用户名唯一索引，导致身份源同步删除上游已不存在的用户时触发 `uk_user_phone` 冲突并回滚的问题；用户唯一索引现在只约束未删除记录，新增升级前迁移会按确定规则软删除重复的未删除用户、清空冲突的联系方式并回填 `is_deleted`，保证 1.5.1 部分唯一索引可安全建立。

### 其他变更

- 新增 scripts/tests 部署与版本一致性回归测试，并纳入 bash scripts/verify-all.sh。
- 更新 route-coverage.py 从 VERSIONS 读取契约版本，version:check 同步校验 Node 版本、Dockerfile 与路由覆盖脚本。
- 通用 compose 部署需从 deploy/.env.example 复制 .env 并设置必填密钥；相关 README 与 AGENTS.md 已同步。
- 新增 `BRAINID_AUTH_PASSWORD_GRANT_LOCKOUT`（默认 `false`）、`BRAINID_OPENAPI_ACCESSTOKENRATELIMIT`（默认 `60`）与 `BRAINID_OPENAPI_ACCESSTOKENFAILURETHRESHOLD`（默认 `5`）配置项及 README 说明。

## [0.1.8-ga] - 2026-12-23

### 新增功能

- 新增多因素验证（MFA）：可在「认证管理 → 多因素验证」启用短信验证码、电子邮箱验证和 OTP
  口令（SHA-256 TOTP，首次使用引导绑定）；认证策略要求二次认证时，登录流程进入二次验证，用户
  从可用方式中选择并完成验证。人脸识别和指纹识别暂未接入。挑战 5 分钟内有效，失败次数达到
  上限后失效，需要重新登录。
- 新增登录认证策略：可在「安全设置 → 通用安全 → 认证策略」按用户、用户组或组织机构（含
  下级组织）自定义范围并排除用户，配置时间范围、省级登录区域、允许/拒绝以及是否需要二次
  认证。启用策略按优先级匹配、首条命中生效；未命中时默认允许登录。策略只对新的交互式登录
  生效。

### 体验优化

- 后端整体重构为 Rust（axum + Tokio）：认证、会话、单点登录、OIDC/OAuth2、JWT/CAS/SAML 协议托管、
  用户中心、管理控制台和 OpenAPI 现在由四个独立的 Rust 服务提供，现有 HTTP API、数据库结构和
  前端调用保持兼容。
- 启动速度大幅提升：本机实测四个服务从进程启动到开始监听的时间分别约为 auth 51ms、mgt 45ms、
  uc 12ms、open-api 10ms，均在 0.06 秒内；原实现相同机器上的启动日志为 5.6–7.3 秒，约提升
  100 倍。容器镜像不再包含 JVM，部署扩容和新实例就绪都更快、资源占用更低。
- 高频路径运行更快更稳：使用异步 I/O 与 PostgreSQL、Redis 连接池替代原运行时，减少线程调度
  和 JVM 垃圾回收带来的停顿；登录、会话读取、OIDC 回调、权限校验和审计写入等请求响应更快，
  并发登录和大规模在线会话下的吞吐与尾延迟表现更稳定。
- 会话与令牌路径更轻量：会话、OpenAPI 访问令牌和协议记录改用 Rust 原生 JSON 与纯文本 Redis
  key，移除旧二进制序列化编解码开销，降低 CPU 占用并便于直接观测和排查。
- 安全能力同步加强：密码策略、登录限流、可信代理校验、MFA、登录认证策略和会话撤销统一走
  Rust 认证流程；登录、OTP、身份绑定和协议授权受同一套策略约束，并持续通过密钥扫描、代码扫描
  与端到端验证。
- 部署运维更简单：默认配置集中在 `config/default.toml`，可用环境变量覆盖；首次启动自动创建
  根组织、默认应用分组、默认设置和管理员，初始密码随机生成并写入仅当前用户可读的文件。
- 质量保障加强：补充 Rust 单元测试以及基于真实 PostgreSQL / Redis 的认证 HTTP 契约测试，覆盖
  登录、会话、授权和协议等关键链路。升级后既有 Redis 会话与 OAuth 授权状态需要重新登录一次。

## [0.1.7-ga] - 2026-12-21

### 问题修复

- 修复退出登录时的竞态：`AuthProvider` 不再在跳转单点登出地址之前清空当前用户，避免路由守卫抢先
  发起 OIDC 授权请求并自动登录回原页面。

## [0.1.6-ga] - 2026-12-21

### 问题修复

- 修复 0.1.5-ga 启用身份源时 open-api 启动失败的问题：身份源事件同步处理器不再强制依赖仅部分应用
  提供的会话 Bean。

## [0.1.5-ga] - 2026-12-21

### 问题修复

- 修复 0.1.4-ga 中 auth 与 open-api 启动失败的问题：身份源用户同步处理器不再强制要求仅部分应用
  提供的会话 Bean，并为 auth 补上 `SsoSessionManager`。

## [0.1.4-ga] - 2026-12-21

### 新增功能

- 新增统一的父域会话 Cookie（四端共用一个 Cookie、各自保留会话槽位），并配套记住登录、最近登录身份
  与访问 ID Cookie；Cookie 名带随机后缀，可用 `BRAINID_SESSION_COOKIE_DOMAIN` 配置共享父域。
  升级后需重新登录。
- Open API 访问令牌新增按应用配置的细粒度 Scope（用户/组织/应用账号的读写）与组织范围隔离；
  管理控制台应用配置可设置允许的 Scope 及可管理的组织子树，未配置时默认拒绝访问。

### 问题修复

- 修复 SAML RelayState 与 JWT target_url 在跳转页未转义导致的反射型 XSS；登录后回放保存的请求时
  原样保留 SAML Redirect 查询串，避免重新编码导致签名校验失败。
- 修复禁用或锁定账号仍可通过 OTP、第三方登录或身份绑定完成登录的问题。
- 修复 Open API 带 `@Audit` 注解的写接口在审计取 actor 时抛空指针，以及 Open API 可查询/修改管理
  员账号的问题；访问令牌认证现在校验应用仍然存在且启用，并返回真实剩余有效期。
- 修复密码到期锁定任务的死循环与空时间空指针，以及密码到期提醒任务在时间计算与空时间上的失败。
- 修复客户端 IP 可被请求头伪造的问题：应用按可信代理链从右向左解析 X-Forwarded-For，新增
  trusted-proxy-cidrs 配置；补齐登录、OTP、重置密码、身份绑定与 password grant 的限流覆盖，
  并修复 OTP 发送频率可枚举账号的问题。
- 修复邮件/短信最终投递失败被确认丢弃、会话撤销消费异常被吞，以及 OIDC back-channel 发送失败
  仍清除索引的问题；失败消息现在进入死信流程，会话映射在发送成功后才清理。
- 修复用户中心和管理端修改手机号未拆分国家码导致手机号登录/找回密码失效的问题。
- 修复组织可移动到自身子孙形成环、停用/删除/合并用户及身份源删除后会话不失效、密码策略多项
  配置校验/回显/重置问题、应用账号查重错查当前管理员等问题。
- 修复 JWT USER_ID 主体返回用户名、JWT 单点登出缺少回调地址配置、应用协议筛选不生效。
- 修复 OIDC 会话固定重键覆盖重登新映射、implicit response_mode 校验恒失败、应用授权码/设备码
  TTL 配置丢失、idTokenTimeToLive 未生效、会话授权索引 TTL 短于最大会话有效期等问题。
- 修复 SAML/CAS 未登录被 401 短路、SAML 登录前消费 replay、SAML 单点登出未校验 NameID 的问题。
- 修复前端强制改密守卫失败放行、管理员生成密码使用 Math.random、用户详情手机号校验、
  QueryFilter 重置、审计时间范围与排序、忘记密码错误提示等交互问题。
- 修复 SPA 入口缓存与缺失资源错误回退 index.html、nginx actuator 路径绕过、用户中心与 MGT
  共用 session 命名空间、初始管理员密码文件权限等问题。
- 邮件/短信投递失败与会话撤销失败增加有上限的延迟重试与 DLQ 自动重放（最多 3 次、30 秒间隔），
  避免暂时性失败直接丢失消息。
- 补齐 implicit flow ID Token 的 nonce、auth_time 与 sid 声明；reuseRefreshTokens=false 时
  refresh token 并发轮换改为只允许一个请求成功。
- 全量修复管理端、用户中心与认证页面的无 href 链接键盘可达性问题。

### 其他变更

- 1Panel 部署设置 `BRAINID_SESSION_COOKIE_DOMAIN=.slainc.cn`；通用 compose 的会话 Cookie 默认
  改为 `Secure=true`，`BRAINID_AUTH_REMEMBER_ME_KEY` 可固定 remember-me 令牌签名密钥。
- 新增 Liquibase 迁移，为 JWT 应用配置增加 post_logout_redirect_uri；管理控制台可配置
  JWT 登出回调地址。
- 新增 `brainid.server.trusted-proxy-cidrs`（`BRAINID_SERVER_TRUSTEDPROXYCIDRS`）配置；
  nginx 不再叠加按连接共享的登录限流，统一使用应用层 Redis 限流。
- E2E CI 增加 RabbitMQ 服务并使用 readiness 探针等待；补充回归测试。
- Open API 组织子节点列表接口改为分页返回，并同步 OpenAPI 契约与 TypeScript 客户端。
- 1Panel compose 将 `BRAINID_SERVER_TRUSTEDPROXYCIDRS` 改为必填，缺失时拒绝启动；文档补充必须
  填写实际连接容器的代理网段（如 `172.18.0.0/16`）。
- 新增 Liquibase 迁移为 `brainid_app` 增加 Open API Scope 与组织范围列；现有应用升级后需在
  管理端重新配置权限。

## [0.1.3-ga] - 2026-12-18

### 新增功能

- 新增 `brainid-rabbitmq` 模块与 RabbitMQ 拓扑，提供跨服务消息传递：配置刷新广播到所有
  实例，auth 会话销毁时发布会话下线事件以清理 UC/MGT 的 OIDC 会话，邮件和短信通过
  单活跃消费者、带 TTL 与死信队列的持久化队列发送；OIDC 客户端继续使用 back-channel logout。
- 邮箱服务和短信服务设置支持选择发送语言（中文 / English）；旧邮件配置默认使用中文。

### 问题修复

- 暂时性 SMTP 失败会自动重试，邮件通过单活跃消费者的 RabbitMQ 队列串行发送并保留发送间隔，
  修复批量发送时返回 SMTP 451 的问题。
- UC 与 MGT 的 OIDC 会话映射改为 Redis 持久化，并将 ID Token 退出提示保留至浏览器会话
  最大有效期，应用重启后 RP 发起退出与 back-channel logout 仍可清理各端会话。
- 管理员强制下线用户或用户在 UC 修改密码时，同时终止 auth 的 SSO 会话并清理 UC/MGT
  本地会话。
- 修复 nginx 转发头覆盖真实客户端 IP 的问题，审计日志、登录归属地、会话记录与认证限流
  统一使用真实客户端 IP，不再显示 Docker 网关地址。
- 移除 nginx 的静态 CSP 覆盖，将按存储配置生成的动态 CSP 同时应用到 HTML 页面与 API 响应，
  已配置的对象存储头像域名可正常加载。
- 补齐 UC 修改密码弹窗缺失的验证码相关中英文文案。
- 完善短信模板未配置的错误提示和配置路径说明，并过滤空模板编号。

### 其他变更

- 重新生成新增邮件语言字段对应的 OpenAPI 契约与 TypeScript 客户端，并为 SMTP 重试、OIDC
  会话持久化、真实客户端 IP 转发、CSP 响应头、邮件/短信发送语言与 UC 验证码文案补充
  回归测试。
- 在两份 Compose 配置和文档中补充必需的 RabbitMQ 中间件及连接变量，将 RabbitMQ 纳入各应用
  的就绪检查，并补充队列拓扑、配置刷新广播、会话下线消费及邮件/短信消息载荷测试。
- 飞书发版卡片标题使用中文项目名“大脑 ID”，并将三端应用图标资源替换为新的 BrainID SVG。

## [0.1.2-ga] - 2026-12-18

### 问题修复

- 修复飞书、钉钉、邮箱和短信验证码及身份绑定登录后，认证主体缺少 `FactorGrantedAuthority`，
  导致 OIDC `/oauth2/token` 生成 ID Token 时抛出 `authenticationTime cannot be null` 并返回
  500、用户中心登录回调 401 的问题；同时为缺少因子的旧授权与旧密码会话自动回填认证因子。
- 修复飞书身份源同步更新未设置过期时间的账号（如初始管理员）时，`expireDate` 为空导致
  `Date.valueOf` 抛出空指针异常并使整批同步事务回滚的问题。

### 其他变更

- 新增认证因子、旧授权回填、ID Token `auth_time` 与空过期时间同步回归测试。

## [0.1.1-ga] - 2026-12-18

### 问题修复

- 为 OIDC 授权记录补齐认证 Jackson 模块，修复含身份提供商认证信息的授权无法反序列化，
  以及由此导致的 token 交换 500、用户中心登录回调 401 问题。
- 修复 1Panel HTTP-only 反向代理环境下 back-channel logout 的内部注销请求被降级为 HTTP 的
  问题；HTTP nginx 模板正确保留外部 HTTPS 协议，UC 和 MGT 使用配置的公开地址作为
  回环注销地址，单点退出无需重复操作。
- 飞书身份源同步用户改为优先使用企业邮箱（`enterprise_email`），没有企业邮箱时回退到邮箱
  （`email`）。

### 其他变更

- 新增 OIDC 授权主体序列化和飞书邮箱优先级回归测试。

## [0.1.0-ga] - 2026-12-18

### 新增功能

- 管理控制台新增“合并账号”功能，可将来源账号的身份源关联、第三方登录绑定、组织、用户组、
  应用权限与应用账号、密码历史及缺失资料迁移到目标账号，完成后软删除来源账号。

### 体验优化

- 公共 API 前缀固定为 `/apis/brainid.tolim.cn/v1`，不再随应用版本变化，升级后外部接入地址无需
  再随版本调整。
- “添加管理员”和“合并账号”的用户选择支持按用户名、姓名、手机号、邮箱搜索，并分页加载全部
  候选账号；用户列表也会显示未分配组织的账号。

### 问题修复

- 飞书、钉钉第三方登录回调改为使用认证服务公开地址生成回调地址，修复登录后跳到用户中心版本路径
  并出现 404 的问题。
- 通过邮箱或手机号验证码更新账号后会正确标记为已验证，管理员列表不再错误显示验证红点。
- 飞书、钉钉身份源导入的邮箱和手机号会标记为已验证，后续同步可刷新历史导入账号的验证状态。
- 完善管理控制台及后端枚举、邮件/短信模板、审计事件等本地化显示文案。

### 其他变更

- 使用 生成器运行时、Node.js 25 及更新的 GitHub Actions、构建工具链和前端/后端依赖完成构建验证。
- 镜像发布支持 linux/amd64 与 linux/arm64 多架构构建，并推送至腾讯云容器镜像服务。
- 固定 API 路径为 v1 后重新生成 OpenAPI 合同与 TypeScript 客户端；版本号更新为 0.1.0-ga。
- 新增账号合并、用户搜索与身份源验证状态的回归测试。

## [0.1.0-beta.3] - 2026-12-15

### 新增功能

- 面向业务应用新增 CAS 2.0/3.0 与 SAML 2.0 协议支持，覆盖 CAS 登录/登出、服务票据校验、
  Proxy Ticket 签发与校验，以及 SAML 元数据、SP 发起与 IdP 发起的 SSO 和单点登出。
- CAS 支持 PGT 回调、Redis 存储 PGT/PT、PGT 与票据有效期配置，以及代理目标服务注册校验。
- SAML 支持请求签名校验、带内嵌 `KeyInfo` 的断言与响应签名、基于 RSA-OAEP 与 AES-256 的
  断言加密、重放保护，以及 SP 签名与加密证书配置。
- 管理控制台支持 CAS 与 SAML 应用配置，包括协议端点、允许的服务地址、票据有效期、NameID
  配置及 SP 证书。
- 安全基础设置中的会话有效时间现已支持修改，并作用于认证服务、用户中心和管理控制台会话，允许范围
  为 300 至 604800 秒。

### 体验优化

- 所有应用协议模板新增中英文描述，管理控制台中的应用描述改为按当前界面语言返回。

### 问题修复

- SAML LogoutResponse 的 Destination 校验改为使用配置的 SP SLO 地址，不再错误地使用 IdP SLO
  地址。
- 用户中心在 OIDC 登录完成后会恢复此前被中断的 GET 或 POST 协议请求，包括以自动提交表单重放已保存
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
- 版本更新会使所有 legacy 编译任务失效，避免增量编译后带版本号的 API 路由、OpenAPI 路径与生成
  客户端出现版本混用。
- UC 与 MGT 会区分 401 和瞬态故障：仅 401 跳转 OIDC，5xx 与超时展示可重试的不可用页面。
  会话初始化不再触发重复 OIDC 跳转，管理端改为通过分页接口读取应用分组。
- 内置 nginx 规范化转发头，并在重定向中使用 `BRAINID_HTTPS_PUBLIC_PORT`；部署脚本按同一端口
  推导公开地址，通用 compose 也发布对应端口配置。

### 其他变更

- CI 现会安装 生成器运行时，并拒绝生成的 API 客户端及 Web workspace 版本文件发生漂移。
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
- 用户中心与管理后台改为根据各自配置的公开基础地址生成 OIDC 回调地址，代理与令牌交换时不再丢失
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

- 用户中心与管理后台每 25 秒静默检查一次会话状态；在另一个窗口退出后，受影响的页面约半分钟内
  自动跳转登录，不再等到下一次用户操作。

### 问题修复

- 内置 nginx 不再转发 `X-Forwarded-Port`；此前在外部 TLS 代理后面该头是容器内部的 `8080`，
  导致应用生成的 `redirect_uri` 形如 `https://uc.example:8080/...`，无法通过 auth 服务的
  OIDC redirect 校验。
- 用户中心的账号绑定链接改为指向 auth 服务的绝对地址；此前绑定弹窗在用户中心域名下打开相对路径
  `/apis/.../authn/...`，显示用户中心的 404 页面。
- 未登录访客在会话状态确认前不再看到管理后台/用户中心的页面框架；路由守卫改为显示全屏加载，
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
- `brainid-uc` 与 `brainid-mgt` 作为 OIDC 客户端，各自维护本地会话，支持 RP 发起退出与
  OIDC 后端通道退出，两个应用共享用户表。
- `brainid-mgt` 管理控制台：账号、用户组、身份源、应用、审计、认证方式、安全、会话监控与设置。
- `brainid-open-api`：OpenAPI 访问令牌，以及在构建中校验的仓库内 OpenAPI 契约。
- 身份源同步与审计模块。
- 后端异常、日志与 Bean Validation 消息本地化（`messages.properties` /
  `messages_en.properties`），以及共享的前端 `@brainid/site-i18n` 语言包。
- Web 工作区（`web`）：`@brainid/site-ui`、`@brainid/site-utils`、
  `@brainid/site-authentication` 与生成的 `@brainid/api-client`。
- 单容器部署：四个 boot jar、构建后的 SPA 与 nginx 由 supervisord 统一托管，以非特权用户
  运行，支持 TLS 模板、就绪探针，并在首次启动时生成随机初始管理员密码。
- GitHub Actions CI：后端构建与测试、OpenAPI 契约漂移检查、Web 类型检查与单元测试、
  Playwright E2E 冒烟测试，以及 Semgrep/Trivy/gitleaks 扫描。
- 发版流水线：将容器镜像发布到阿里云容器镜像服务。

### 其他变更

- 密码使用会话密钥经 AES-GCM 加密后提交；应用之间不共享会话，SSO 仅通过 OIDC 重定向完成。
- 容器以非特权用户运行，项目基于 GPL-3.0 许可发布。
