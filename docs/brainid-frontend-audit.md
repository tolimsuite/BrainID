# BrainID 前端审查报告

| 项目     | 内容                                                                                     |
| -------- | ---------------------------------------------------------------------------------------- |
| 文档版本 | v1.1                                                                                     |
| 状态     | 草案（Draft）                                                                            |
| 日期     | 2026-12-04                                                                               |
| 审查范围 | `brainid-web`：`apps/sso`、`apps/mgpt`、`packages/*`、`e2e/`                            |
| 审查维度 | 业务逻辑、用户交互、用户体验、可访问性、规则合规、测试覆盖                               |
| 读者     | 前端、后端、测试、架构评审                                                               |

修订记录：

| 版本 | 日期       | 说明                                                                 |
| ---- | ---------- | -------------------------------------------------------------------- |
| v1.0 | 2026-12-04 | 首次全量审查：两个前端应用与五个共享包，共 106 条发现（P0 4 / P1 36 / P2 66） |
| v1.1 | 2026-12-04 | 复核审查期间的工作区并行改动：3 项 P0 与多项 P1 已修复，1 项 P0 仍存在；新增 4 条由并行改动引入的发现；重跑全部验证 |

> 本文中所有路径均相对仓库根目录；行号基于 2026-12-04 的工作区状态（分支 `feat/mgpt-console`）。
> 严重度定义：`P0` = 正确性、安全、数据丢失或流程中断；`P1` = 很可能存在的缺陷、关键行为缺少覆盖或规则违规；`P2` = 可维护性或明确的体验改进项。
> 编号前缀：`S` = SSO 与认证包，`M` = mgpt 控制台核心（路由、会话、布局、服务层、仪表盘、审计与会话页、E2E），`C` = mgpt 业务模块，`X` = 共享包与跨项目。
> **状态标注**：v1.1 为受并行改动影响的条目增加了 `**状态**` 行（已修复 / 部分修复 / 仍存在）。未标注状态的条目在复核时未受影响，其行号可能因文件改动而偏移。

---

## 1. 审查范围与方法

### 1.1 范围

| 对象                      | 文件数 | 说明                                                             |
| ------------------------- | ------ | ---------------------------------------------------------------- |
| `apps/mgpt`               | 99     | 管理控制台：27 条路由、25 个业务模块、23 个服务模块             |
| `apps/sso`                | 44     | 登录门户：登录、MFA、信任票据、社交回调、登出、忘记密码、错误页 |
| `packages/share-ui`       | 46     | shadcn/ui 预设组件、GSAP 动效、EChart、日期范围选择器、导航进度 |
| `packages/api-client`     | 278    | OpenAPI 生成客户端与手写入口                                     |
| `packages/authentication` | 16     | PKCE、重定向校验、令牌存储、SSO/管理端客户端                     |
| `packages/i18n`           | 14     | 消息加载、插值、格式化                                           |
| `packages/share-utils`    | 23     | 防抖、节流、集合、格式化、存储、校验                             |
| `e2e`                     | 2      | Playwright 骨架与冒烟用例                                        |

### 1.2 方法

1. 逐文件静态通读全部范围内源码，必要时交叉阅读后端 Java 代码（`brainid-mgpt`、`brainid-sso`、`brainid-communal`）与已安装的依赖源码（`@gsap/react`、`@tanstack/react-router`、`@ui-sdk/core`）以确认行为。
2. 三路并行交叉审查（SSO 与认证 / mgpt 核心 / mgpt 业务模块），再由主审统一去重、复核并补充共享包与跨项目发现。
3. 对全部 P0 与关键 P1 结论做二次代码复核（含后端契约核对），避免误报。
4. 执行前端验证命令并记录真实结果（见第 2 节）。

### 1.3 未执行项

- 未修改任何源码文件（只读审查）；本文件是本次审查唯一的产出。
- 未执行 `./gradlew test`：本次未改动 Java、资源或 Gradle 文件，仅读取后端代码用于核对契约。
- 未在真实后端环境运行 E2E：仓库内未配置 `E2E_MGPT_BASE_URL` / `E2E_BASE_URL`，用例默认全部跳过。

### 1.4 审查期间的工作区变动（v1.1 复核）

审查进行期间，工作区出现了一批并行改动（`brainid-web` 26 个文件、`+814/-185`，另有后端 Java 与 `api-docs` 规范更新）。这些改动与本报告的 P0/P1 清单高度吻合，属于针对同一批问题的修复。复核结论如下：

| 改动内容 | 位置 | 影响的发现 |
| -------- | ---- | ---------- |
| 登出无条件请求后端，新增失败态与重试 | `apps/sso/src/modules/logout/index.tsx` | S-P0-1 已修复 |
| 移除存储配置导航与路由（页面与服务代码保留） | `apps/mgpt/src/navigation.ts`、`routes/control/index.tsx`、`routes/tree.ts` | M-P0-1 已修复（下架），新增死代码 |
| 主动刷新 + 401 单次重试重放 + 失败跳转 SSO 登录 | `apps/mgpt/src/utils/client.ts`；`packages/authentication/src/clients/{management,sso}.ts` 新增 `isExpired(skewMs)` | M-P0-2 已修复 |
| 登录页按 `LoginOptions` 能力渲染（fail-closed） | `packages/api-client/src/models/sso-login-options.ts`、`apps/sso/src/modules/login/index.tsx` | S-P1-3 已修复 |
| 新增 `/login/success` 与 `/login/handoff` 页面；congress 失败不再静默 | `apps/sso/src/modules/{login-success,login-handoff}`、`routes/*`、`utils/handoff.ts`、`hooks/use-finish-login.ts` | S-P1-4 已修复；S-P1-1 部分修复 |
| 重定向解析返回 `missing`/`untrusted`/`ok` 三态 | `apps/sso/src/utils/redirect.ts` | S-P2-2 已修复 |
| 生产构建校验 `VITE_ALLOWED_REDIRECT_ORIGINS` / `VITE_SSO_LOGIN_URL` | `apps/sso/vite.config.ts`、`apps/mgpt/vite.config.ts` | 第 9 节环境变量风险已消除 |
| 组织错误码映射为 i18n 文案 | `apps/mgpt/src/utils/errors.ts`（新增 `errorCode`）、`modules/organization/index.tsx` | M-P2-8 / C-P2-5 / C-P2-13 部分修复 |
| 回调页在本地会话仍有效时跳过兑换 | `apps/mgpt/src/modules/login/callback/index.tsx` | 新增健壮性改进（无对应条目） |
| E2E 新增 12 条用例（令牌刷新、能力开关、不可信重定向、handoff、登出、组织删除、存储入口） | `e2e/mgpt-skeleton.spec.ts`、`scripts/mock-api.mjs` | S-P1-10 大幅改善；M-P1-8 部分修复 |
| 后端 `ApplicationManagementService` 改动（图标上传归属校验） | `brainid-mgpt/.../application/ApplicationManagementService.java` | 与 C-P0-1 无关，C-P0-1 仍存在 |

未受这些改动影响、仍需处理的 P0/P1 见各条目的 `**状态**` 标注。

---

## 2. 验证结果

| 命令                                                  | 结果                                                                        |
| ----------------------------------------------------- | --------------------------------------------------------------------------- |
| `npm run lint`                                        | 通过                                                                        |
| `npm run typecheck`                                   | 通过（含 7 个 workspace 与根 `tsconfig.json`）                              |
| `npm test`                                            | 通过，79 项：sso 11、authentication 12、i18n 14、share-ui 19、share-utils 23 |
| `npm run styles:check --workspace @brainid/share-ui`  | 通过                                                                        |
| `npx playwright test --list`                          | 列出 42 条，但未设置 base URL 时全部 `skip`，`npm run test:e2e` 实际验证 0 条 |

以上为 v1.1 复核时（并行改动之后）在当前工作区重新执行的结果；v1.0 首次执行时为 75 项单测与 31 条 E2E。

补充观察：仓库根目录不存在 `.github` 或任何 CI 配置，前端 lint、typecheck、单测与 E2E 均无自动化门禁。

---

## 3. 结论摘要

| 来源                | P0 | P1 | P2 | 小计 |
| ------------------- | -- | -- | -- | ---- |
| S（SSO 与认证）     | 1  | 11 | 15 | 27   |
| M（mgpt 核心）      | 2  | 9  | 17 | 28   |
| C（mgpt 业务模块）  | 1  | 13 | 21 | 35   |
| X（共享包与跨项目） | 0  | 3  | 13 | 16   |
| N（并行改动引入，v1.1） | 0  | 0  | 4  | 4    |
| 合计                | 4  | 36 | 70 | 110  |

说明：`X` 中部分条目与 `S`/`M` 的同类发现交叉引用（已在条目内标注），上表按条目数统计，未做去重。

### 3.1 复核后的状态分布（v1.1）

| 状态     | 条目 |
| -------- | ---- |
| 已修复   | S-P0-1、M-P0-1、M-P0-2、S-P1-3、S-P1-4、S-P2-2 |
| 部分修复 | S-P1-1（改为跳转登录成功页，但恢复逻辑仍无条件执行）、S-P1-10（E2E 大幅增强，但 `apps/sso/test` 仍只有 errors/redirect）、M-P1-8（新增 12 条用例，但 `test.skip` 门禁与无分页覆盖仍在）、M-P2-8 / C-P2-5（新增 `errorCode` 并用于组织模块，`describeError` 仍未附加 `traceId`）、C-P2-13（错误提示已本地化，父级下拉仍未排除子孙） |
| 仍存在   | C-P0-1（应用编辑清零）、S-P1-2（重定向循环）、S-P1-5、S-P1-6、S-P1-7、S-P1-8、S-P1-9、S-P1-11、X-P1-1、X-P1-2、X-P1-3，以及其余未受改动影响的条目 |
| 新增     | N-1 非 Java 文件新增注释、N-2 能力门禁 fail-closed 的发布耦合、N-3 刷新豁免正则的误判面、N-4 存储模块成为不可达死代码（见 6.5） |

风险集中度：

- **数据丢失**：应用编辑静默清零 6 个服务端字段；可选字段无法清空；批量操作部分失败后界面与后端不一致。
- **认证与会话**：登出未调用服务端；令牌过期无检测、无刷新、无 401 处理；记住我恢复逻辑可导致错误页或无限跳转。
- **契约漂移**：存储配置页调用不存在的后端接口；机构登录能力开关未使用且 OpenAPI 规范过期；`access-control` 绕过统一信封。
- **交互可靠性**：编辑详情请求竞态可写错记录；候选选择陈旧导致提交空列表；分页与筛选语义不一致。
- **可访问性**：表单校验错误只走 toast，全项目 `aria-invalid` 为 0；`FieldError` 未从共享包导出；手写按钮缺少焦点样式。

---

## 4. P0 严重问题

### S-P0-1 登出页面不调用服务端，用户看到虚假的“已退出”

- **状态（v1.1）**：**已修复**。`apps/sso/src/modules/logout/index.tsx` 现无条件调用 `authClient.logout()`，新增 `failed` 状态与 `attempt` 重试；E2E 新增“calls the server sign-out endpoint even without a local session”与“keeps the failure state and retries when sign-out fails”。副作用见 N-1（新增注释）。
- **位置**：`brainid-web/apps/sso/src/modules/logout/index.tsx:28`；上下文 `brainid-web/apps/sso/src/context/session.tsx:22`、`brainid-web/apps/sso/src/routes/logout/index.tsx:8`
- **问题**：服务端登出请求被 `if (session)` 门禁，而 `session` 仅存在于内存 Context，从不从 `authClient.session()` 水合；`/logout` 无应用内入口，只能通过 URL 直接访问，因此 `session` 恒为 `null`。后端通过 HTTP Session 解析 `@CurrentUser`（`brainid-communal/.../CurrentUserMethodArgumentResolver.java:19`），无需 Bearer 令牌即可调用。
- **影响**：SSO HttpSession、服务端会话记录与 remember-me Cookie 全部保留，页面却显示“已退出”；下次访问 `/login` 会被 `rememberMe()` 静默恢复登录态。
- **修复**：无条件调用 `authClient.logout()` 后再 `clear()`，保留失败时的 `logout.failed` toast。

### M-P0-1 存储配置页调用后端不存在的接口

- **状态（v1.1）**：**已修复（下架）**。`apps/mgpt/src/navigation.ts`、`routes/control/index.tsx`、`routes/tree.ts` 已移除入口，E2E 新增“does not expose the storage settings entry”。`services/storage-config.ts` 与 `modules/storage/index.tsx` 保留为待接入代码，成为不可达死代码（见 N-4）。
- **位置**：`brainid-web/apps/mgpt/src/services/storage-config.ts:3`（调用点 `:52`、`:59`、`:67`）；导航 `brainid-web/apps/mgpt/src/navigation.ts:119`；路由 `brainid-web/apps/mgpt/src/routes/control/index.tsx:24`
- **问题**：服务硬编码 `API_PREFIX` 并请求 `/config/storage/get|update|test`。后端 `brainid-mgpt/src/main/java/cn/tolim/brainid/mgpt/config/` 仅有 Email、Institutions、LdapContext、PasswordPolicy、SmsProvider、SocialsProvider 六个 Controller；全仓 `rg "config/storage" --glob '*.java'` 无匹配；`packages/api-client/src/models` 也无存储相关模型。唯一匹配是 `brainid-web/scripts/mock-api.mjs:2560`。
- **影响**：侧边栏已上架 `/settings/storage`，真实环境下加载、保存、连接测试全部 404，管理员永久看到加载失败提示；E2E（`e2e/mgpt-skeleton.spec.ts:421`）只跑 mock，因此缺陷在开发与 CI 中不可见。
- **修复**：补齐 `config/storage` 后端并重新生成 `@brainid/api-client`；在后端就绪前，从 `NAV_SECTIONS` 与路由中移除该页面。

### M-P0-2 访问令牌过期后无检测、无刷新、无 401 处理

- **状态（v1.1）**：**已修复**。`apps/mgpt/src/utils/client.ts` 新增请求拦截器（`isExpired(30_000)` 主动刷新）与响应 401 拦截器（单次 `_retry` 重放，失败则 `redirectToLogin()` 并防重复跳转）；`packages/authentication/src/clients/{management,sso}.ts` 新增 `isExpired(skewMs)`；E2E 新增“refreshes an expired access token and replays the request”“proactively refreshes a token that is about to expire”“clears the session and returns to sign-in when refresh fails”。仍缺的相邻项：无 `beforeLoad` 路由守卫、`SessionProvider.clear()` 未清令牌存储（M-P2-9）、注释违规（N-1）。
- **位置**：`brainid-web/apps/mgpt/src/context/session.tsx:16`；`brainid-web/apps/mgpt/src/components/mgpt-layout/index.tsx:32`；`brainid-web/packages/api-client/entry/api-client.ts:74`
- **问题**：`SessionProvider` 仅从 `authClient.session()` 播种状态，布局只判断 `!session`。`BrainIdSession.expiresAt` 已写入（`packages/authentication/src/core/envelope.ts:30`）、`TokenStore.isExpired()` 已存在（`packages/authentication/src/core/token-store.ts:32`），但两者零调用；`authClient.refresh()` 在 `apps/mgpt` 中零调用；axios 实例只装了请求拦截器，全项目无响应拦截器或 401 处理。
- **影响**：令牌过期后控制台继续渲染，每张列表与每个下拉各弹一条“加载失败”，无跳转、无恢复路径；唯一的出口“退出登录”本身也会 401 并提示“退出失败但本地会话已清除”。会话存于 `sessionStorage`，刷新后仍卡在损坏状态。`error.unauthorized`（“登录状态已失效，请重新登录。”）已存在于两份语言文件却从未被使用。
- **修复**：在 `consoleRoute` 的 `beforeLoad` 校验 `expiresAt`/`isExpired()`；或在 `authClient.http` 上增加响应拦截器，401 时调用一次 `refresh()`，失败则清会话并跳转 `/login`（或 `/error?code=401`）。

### C-P0-1 应用编辑静默清零 6 个服务端字段

- **状态（v1.1）**：**仍存在**。`apps/mgpt/src/modules/application/index.tsx` 在并行改动中未被修改；后端 `ApplicationManagementService` 的改动仅涉及图标上传归属校验，与本条无关。这是当前唯一未修复的 P0。
- **位置**：`brainid-web/apps/mgpt/src/modules/application/index.tsx:282`（`openEdit` 在 `:254-259` 将 `createTemplate` 置为 `null`）
- **问题**：更新 payload 展开 `...(createTemplate ?? {})`（编辑时为空对象）并硬编码 `visible: createTemplate?.visible ?? 1`，因此 `sortIndex`、`logoutType`、`isExtendAttr`、`isSignature`、`isAdapter` 全部缺失，`visible` 被强制为 `1`。
- **链路核对**：`ApplicationDto` 将这 6 个字段声明为原始 `int`（`brainid-mgpt/.../application/ApplicationDto.java:10,31,42,43,46,47`），Jackson 对缺失原始类型填 `0`；`ApplicationManagementService.update` 做 DTO→实体映射并调用动态更新（`:129-148`）；`JpaServiceImpl.updateInternal` 写入所有非空列（`brainid-communal/.../JpaServiceImpl.java:320-329`）；`Apps` 实体同样以原始 `int` 存储这 6 个字段（`.../apps/entity/Apps.java:22,58,81,84,90,93`），永不为 null，因此必然被写。
- **影响**：任何应用编辑（哪怕只改名称）都会静默清零排序、登出方式、扩展属性、签名与适配器标记，并把刻意隐藏的应用变为可见；无任何错误或警告。
- **修复**：用被编辑行（`editing`）而非 `createTemplate` 构建 payload，不要硬编码 `visible`；显式回传这 6 个整型，或将 DTO/实体改为 `Integer` 使缺省值保持原值；补充“只改一个字段、其余列不变”的回归测试。

---

## 5. P1 问题

### 5.1 SSO 与认证（`apps/sso`、`packages/authentication`）

#### S-P1-1 记住我恢复无视查询参数，老用户直接打开 `/login` 被送去错误页

- **状态（v1.1）**：**部分修复**。缺少 `redirect_uri` 时不再跳 `/error?code=400`，改为新的 `/login/success` 页面；但 `authClient.rememberMe()` 仍在每次 `/login` 挂载时无条件执行（`apps/sso/src/modules/login/index.tsx:177`），回访用户仍会被直接带走而看不到登录表单。
- **位置**：`brainid-web/apps/sso/src/modules/login/index.tsx:147`；`brainid-web/apps/sso/src/hooks/use-finish-login.ts:47`
- **问题**：恢复 effect 在每次 `/login` 挂载时运行，与查询串无关；`useFinishLogin` 在缺少 `redirect_uri`/`redirect` 时导航到 `/error?code=400`。
- **影响**：持有有效 remember-me Cookie 的回访用户通过书签、SSO 首页或无参链接进入 `/login` 时永远看不到登录表单，只看到“缺少登录跳转目标”；恢复请求还会在用户输入过程中触发并丢弃已输入内容。
- **修复**：仅当 `hasLoginRedirect(search)` 为真时尝试恢复，否则回落到正常登录表单。

#### S-P1-2 同源 `redirect_uri` 可造成无限跳转循环

- **状态（v1.1）**：**仍存在**。新的 `resolveLoginRedirect`（`apps/sso/src/utils/redirect.ts`）仍基于 `isAllowedRedirectUri`，允许任意同源路径（含 `/login` 自身），且登录页仍会自动恢复会话，循环条件未变。
- **位置**：`brainid-web/apps/sso/src/hooks/use-finish-login.ts:44`；`brainid-web/packages/authentication/src/security/redirect.ts:18`
- **问题**：`resolveRedirectUri` 允许所有同源路径，包括 `/login` 自身；登录页每次挂载都会重新执行 `rememberMe() → finishLogin()`。
- **影响**：向持有 remember-me Cookie 的用户发送形如 `/login?redirect_uri=%2Flogin%3Fredirect_uri%3D%2Flogin…` 的链接会使浏览器无限重载同一 URL（标签页卡死、无错误提示）；`redirect_uri=/logout` 会在登录后立刻把用户登出。
- **修复**：拒绝指向 SSO 自身路由（`/login`、`/login/*`、`/logout`、`/error`、`/passport/callback/*`）的目标，并 guard 重复的 `location.assign` 调用。

#### S-P1-3 机构登录能力开关未使用，未开通的登录方式照常展示

- **状态（v1.1）**：**已修复**。`packages/api-client/src/models/sso-login-options.ts` 新增 `mfaEnabled`、`phoneLoginEnabled`、`qrEnabled`、`socialProviders`；登录页按能力渲染（缺失字段按不可用处理，fail-closed），E2E 新增“renders only the sign-in methods reported by the backend”。新引入的发布耦合见 N-2。
- **位置**：`brainid-web/apps/sso/src/modules/login/index.tsx:634`（三个 tab）、`:544`（社交按钮）、`:171`（扫码轮询）；`brainid-web/packages/api-client/src/models/sso-login-options.ts:20`
- **问题**：页面硬编码三个 tab、三个社交 provider 与常驻扫码轮询；生成模型只声明 `captcha`/`inst`/`state`，而后端记录已返回 `mfaEnabled`、`phoneLoginEnabled`、`socialProviders`、`qrEnabled`（`brainid-sso/.../interactive/SignViews.java:51`）；已提交的 OpenAPI 规范（`api-docs/openapi/v3_0/apis_api_v1alpha1.json` 的 `SsoLoginOptions`）过期。
- **影响**：未开通手机登录、社交登录或扫码的机构仍显示这些入口，点击后得到服务端错误或误导性的“该机构未配置扫码渠道”。
- **修复**：用最新规范重新生成 api-client，并按开关控制手机 tab、provider 列表与扫码 effect。

#### S-P1-4 congress 交接失败后信任页与社交回调页永久 loading

- **状态（v1.1）**：**已修复**。`useFinishLogin` 在 `redirectWithCongress` 失败时导航到新的 `/login/handoff`（携带 `target` 与 `reason`），新增 `modules/login-handoff`、`modules/login-success`、`utils/handoff.ts` 与对应路由；E2E 新增“shows a persistent reason when the congress handoff is forbidden”。
- **位置**：`brainid-web/apps/sso/src/hooks/use-finish-login.ts:41`；`brainid-web/apps/sso/src/modules/trust/index.tsx:51`；`brainid-web/apps/sso/src/modules/social-callback/index.tsx:44`
- **问题**：`createCongress()` 失败时 hook 只 toast 后 `return`，不向调用方传递失败；两个页面都没有失败分支。
- **影响**：页面停留在骨架屏或 spinner，无重试、无返回路径。
- **修复**：让 `useFinishLogin` 返回布尔值或抛出异常，两个页面据此渲染错误态并提供重试/返回操作。

#### S-P1-5 验证码与图形码校验用 `trim()` 但提交未 trim

- **状态（v1.1）**：**仍存在**（`apps/sso/src/modules/login/index.tsx:366` 仍发送 `otpCaptcha: otpCode`，`:375` 仍发送未 trim 的 `captcha`）。
- **位置**：`brainid-web/apps/sso/src/modules/login/index.tsx:337`（校验在 `:320`，图形码在 `:346`）；`brainid-web/apps/sso/src/modules/mfa/index.tsx:50`；`brainid-web/apps/sso/src/modules/forgot-password/index.tsx:104`
- **问题**：校验使用 `!otpCode.trim()`，请求却发送 `otpCaptcha: otpCode`；图形码 `captcha` 从不 trim。
- **影响**：粘贴带尾随空格或换行的验证码会通过前端校验并被服务端拒绝，用户反复重输同一值。
- **修复**：提交 `otpCode.trim()`、`captcha.trim()`、`code.trim()`；密码永不 trim。

#### S-P1-6 `/error` 页未按规则同时发出 toast

- **状态（v1.1）**：**仍存在**（`modules/error` 未改动；新增的 `/error?code=400` 不可信重定向路径同样只渲染内联内容）。
- **位置**：`brainid-web/apps/sso/src/modules/error/index.tsx:25`
- **问题**：`.agents/rules/frontend-ui.md` 要求持久错误页的错误详情“必须同时以 toast 呈现”，该页面没有任何 `toast` 调用（trust、logout、social-callback 均有）。
- **影响**：404/400/500 状态对屏幕阅读器用户与未注视卡片的用户是静默的。
- **修复**：挂载时以稳定 id（如 `sso-error`）调用 `toast.error`，同时保留内联内容。

#### S-P1-7 手写 `<button>` 缺少键盘焦点样式

- **状态（v1.1）**：**仍存在**（社交按钮改为按能力渲染后仍是原生 `<button>`，见 `apps/sso/src/modules/login/index.tsx:503` 与 `:578`）。
- **位置**：`brainid-web/apps/sso/src/modules/login/index.tsx:474`（验证码图片按钮）、`:551`（三个社交 provider 按钮）；对照 `brainid-web/packages/share-ui/src/components/ui/button.tsx:7`
- **问题**：使用原生 `<button>` 且无 `focus-visible` 样式，而 shadcn `Button` 提供 `focus-visible:border-ring focus-visible:ring-3 focus-visible:ring-ring/50`；同时违反“不手写 shadcn 已提供的原语”。
- **影响**：键盘用户无法看到验证码刷新与社交登录按钮的焦点位置。
- **修复**：改用 `Button`（`variant="outline"` / `size="icon"`），保留现有 `aria-label`/`title`。

#### S-P1-8 `rememberMe()` 吞掉所有失败并返回 `null`

- **状态（v1.1）**：**仍存在**（`clients/sso.ts` 仅新增 `isExpired`，`rememberMe` 的 `catch { return null; }` 未变）。
- **位置**：`brainid-web/packages/authentication/src/clients/sso.ts:78`
- **问题**：`catch { return null; }` 隐藏 5xx、网络故障与令牌格式错误，违反 `.agents/rules/defensive-programming.md`（禁止“捕获后返回兜底值”）。
- **影响**：remember-me 接口故障完全不可见，用户只看到登录表单且没有重试入口。
- **修复**：区分预期的“无 remember-me 令牌”信封与真实失败，真实失败向上抛出或以结果类型返回，由调用方 toast 并提供重试。

#### S-P1-9 PKCE 为死代码，社交回调无 state/nonce 校验

- **状态（v1.1）**：**仍存在**。
- **位置**：`brainid-web/packages/authentication/src/security/pkce.ts:13`；`brainid-web/apps/sso/src/modules/social-callback/index.tsx:32`
- **问题**：`createPkcePair` 与 `randomUrlSafeString` 已导出并有单测，但在 `brainid-web` 内除自身测试外零调用；无 verifier 存储；社交回调直接转发 provider 参数而不校验 state 或 nonce。
- **影响**：包对外宣称 PKCE 保护但流程并未使用；未使用的导出违反“为假想调用方添加抽象”。
- **修复**：将生成的 verifier 与 state/nonce 接入社交授权与回调往返，或删除 `security/pkce.ts` 及其测试。

#### S-P1-10 认证流程没有任何自动化覆盖

- **状态（v1.1）**：**大幅改善但未闭合**。E2E 新增 12 条用例（登出、令牌刷新、能力开关、不可信重定向、handoff、组织删除、存储入口）；但 `apps/sso/test` 仍只有 `errors.test.ts` 与 `redirect.test.ts`，`smoke.spec.ts` 仍只断言 `<body>` 可见。
- **位置**：`brainid-web/e2e/smoke.spec.ts:6`；`brainid-web/apps/sso/test/`
- **问题**：唯一的 E2E 只加载 `/` 并断言 `<body>` 可见，且未设置 `E2E_BASE_URL` 时跳过；`apps/sso/test` 只有 `errors.test.ts` 与 `redirect.test.ts`。登录提交、MFA 顺序、信任票据、社交回调、登出完整性、忘记密码、扫码轮询均无覆盖。
- **影响**：本报告中的所有认证行为都可能静默回归。
- **修复**：补充登录提交、MFA 顺序、登出完整性、重定向解析的测试，并让冒烟用例断言登录卡片确实渲染。

#### S-P1-11 错误页可显示攻击者可控文本

- **状态（v1.1）**：**仍存在**（`modules/error` 未改动；新的不可信重定向路径同样把 `message` 放入 URL）。
- **位置**：`brainid-web/apps/sso/src/modules/error/index.tsx:35`
- **问题**：`message` 直接取自 URL 并覆盖本地化描述。
- **影响**：构造链接即可在受信任的 SSO 域上显示任意文案（钓鱼话术）；React 会转义，因此不构成 XSS。
- **修复**：仅接受内部导航（如 router state）传入的 `message`，或移除该参数并按 `code` 映射本地化文案。

### 5.2 mgpt 控制台核心

#### M-P1-1 无客户端权限门禁，`session.authorities` 是死数据

- **位置**：`brainid-web/apps/mgpt/src/navigation.ts:73`；`brainid-web/apps/mgpt/src/components/mgpt-sidebar/index.tsx:68`；`brainid-web/packages/authentication/src/core/envelope.ts:34`
- **问题**：`NAV_SECTIONS` 是静态常量并无条件渲染；`rg "authorities" apps/mgpt/src` 无匹配，尽管 `toSession` 已填充该字段。
- **影响**：任何已认证用户都能看到并通过 URL 打开全部 25 个管理模块；低权限操作员进入完整管理台后只会得到原始错误 toast；无 403 路由，`error.forbidden` 未使用。
- **修复**：按 `session.authorities` 过滤 `NAV_SECTIONS`，并在 `consoleRoute` 的 `beforeLoad` 增加权限校验，失败跳转 `/error?code=403`。

#### M-P1-2 无错误边界，渲染异常显示未样式化的英文调试框

- **位置**：`brainid-web/apps/mgpt/src/router.tsx:6`（`apps/sso/src/router.tsx:6` 相同）
- **问题**：`createRouter` 未设置 `defaultErrorComponent`，任何路由未设置 `errorComponent`；TanStack 回退到内置 `ErrorComponent`（`node_modules/@tanstack/react-router/src/CatchBoundary.tsx:58`），渲染内联样式的英文“Something went wrong!”与 Show/Hide Error 开关。
- **影响**：任一页面渲染抛错都会用未翻译的英文调试框替换整个控制台，无重试、无返回路径，只能手动刷新。
- **修复**：增加 `defaultErrorComponent`（或按路由 `errorComponent`），渲染既有 `ErrorPage` 外壳与 `t('error.server')`，并提供重置/重试操作。

#### M-P1-3 刷新失败不清空旧数据，审计与会话页显示陈旧行

- **位置**：`brainid-web/apps/mgpt/src/components/audit-log/index.tsx:149`（错误分支 `:288`）；`brainid-web/apps/mgpt/src/modules/session/index.tsx:119`（错误分支 `:261`）
- **问题**：两个 effect 在 `.catch` 中只置 `failed = true`，从不清空 `rows`；而错误分支仅在 `rows.length === 0` 时渲染。
- **影响**：点击刷新或改筛选后若请求失败，页面仍显示上一页数据且看起来是最新的，唯一信号是会自动消失的 toast；操作员可能基于陈旧的审计/会话数据执行操作。
- **修复**：在 catch 中清空 `rows`/`total`/`totalPage`，或只要 `failed` 为真就渲染明确的错误行。

#### M-P1-4 会话页允许终止自己的会话，而文案承诺不会

- **位置**：`brainid-web/apps/mgpt/src/modules/session/index.tsx:163`（文案在 `:416`）
- **问题**：`confirmTerminate` 对选中行直接调用 `terminateSessions(sessionId)`，未将 `terminateTarget.userId`/`sessionId` 与 `useSession()` 的当前会话比对；弹窗却渲染 `sessions.terminateDialog.hint`（“当前登录会话不会被终止。”），`description` 也按“当前会话”措辞。
- **影响**：弹窗声明了不存在的保护，管理员可终止自己的会话并在任务中途被静默登出；`description` 文案对“他人会话”也是错的。
- **修复**：与当前会话比对，禁用操作并给出解释性提示，或在 `confirmTerminate` 中拦截；修正 `description`/`hint` 为“该会话”。

#### M-P1-5 无路由级代码分割，全部页面打进一个包

- **位置**：`brainid-web/apps/mgpt/src/routes/tree.ts:38`
- **问题**：27 个路由模块全部静态导入到同一 `routeTree`；`rg "lazy\(|import\(" apps/mgpt/src` 无匹配；构建产物为单个约 1.5MB 的 `index-*.js`，仅 `echarts` 因 `EChart` 组件被拆出。
- **影响**：只需要仪表盘的用户也必须下载全部 25 个管理页、所有表单与两份语言文件才能首屏。
- **修复**：对控制台子路由使用 `route.lazy(() => import('./modules/x'))` 或 `createLazyRoute`。

#### M-P1-6 表格状态不入 URL，刷新与前进后退全部丢失

- **位置**：`brainid-web/apps/mgpt/src/routes/search.ts:1`；示例 `brainid-web/apps/mgpt/src/routes/dashboard/index.tsx:6`；状态定义 `brainid-web/apps/mgpt/src/components/audit-log/index.tsx:113-122`、`brainid-web/apps/mgpt/src/modules/session/index.tsx:86-96`
- **问题**：`ConsoleSearch` 是 `Record<string, string>`，`parseSearch` 把一切压成字符串；没有任何控制台路由声明 `validateSearch`，`page`/`pageSize`/`search`/`result`/`loginType` 与日期范围只存在于 React state。
- **影响**：刷新审计日志页或筛选后按后退会静默回到第 1 页且筛选清空；筛选视图无法收藏或分享。
- **修复**：为每条控制台路由声明 `validateSearch`，用 `useSearch` 驱动 `page`/`pageSize`/筛选，仅保留未提交输入在本地 state。

#### M-P1-7 `access-control.ts` 偏离统一信封契约

- **位置**：`brainid-web/apps/mgpt/src/services/access-control.ts:14`；对照 `brainid-web/packages/authentication/src/core/envelope.ts:11`
- **问题**：`unwrapLegacyPage` 只要 `envelope.data` 为真就返回，完全忽略 `envelope.code`，而其他服务使用要求 `code === 0` 的 `unwrap`。原因是 `AccessController.appsInGroup`/`appsNotInGroup` 返回 `new ApiEnvelope<>(ApiEnvelope.FAIL, null, data)`（`brainid-mgpt/.../access/AccessController.java:31`、`:41`，`FAIL = 2`）。
- **影响**：后端返回带 data 的错误时会被当作成功列表渲染；反之任何新增的访问读接口若使用 `unwrap` 会在运行时抛错；函数名也没有解释这一偏离（注释规则禁止在 `.ts` 中说明）。
- **修复**：将 `AccessController` 改为 `ApiEnvelope.success(...)`，删除 `unwrapLegacyPage` 并统一使用 `unwrap`；若后端暂不可改，将例外移入具名模块（如 `services/legacy-envelope.ts`）以便发现。

#### M-P1-8 E2E 默认是空跑且从不覆盖分页

- **状态（v1.1）**：**部分修复**。用例数由 31 增至 42，但 `test.skip(!baseUrl, 'E2E_MGPT_BASE_URL is not configured')` 门禁仍在（`e2e/mgpt-skeleton.spec.ts:48`），仓库仍无 CI，且分页/页长/筛选重置仍未覆盖。
- **位置**：`brainid-web/e2e/mgpt-skeleton.spec.ts:15`
- **问题**：整个 describe 被 `test.skip(!baseUrl, 'E2E_MGPT_BASE_URL is not configured')` 门禁；仓库内除该文件外无 `E2E_MGPT_BASE_URL` 引用（无 CI、无 npm 脚本），因此 `npm run test:e2e` 默认运行 0 条用例。没有任何用例点击上一页/下一页、修改页长或提交第 2 页及以后。
- **影响**：`npm run test:e2e` 报告成功但什么都没验证；20 个列表页的分页、页长与“筛选重置页码”完全未覆盖。
- **修复**：未配置 base URL 时失败（或默认指向本地 dev URL），并补充翻页、页长变更、筛选重置页码的用例。

#### M-P1-9 仪表盘的 GSAP 入场动画从未执行

- **位置**：`brainid-web/apps/mgpt/src/modules/dashboard/index.tsx:124`（骨架分支 `:267`、错误分支 `:287`、内容分支 `:324`）；`brainid-web/apps/mgpt/src/hooks/use-gsap-reveal.ts:20`
- **问题**：`useGsapReveal` 调用 `useGSAP(cb, { scope })` 且不传 `dependencies`，`@gsap/react` 默认按 `[]` 处理（已核对 `node_modules/@gsap/react/src/index.js:25`），即只在挂载时运行一次；挂载时组件返回骨架屏或错误卡片，两者都未挂 `ref={scope}`，`scope.current` 为 `null` 导致提前 return；ref 只在数据到达后的 `:324` 挂载，而 effect 不会重跑。
- **影响**：规则要求的“页面内容淡入 + 轻微缩放”在最显眼的仪表盘从未播放（`SessionPage`、`AuditLogList`、`ModulePlaceholder`、`ErrorPage` 无条件挂 ref，不受影响）。
- **修复**：让 ref 在所有分支都挂载，或传入 `dependencies: [loading]` 使内容挂载时重跑动画。

### 5.3 mgpt 业务模块

#### C-P1-1 状态与来源类型筛选只在前端过滤，分页与空态语义错误

- **位置**：`brainid-web/apps/mgpt/src/modules/connector/index.tsx:212`（请求 `:156-160`，空态 `:405`）；`brainid-web/apps/mgpt/src/modules/group/index.tsx:267`（`:131-135`、`:355`）；`brainid-web/apps/mgpt/src/modules/synchronization/index.tsx:296`（`:210-214`、`:562`）；`brainid-web/apps/mgpt/src/modules/social-service/index.tsx:242`（`:167-171`、`:487`）
- **问题**：筛选条件从不发给服务端，`total`/`totalPage` 描述未筛选结果集，表格却只显示筛选后的当前页。
- **影响**：筛选视图的分页摘要错误，“下一页”进入无匹配页；某页恰好无匹配时显示通用“无数据”空态，而其他页存在匹配，管理员会误判数据缺失。
- **修复**：把筛选发给服务端。`ConnectorQuery.status`（`packages/api-client/src/models/connector-query.ts:29`）、`SynchronizerQuery.sourceType`/`.status`（`synchronizer-query.ts:26,29`）、`SocialProviderQuery.provider`/`.status`（`social-provider-query.ts:23,29`）已存在，传入并加入 effect 依赖；`GroupQuery`（`group-query.ts:17-28`）无 `status`，需后端补齐或移除用户组状态筛选。

#### C-P1-2 陈旧的候选选择被当作空成员列表提交

- **位置**：`brainid-web/apps/mgpt/src/modules/role/index.tsx:385`（守卫 `:382`，搜索框 `:777-782`）；`brainid-web/apps/mgpt/src/modules/group-member/index.tsx:268`（搜索框 `:554-559`）
- **问题**：搜索文本变化时未清空 `selectedCandidates`；输入新关键词后重新拉取的 `candidates` 中不再包含已勾选 ID，此时 `selectedCandidates.size === 0` 守卫通过而 `selected` 为 `[]`。
- **影响**：管理员勾选用户、输入搜索词、点击添加，接口收到 `memberId: ''` / `memberName: ''`（role 还弹出成功 toast），实际什么都没添加。
- **修复**：搜索词变化时清空 `selectedCandidates`（`access/index.tsx:802` 已是正确范式），并以 `selected.length` 而非 `selectedCandidates.size` 作为守卫。

#### C-P1-3 编辑详情请求与弹窗竞态，可能写错记录

- **位置**：`brainid-web/apps/mgpt/src/modules/connector/index.tsx:228-244`（仅凭据输入被禁用 `:641`）；`brainid-web/apps/mgpt/src/modules/synchronization/index.tsx:327-343`（`:890`）；`brainid-web/apps/mgpt/src/modules/social-service/index.tsx:273-289`（`:749`）
- **问题**：`openEdit` 先用列表行打开弹窗，再发起未取消的 `fetch*ById`，其 `.then` 调用 `setForm(toForm(detail))` 覆盖整个表单（含 `form.id`），而除凭据输入外的所有字段保持可编辑。
- **影响**：(a) 请求在途时输入的内容被丢弃；(b) 打开 A、关闭、打开 B，若 A 的响应晚到，B 的弹窗会持有 A 的 `form.id`，点击保存会用 B 的可见值更新 A；(c) 详情拉取失败时弹窗显示列表行的（无凭据）数据，且没有任何提示说明凭据缺失。
- **修复**：在 effect 中记录请求 id/`active` 标志或使用 `AbortController` 忽略过期响应；`detailLoading` 期间禁用整个字段组；`editing` 与 `form.id` 以用户点击的行为准，而非异步详情。

#### C-P1-4 可选文本字段无法清空（系统性）

- **位置**：`brainid-web/apps/mgpt/src/modules/identity/index.tsx:292-299`；`role/index.tsx:315,317`；`permission/index.tsx:313-317`；`group/index.tsx:222,224`；`connector/index.tsx:261-268`；`synchronization/index.tsx:366-380`；`social-service/index.tsx:316-319`；`config/index.tsx:103-121`；`email-settings/index.tsx:183`；`sms-settings/index.tsx:166-167`
- **问题**：所有可选字段都以 `value.trim() || undefined` 提交，而后端动态更新跳过 null 列（`JpaServiceImpl.java:320-329`），缺省键等于“保持原值”。
- **影响**：管理员清空邮箱、描述、URL、过滤器或 Logo 后点击保存，看到“已保存”，刷新后旧值复活；约 10 个模块都无法从 UI 清空字段。
- **修复**：区分“未修改”与“已清空”——清空字段显式发送 `null` 并让后端尊重显式 null（如 `clearFields` 列表或全量替换语义），或提交完整表单并由服务端把 `''` 映射为 `null`。

#### C-P1-5 批量状态变更在部分失败时只报一个错误且表格不刷新

- **位置**：`brainid-web/apps/mgpt/src/modules/identity/index.tsx:362-379`（`setSelectedIds` 在 `:372`，`setReloadNonce` 在 `:373`）
- **问题**：对 N 个 `updateUserStatus` 使用 `Promise.all`；首个失败即进入 `catch` 弹出单条 toast 并返回，而清空选择与重载只在成功路径执行。
- **影响**：选中 20 人、1 人失败时，19 个状态已在服务端变更，但表格仍显示旧值、选择仍保留、toast 只说“失败”，管理员无法判断哪些已生效，可能对错误集合重跑操作。
- **修复**：改用 `Promise.allSettled`，报告成功/失败计数（及失败 id），始终清空选择并始终重载。

#### C-P1-6 批量导入的“更新已存在用户”复选框是空操作且没有模板

- **位置**：`brainid-web/apps/mgpt/src/modules/identity/index.tsx:884-893`（弹窗 `:870-894`）；`brainid-web/apps/mgpt/src/services/users.ts:30-36`；后端 `brainid-mgpt/.../identity/UserApplicationService.java:200-222`、`:284-302`、`:304-345`；`UserImportForm.java:5-8`
- **问题**：复选框发送 `updateExist`，但后端从不读取 `form.updateExist()`，始终 `insertBatch`；必需的表格布局（数据从第 4 行起、约 40 个固定列、第 1 列为明文密码）在 UI 中完全没有说明，而中文文案写着“按模板批量创建用户”，却没有任何模板可下载。
- **影响**：管理员无法构造合法工作簿；重复用户名会让整批失败并给出不透明的“用户导入失败”；复选框误导用户以为重复项会被更新。
- **修复**：提供模板下载（或在弹窗内说明列结构），并在后端实现 `updateExist` 或移除该复选框。

#### C-P1-7 协议相关的应用配置在控制台中不可达

- **位置**：`brainid-web/apps/mgpt/src/modules/application/index.tsx:70-81`（10 种协议）、`:108-120`（表单仅含基础字段）
- **问题**：控制台提供 `OAuth_v2.0`、`OAuth_v2.1`、`OpenID_Connect_v1.0`、`SAML_v2.0`、`CAS`、`JWT`、`Token_Based`、`Form_Based`、`Extended_API`，但对应的 8 个后端 Controller（`OAuth20DetailsController`、`SAML20DetailsController`、`SamlApplicationService`、`CasDetailsController`、`JwtDetailsController`、`TokenBasedDetailsController`、`FormBasedDetailsController`、`ExtendedApiDetailsController`，均在 `brainid-mgpt/.../application/`）没有路由也没有 UI。
- **影响**：管理员可以创建 OAuth/SAML/CAS/JWT 应用，却永远无法配置 client id、回调地址、签名证书或 claim 映射，应用不可用且死路没有任何说明。
- **修复**：为每种协议增加详情子路由（或弹窗内的条件区块）；在此之前，将非 Basic 协议在下拉中标记为不可用，而不是静默接受。

#### C-P1-8 角色成员弹窗在请求中关闭后会自动重开

- **位置**：`brainid-web/apps/mgpt/src/modules/role/index.tsx:728`（`onOpenChange` 无 in-flight 守卫）、`:399`、`:417`；同类 `brainid-web/apps/mgpt/src/modules/identity/index.tsx:912`
- **问题**：弹窗可在 `memberAction` 为真时关闭，但 `handleAddMembers`/`handleRemoveMember` 随后用闭包中非空的 `memberRole` 调用 `setMemberRole({ ...memberRole })`，导致弹窗重新打开。
- **影响**：管理员关闭弹窗后请求完成，弹窗带着上一个角色重新弹出，看起来像关闭失败。
- **修复**：关闭时以 `memberAction` 守卫（`access/index.tsx:784-788` 已是正确范式），并用 `reloadNonce` 计数器替代重新设置对象来触发重载。

#### C-P1-9 同步器的 `sourceType`/`service` 组合不匹配时保存成功、运行时才失败

- **位置**：`brainid-web/apps/mgpt/src/modules/synchronization/index.tsx:747-767`、`:770-790`、`:73-92`、`:274-294`、`:730`、`:842`、`:946`；后端 `brainid-mgpt/.../synchronization/SynchronizationApplicationService.java:308-315`、`:233-254`、`:262-296`
- **问题**：两个下拉互相独立、无配对约束，选项来自两份互不相关的硬编码列表；三段表单区块无条件渲染；后端只在 `execute` 内部通过 `resolveService` 校验 bean 名称，`createSynchronizer`/`updateSynchronizer` 不做任何校验。
- **影响**：管理员可保存 `sourceType=LDAP` + `service=jdbcSynchronizerService` 并看到“已保存”，直到点击运行才失败；更严重的是 `execute` 在请求内同步执行 `service.sync()`，配置错误或慢同步会阻塞 HTTP 调用与弹窗。
- **修复**：按所选 `sourceType` 过滤 `formServiceItems`（或由其一推导另一），只渲染与来源类型相关的连接/规则字段（参考 `sms-settings/index.tsx:139-141,377`），并在保存时做服务端配对校验。

#### C-P1-10 生成的初始密码出现在 toast 与非密码输入框中

- **位置**：`brainid-web/apps/mgpt/src/modules/identity/index.tsx:253-262`；`brainid-web/apps/mgpt/src/modules/identity/index.tsx:809-813`
- **问题**：`toast.success(..., { description: password, duration: 8000 })` 把明文密码写入 DOM 并停留 8 秒；`<Input id="user-password">` 未设置 `type="password"`，也没有复制按钮。
- **影响**：初始密码对屏幕前任何人可见，且管理员只能手工抄写。
- **修复**：使用 `type="password"` + 显示/隐藏切换 + 复制到剪贴板按钮，并从 toast 描述中移除密码。

#### C-P1-11 密码策略数值字段把空值与非法输入静默归零

- **位置**：`brainid-web/apps/mgpt/src/modules/password-policy/index.tsx:86-89`（`toNumber`），使用点 `:154-162`；仅 `minLength` 有范围校验（`:144-146`）
- **问题**：`toNumber` 为 `Number.isFinite(parsed) && parsed >= 0 ? Math.round(parsed) : 0`，被用于 `lowerCase`/`upperCase`/`digits`/`specialChar`/`attempts`/`duration`/`expiration`/`history`/`occurances`。
- **影响**：清空“尝试次数”（或输入杂字符）会静默变成 `0`，等于关闭账号锁定；`Math.round` 还会把 `2.7` 静默接受为 `3`；管理员看到“已保存”后以为策略完好。
- **修复**：逐字段校验为非负整数并在提交时给出字段级错误；仅当用户显式输入 `0` 时才接受 `0`。

#### C-P1-12 下拉选项上限 100 行且拉取失败被静默吞掉

- **位置**：`brainid-web/apps/mgpt/src/modules/access/index.tsx:144-168`（三处 `.catch(() => [])`）、`:346-353`、`:396-397`、`:446-448`；`permission/index.tsx:162-180`；`group-member/index.tsx:96-114`、`:179-184`；`data-policy/index.tsx:266-284`、`:352-396`；`role/index.tsx:204`、`:234-239`
- **问题**：候选列表统一 `pageSize: 100`，失败时 `catch` 直接置空数组；“全选”只覆盖已加载页。
- **影响**：超过 100 个用户组/用户/应用的租户中，第 100 个之后的主体在任何下拉中都不可选，访问控制弹窗的“全选”实际是“前 100 个”；拉取失败时下拉为空（或模块显示通用空态），管理员无法区分“没有数据”与“请求失败”。
- **修复**：将这些下拉改为服务端搜索（或分页），并以 toast + 重试暴露失败（`role/index.tsx:210-217` 已是正确范式）。

#### C-P1-13 令牌过期产生一屏失败 toast 而非跳转登录

- **位置**：`brainid-web/apps/mgpt/src/utils/client.ts:8-14`；`brainid-web/packages/authentication/src/http/client.ts:11-25`；`brainid-web/apps/mgpt/src/components/mgpt-layout/index.tsx:32-34`；示例路由 `brainid-web/apps/mgpt/src/routes/identity/index.tsx:6-10`
- **问题**：`authClient.refresh()` 存在（`packages/authentication/src/clients/management.ts:55-79`）但从不调用，无 401 响应拦截器，无路由守卫；唯一的鉴权检查是渲染期判断 `session` 是否为 null。
- **影响**：`sessionStorage` 中存在但服务端已过期的会话，会让管理员停留在每个列表与下拉各弹一条“加载失败”的页面，无跳转、无恢复，只能手动输入 `/login`；所有模块的错误文案都提示“重试”，而重试不可能成功。
- **修复**：增加响应拦截器（401 时 `refresh()` 一次，失败清会话并跳 `/login`），并在 `consoleRoute` 增加 `beforeLoad` 守卫。

### 5.4 共享包与跨项目

#### X-P1-1 11 份本地 `formatDate` 副本且实现不一致，Safari/Firefox 下显示原始字符串

- **位置**：`brainid-web/apps/mgpt/src/modules/session/index.tsx:59`（会规范化空格分隔时间）；`identity/index.tsx:120`、`application/index.tsx:122`、`connector/index.tsx:112`、`data-policy/index.tsx:224`、`organization/index.tsx:108`、`group/index.tsx:89`、`synchronization/index.tsx:163`、`social-service/index.tsx:122`、`permission/index.tsx:123`、`role/index.tsx:105`（直接 `new Date(value)`）
- **问题**：11 个模块各自定义 `formatDate(value: string | undefined, locale: string)`；只有会话页会把 `'YYYY-MM-DD HH:mm:ss'` 规范化为 ISO 再解析，其余 10 处直接解析非标准格式；`@brainid/i18n` 的 `formatDate` 只接受 `Date | number`，因此全项目未被使用。
- **影响**：后端返回空格分隔时间（mock 数据与审计筛选参数均如此），Chrome 容忍该格式，但 Safari/Firefox 会得到 `Invalid Date`，这 10 个模块会回退显示原始字符串而非本地化时间；同一时间戳在不同模块显示不一致。
- **修复**：将字符串解析与本地化统一收进 `@brainid/i18n`（扩展 `formatDate` 接受字符串并做规范化），删除 11 份副本。

#### X-P1-2 表单校验错误只走 toast，`FieldError` 未导出且 `aria-invalid` 全项目为 0

- **位置**：`brainid-web/packages/share-ui/src/index.ts:59-63`（仅导出 `Field`、`FieldDescription`、`FieldGroup`、`FieldLabel`、`FieldSeparator`）；`brainid-web/packages/share-ui/src/components/ui/field.tsx:202`
- **问题**：`FieldError`（以及 `FieldSet`、`FieldLegend`、`FieldContent`、`FieldTitle`）未从包根导出，两个 app 中 `FieldError` 与 `aria-invalid` 出现次数均为 0；所有校验失败只以 toast 呈现，焦点不移动。
- **影响**：键盘与屏幕阅读器用户只听到一条无字段上下文的提示，必须自己寻找出错的输入框；这也是 C/S 系列多条“校验只走 toast”问题的根因。
- **修复**：从 `index.ts` 导出 `FieldError` 等原语，在表单中同时设置 `aria-invalid` 与 `aria-describedby`，并把焦点移到第一个出错字段，toast 保留为摘要。

#### X-P1-3 未挂载 ThemeProvider：深色模式不可达，toast 可能与应用主题不一致

- **状态（v1.1）**：**仍存在**。
- **位置**：`brainid-web/apps/sso/src/App.tsx:14`、`brainid-web/apps/mgpt/src/App.tsx:14`；`brainid-web/packages/share-ui/src/components/ui/sonner.tsx:14`
- **问题**：`Toaster` 调用 `next-themes` 的 `useTheme()`，无 Provider 时返回 `undefined`，Sonner 回退到 `system`；而应用从不设置 `.dark` 类，`globals.scss` 的 `.dark` 主题块、`dark:` 变体与 `EChart` 的深色重绘观察器都不可达。
- **影响**：系统处于深色模式时应用仍是浅色，toast 却渲染为深色；`apps/sso/src/modules/logout/index.tsx:47` 等 `dark:` 变体永不生效。
- **修复**：挂载 `ThemeProvider`，或显式给 `Toaster` 传 `theme="light"`（与 S-P2-12 为同一问题）。

---

## 6. P2 问题

### 6.1 SSO 与认证

| ID     | 位置 | 问题 | 影响 | 修复 |
| ------ | ---- | ---- | ---- | ---- |
| S-P2-1 | `apps/sso/src/modules/login/index.tsx:116`（对照 `forgot-password/index.tsx:215`） | 登录配置加载失败后 `loading` 置 false 并渲染完整表单（`options === null`），唯一反馈是 8 秒 toast（带重试动作） | toast 自动消失后用户面对一个只能返回“无法加载登录配置”的死表单 | 渲染持久错误态 + 重试按钮，与忘记密码页保持一致 |
| S-P2-2 | `apps/sso/src/hooks/use-finish-login.ts:24` | `loginRedirectTarget` 回退到 `/login`，随后 `window.location.assign('/login')` 丢弃原查询串且无任何提示 | `redirect_uri` 未在白名单（如新控制台域名未加入 `VITE_ALLOWED_REDIRECT_ORIGINS`）的用户被弹到裸登录页，再撞上“缺少跳转目标”错误，看不到真实原因 | 候选存在但被拒绝时给出明确错误，而非静默回退 |
| S-P2-3 | `apps/sso/src/modules/error/index.tsx:35` | `message` 取自 URL 并覆盖本地化描述 | 可在受信任 SSO 域显示任意文案（钓鱼话术）；React 已转义，无 XSS | 仅接受内部导航传入的 message，或移除参数并按 `code` 映射 |
| S-P2-4 | `apps/sso/src/modules/trust/index.tsx:36`；`social-callback/index.tsx:31` | 成功后 `window.location.assign(target)`，`/login/trust?ticket=…` 与 `/passport/callback/<provider>?code=…` 留在地址栏与历史 | 信任票据或 OAuth code 残留在地址栏、历史记录与 Referer 头中 | 跳转前用 `history.replaceState`（或导航到干净 URL）清除票据/code |
| S-P2-5 | `apps/sso/src/modules/mfa/index.tsx:61`；`context/session.tsx:23`；`:78` | `pendingMfa` 只存在于 React state，刷新后静默跳回 `/login` 且无提示；邮箱/短信因子没有重发入口 | 误刷新或丢失验证码会强制回到密码步骤且无解释；未收到验证码的用户卡死 | 缺失 `pendingMfa` 时解释原因；为因子 2/3 增加带倒计时的重发操作 |
| S-P2-6 | `apps/sso/src/modules/login/index.tsx:116` | `options.state` 是服务端 JWT（`brainid.auth.jwt.expires` 在 `application-sso.properties` 为 1800 秒），失败后页面从不重新加载 options | 标签页放置 30 分钟后用户看到服务端原文“Invalid login state”，只能手动刷新 | 响应表明 state 失效时重新加载 options（与图形码），或主动刷新 state |
| S-P2-7 | `apps/sso/src/modules/login/index.tsx:231`、`:65`、`:64`、`:199` | 任何 `qrTicket()` 失败都置 `qrState = 'UNAVAILABLE'`，被渲染为“该机构未配置扫码渠道”；`FAILED`/`INVALID` 在英文环境回显服务端中文；单次网络错误即置 `FAILED` 且不再重试；`Ticket.expiresIn` 被忽略 | 500 或断网被报成配置问题，英文用户看到中文，一次网络抖动需要手动刷新 | 区分“未配置 provider”与传输失败；状态映射本地化文案而非回显 `message`；对轮询瞬时错误做有限次重试 |
| S-P2-8 | `apps/sso/src/modules/login/index.tsx:289`、`:429`（后端 `SignService.java:52` 限 60 秒；`forgot-password/index.tsx:56` 已有倒计时） | `sendMobileCode` 未先执行 `identifierError()`，按钮仅在请求中禁用 | 用户可连续点击并收到未翻译的服务端英文“Please wait before requesting another code.” | 发送前校验手机号，并复用忘记密码页的 60 秒倒计时 |
| S-P2-9 | `apps/sso/src/modules/login/index.tsx:315`、`:257` | 所有校验失败都是 toast；没有字段标记 invalid，焦点停留在提交按钮；`identifierError()` 返回“Enter your account”这类 placeholder 文案作为错误文本，且不存在 `login.accountRequired` key | 键盘与屏幕阅读器用户只听到无上下文的提示；错误文案与占位符重复 | 设置 `aria-invalid` + `FieldError`/`aria-describedby`，焦点移到首个出错字段，toast 作为摘要 |
| S-P2-10 | `packages/authentication/src/core/envelope.ts:13`、`:22`；`clients/sso.ts:49`；`apps/sso/src/utils/errors.ts:24` | 认证包内硬编码英文（“Authentication request failed”等），`describeError` 对非 Axios 错误原样返回 `error.message` | zh-CN 用户可能看到英文内部信息，包括服务端限流与 state 校验的英文原文 | 为这些错误定义稳定 code 并在 SSO 语言文件映射；仅展示属于 API 契约的服务端消息 |
| S-P2-11 | `apps/sso/src/i18n/index.tsx:10`；`apps/sso/index.html:2`；`components/locale-button/index.tsx:19` | locale 每次加载都由 `navigator.language` 推导且从不持久化；`lang="zh-CN"` 硬编码；locale 按钮硬编码“简体中文/English”，而 `common.language` 在两份语言文件中存在却未使用 | 切换语言后刷新即丢失；屏幕阅读器对整页使用错误语言 | 持久化 locale，切换时更新 `document.documentElement.lang`，使用 `t('common.language')`（或删除未用 key） |
| S-P2-12 | `apps/sso/src/App.tsx:14`；`packages/share-ui/src/components/ui/sonner.tsx:14` | `Toaster` 依赖 `next-themes` 但未挂载 Provider（与 X-P1-3 同一问题） | 系统深色时应用浅色而 toast 深色 | 挂载 `ThemeProvider` 或传 `theme="light"` |
| S-P2-13 | `packages/authentication/src/clients/sso.ts:123`；`core/token-store.ts:32` | `refresh()` 与 `TokenStore.isExpired()` 在 `apps/sso` 中零调用，会话仅存内存 | 长驻页面持有的令牌可能过期而无刷新；`session.expiresAt` 从不检查；未使用的 API 暗示不存在的覆盖 | 在 `createCongress()`/长轮询前刷新，或删除未用表面 |
| S-P2-14 | `apps/sso/src/modules/login/index.tsx:398-399`（另有 `:416`、`:449`、`:466`） | 三个 tab 面板渲染相同的 `id="identifier"`/`password`/`captcha`/`otp`；`@ui-sdk` 在退场动画期间保持旧面板挂载 | 切换 tab 期间存在重复 id，`FieldLabel htmlFor` 可能指向隐藏的旧输入框（点击标签无可见焦点），密码管理器可能错误关联 | id 加 tab 后缀（`identifier-${mode}`），或仅渲染当前 tab 的表单 |
| S-P2-15 | `apps/sso/tsconfig.json:8`；`apps/sso/src/App.tsx:9` | `include` 为 `["src", "vite.config.ts"]`，`npm run typecheck` 从不检查 `test/`；应用内无 React 错误边界 | 测试文件可能与类型漂移而不被发现；渲染抛错（如在 Provider 外使用 `useSession`）会让页面空白且无恢复 | 把 `test` 加入 `include`；用错误边界包裹 `RouterProvider` 并渲染既有 `/error` 内容 |

复核注记（v1.1）：

- **S-P2-2 已修复**：`apps/sso/src/utils/redirect.ts` 的 `resolveLoginRedirect` 返回 `missing` / `untrusted` / `ok` 三态，`useFinishLogin` 对 `untrusted` 导航到 `/error?code=400` 并使用新的 `login.untrustedRedirect` 文案；E2E 新增“rejects an untrusted login redirect with a persistent error”。
- **S-P2-5 / S-P2-6 / S-P2-7 / S-P2-8 / S-P2-9 / S-P2-14 仍存在**：MFA 状态与重发、登录 `state` 过期、QR 失败映射与重试、手机验证码冷却、校验只走 toast、重复 DOM id 均未在并行改动中触及（`login/index.tsx:366`、`:428`、`:445`、`:478`、`:495` 复核确认）。
- **S-P2-11 / S-P2-12 / S-P2-13 仍存在**：locale 持久化与 `lang`、ThemeProvider、令牌刷新在 SSO 侧的使用均未改动。

### 6.2 mgpt 控制台核心

| ID     | 位置 | 问题 | 影响 | 修复 |
| ------ | ---- | ---- | ---- | ---- |
| M-P2-1 | `apps/mgpt/src/components/mgpt-layout/index.tsx:39`；`routes/history/index.tsx:8`；`routes/file/index.tsx:8`；`routes/schedule/index.tsx:8` | `/history`、`/files`、`/jobs` 存在于 `routeTree` 但不在 `NAV_SECTIONS`，`findNavItem` 返回 `undefined`，`activeTitle` 回退到 `t('nav.dashboard')` | 直接输入这些 URL 会看到面包屑写着“Dashboard”的占位页；`/history` 标题为“Audit Log”，与侧边栏审计分组重复且像坏掉的副本 | 加入 `NAV_SECTIONS` 或删除路由；为无导航项的路由提供显式标题映射 |
| M-P2-2 | `apps/mgpt/src/components/mgpt-sidebar/index.tsx:96` | 分组 `Collapsible defaultOpen={isActive}` 为非受控用法，`@ui-sdk/core` 只在初始状态读取 `defaultOpen`，且关闭面板会被卸载 | 激活路由切换到已挂载为折叠状态的分组时，分组保持关闭且激活链接不在 DOM 中，用户失去位置指示 | 改为受控（`open`/`onOpenChange`，在 `isActive` 变真时打开），或传 `keepMounted`/`hiddenUntilFound` |
| M-P2-3 | `apps/mgpt/src/components/mgpt-layout/index.tsx:53`；`packages/share-ui/src/components/ui/sidebar.tsx:81` | `SidebarProvider` 会把 `sidebar_state` 写入 Cookie，但 `MgptLayout` 不传 `open`/`defaultOpen`，`defaultOpen` 恒为 true；全项目无读取方 | 折叠侧边栏的偏好每次刷新都丢失 | 读取 `sidebar_state` Cookie 作为 `defaultOpen`（或受控 `open`/`onOpenChange`） |
| M-P2-4 | `apps/mgpt/src/components/mgpt-layout/index.tsx:64`（E2E 断言在 `e2e/mgpt-skeleton.spec.ts:484`） | 触发器 `aria-label={t('common.openNavigation')}` 覆盖组件自带 `sr-only` 文本且不随 `useSidebar().state` 变化；`common.closeNavigation` 已存在却未使用 | 侧边栏展开时屏幕阅读器仍听到“打开导航” | 按 `state === 'expanded'` 切换 `common.closeNavigation` / `common.openNavigation`，并同步更新 E2E 断言 |
| M-P2-5 | `apps/mgpt/src/i18n/index.tsx:10`；`apps/mgpt/index.html:2` | locale 仅由 `navigator.language` 推导、无持久化；`lang="zh-CN"` 硬编码且从不写 `document.documentElement.lang` | 切换到英文后刷新丢失；屏幕阅读器对英文内容仍按 zh-CN 朗读 | 持久化 locale 并在挂载与切换时更新 `document.documentElement.lang` |
| M-P2-6 | `apps/mgpt/src/components/audit-log/index.tsx:87`；`modules/session/index.tsx:293`；`modules/history/login/index.tsx:66`（共 16 处） | `bg-emerald-500/10 text-emerald-600 dark:text-emerald-400` 逐字重复；`globals.scss` 定义了 `--brand*` 与 `--chart-1..5`，但没有成功色 token | 违反“不得硬编码主题已定义颜色”，成功态不会跟随主题变化，16 份副本容易漂移 | 在 `globals.scss` 增加 `--success`/`--success-soft` token，并为 `Badge` 增加 CVA `success` 变体 |
| M-P2-7 | `apps/mgpt/src/modules/error/index.tsx:50`；`modules/login/callback/index.tsx:69` | `className="mt-2 bg-brand px-8 text-brand-foreground hover:bg-brand/90"` 直接覆盖，绕过 `buttonVariants` | 规则要求变体用 CVA 表达；这两个品牌按钮会与共享按钮的焦点/禁用/按压微状态漂移 | 在 `packages/share-ui/src/components/ui/button.tsx` 增加 `brand` 变体并使用 `variant="brand"` |
| M-P2-8 | `apps/mgpt/src/utils/errors.ts:8` | `describeError` 只读取 `message` → `detail` → `title`，丢弃 RFC 9457 的 `code` 与 `traceId` | 5xx 时用户只看到固定标题，无可用于与后端日志关联的标识 | toast 描述中在存在时附加 `traceId`（与 `code`） |
| M-P2-9 | `apps/mgpt/src/context/session.tsx:22` | `clear: () => setSessionState(null)` 未调用 `authClient.clear()`，`TokenStore` 仍保留访问令牌，请求拦截器继续发送 `Authorization` | 当前唯一调用方 `handleLogout` 会先调用 `authClient.logout()`，因此是潜在问题；一旦新增调用方（如 M-P0-2 的 401 处理），会出现“显示登录页却仍携带失效令牌” | `clear: () => { authClient.clear(); setSessionState(null); }` |
| M-P2-10 | `apps/mgpt/src/hooks/use-navigation-progress.ts:5` | `MIN_VISIBLE_MS = 300` 是魔法数字；hook 只跟踪 `onBeforeNavigate`/`onResolved`；由于路由全部静态导入且无 loader/`pendingComponent`，导航约 1ms 完成 | 每次点击（包括点击当前已激活的侧边栏链接）进度条都闪 300ms，而真正等待（数据拉取）完全没有进度反馈，读起来像卡住的 spinner | 移除，或由真实 pending 工作（route loader/`pendingComponent`）驱动，并从 `readMotionTokens()` 读取时长 |
| M-P2-11 | `apps/mgpt/src/modules/history/login/index.tsx:141`（另 `access/index.tsx:52`、`synchronizer/index.tsx:84`、`connector/index.tsx:98`、`system/index.tsx:122`）；`modules/session/index.tsx:280` | `rowKey={(row) => row.id ?? ''}` 用在 `id` 可为空的模型上（`packages/api-client/src/models/login-history.ts:25`）；`key={session.id ?? session.sessionId}` 可能为 `undefined` | 后端省略 `id` 时 React 会告警重复 key，行渲染与动画可能错乱；`undefined` key 使 reconciliation 不可预测 | 回退到稳定复合键（如 `${row.sessionId ?? ''}-${row.loginTime ?? index}`），或由后端保证 `id` |
| M-P2-12 | `apps/mgpt/src/services/ldap-context.ts:10`（另 `password-policy.ts:12`、`sms-provider.ts:12`）；`packages/authentication/src/core/envelope.ts:17` | `unwrap` 返回 `envelope.data as T` 而不校验是否存在，这三个服务又包了一层 `?? null` | `code: 0` 但无 `data` 与“未配置”不可区分，设置表单渲染为空，管理员可能用空白覆盖真实配置；违反“默认值掩盖失败” | 让 `unwrap` 在 `data` 为 `undefined` 时抛错（或由服务断言存在），仅在契约明确“未配置”时保留 `null` |
| M-P2-13 | `apps/mgpt/src/services/storage-config.ts:3`；`apps/mgpt/src/services/users.ts:34` | 两处硬编码 `/apis/brainid.tolim.cn/v1alpha1`；`importUsers` 手工构建 `FormData` 并自行解包；`storage-config.ts` 手写 `StorageConfig`/`Envelope` 类型，无 OpenAPI 派生 | 前缀变更会静默破坏这两条路径；后端结构变化不会被 `tsc` 捕获 | 将接口纳入 OpenAPI 规范、重新生成 `@brainid/api-client` 并调用生成方法 |
| M-P2-14 | `apps/mgpt/src/i18n/locales/en.json`（`zh_cn.json` 相同） | 死 key：`common.language`、`common.closeNavigation`、`nav.menu`、`nav.synchronization`、`nav.settings`（已通过扁平化两份文件并检索全部 `t('…')`/`labelKey`/`titleKey` 调用点确认） | 5 个 key 有维护成本却无消费者；`common.closeNavigation` 明显是为 M-P2-4 准备却被遗忘 | 删除，或将 `common.closeNavigation` 接入侧边栏触发器 |
| M-P2-15 | `apps/mgpt/src/components/audit-log/index.tsx:175` | `fetchPage` 位于 effect 依赖数组中；当前 5 个调用方都传入模块级函数因而稳定 | 第一个传入内联箭头函数的消费者（例如为绑定筛选）会导致每次渲染都发起无界请求循环 | 用类型表达稳定性要求，或通过 ref 持有最新值再调用 |
| M-P2-16 | `apps/mgpt/src/components/mgpt-layout/index.tsx:38` | `institutionName = session.user.instName \|\| t('header.signedInAs')` 把标签文案当作数据值渲染在侧边栏页脚 | `instName` 缺失时页脚显示“当前账号/Signed in as”而非名称，看起来像渲染缺陷 | 回退到 `session.user.username`/`email`，或隐藏该行 |
| M-P2-17 | `e2e/mgpt-skeleton.spec.ts:20`（另 `:185`、`:209`、`:268`、`:281`、`:327`、`:349`、`:414`、`:429`） | 截图前使用固定 `page.waitForTimeout` | 每次运行约 5 秒空转，慢机器上易抖动；测试规则要求确定性等待 | 等待具体条件（`expect(...).toBeVisible()`、`toHaveScreenshot({ animations: 'disabled' })` 或网络空闲断言） |

复核注记（v1.1）：

- **M-P2-8 部分修复**：`apps/mgpt/src/utils/errors.ts` 新增 `errorCode(error)` 读取 ProblemDetail 的 `code`，`modules/organization/index.tsx` 用它把 6 个组织错误码映射为 i18n 文案；但 `describeError` 仍未附加 `traceId`，其余模块仍只显示通用文案。
- **M-P2-9 仍存在**：`apps/mgpt/src/context/session.tsx:22` 的 `clear` 仍只清 React state；新的 401 处理走 `authClient.clear()`（在 `utils/client.ts` 的 `redirectToLogin()` 内），因此当前路径安全，但 `SessionProvider.clear()` 本身仍是不完整契约。
- **M-P2-1 / M-P2-2 / M-P2-3 / M-P2-4 / M-P2-6 / M-P2-7 / M-P2-10 / M-P2-11 / M-P2-12 / M-P2-13 / M-P2-14 / M-P2-15 / M-P2-16 仍存在**；`M-P2-13` 因存储入口下架而只剩 `services/users.ts:34` 一处硬编码前缀。

### 6.3 mgpt 业务模块

| ID     | 位置 | 问题 | 影响 | 修复 |
| ------ | ---- | ---- | ---- | ---- |
| C-P2-1 | `apps/mgpt/src/modules/organization/index.tsx:847`（对照 `packages/share-ui/src/components/ui/button.tsx:18-19`） | 删除确认按钮用 `className="bg-destructive text-white hover:bg-destructive/90"` 手写变体；其余 10 处删除确认使用默认 primary 变体，仅 `identity/index.tsx:516-521`（批量删除）使用 `variant="destructive"` | 破坏性操作视觉不一致，且手写 class 绕过 CVA 微状态 | 所有破坏性确认统一使用 `variant="destructive"`，删除手写 class |
| C-P2-2 | `social-service/index.tsx:369`；`group-member/index.tsx:300`；`permission/index.tsx:347`；`application/index.tsx:322`；`connector/index.tsx:310`；`group/index.tsx:252`；`role/index.tsx:345`；`synchronization/index.tsx:426`；`identity/index.tsx:326`；`organization/index.tsx:430` | `deleteTarget.id ? [deleteTarget.id] : []`：无 id 的行会提交 `ids=[]` 并仍提示“已删除” | 静默的空删除（`access/index.tsx:476` 与 `data-policy/index.tsx:692` 守卫正确） | 统一采用 access/data-policy 的守卫写法 |
| C-P2-3 | `social-service/index.tsx:704,737`；`permission/index.tsx:636,648`；`application/index.tsx:602`；`connector/index.tsx:584`；`group/index.tsx:520`；`config/index.tsx:286`；`synchronization/index.tsx:743`；`data-policy/index.tsx:991`；`role/index.tsx:680`；`identity/index.tsx:732,741`（仅 `organization/index.tsx:703` 使用 `noValidate`） | 原生 `required` 会阻止提交，使本地化的 `…Required` toast 成为不可达死代码 | 用户看到未翻译的浏览器提示，本地化校验文案永不触发 | 统一使用 `noValidate`（或删除不可达 toast） |
| C-P2-4 | 枚举直出：`permission/index.tsx:502`、`group-member/index.tsx:432`、`synchronization/index.tsx:595`；硬编码英文 placeholder：`permission/index.tsx:646,696,705`、`application/index.tsx:641`、`connector/index.tsx:617,666`、`synchronization/index.tsx:823,854,865,913,958,970,982,994`、`social-service/index.tsx:714`、`config/index.tsx:459,472,484,515`、`storage/index.tsx:336,347,361`、`ldap/index.tsx:493`、`email-settings/index.tsx:293,392`、`data-policy/index.tsx:989` | 原始枚举值与英文占位符直接渲染 | zh-CN 用户看到英文枚举与英文占位符 | 增加语言 key 并通过 `t()` 映射枚举 |
| C-P2-5 | `apps/mgpt/src/utils/errors.ts:8-20` | 只读取 `message`/`detail`/`title`，丢弃 ProblemDetail 的 `code` 与 `traceId`（与 M-P2-8 同一函数） | 用户无法向支持提供关联 id | 存在时把 `traceId` 附加到 toast 描述 |
| C-P2-6 | `apps/mgpt/src/services/storage-config.ts:3`、`:32-50`；`apps/mgpt/src/services/users.ts:34` | 硬编码 API 前缀；`storage-config.ts` 自行实现 `Envelope`/`requireSuccess`/`requireData` 而非复用 `unwrap` | 与其余服务的解包行为不一致（与 M-P2-13 同源） | 共享一个前缀常量并复用 `unwrap` |
| C-P2-7 | `apps/mgpt/src/modules/config/index.tsx:177-181`（按钮启用条件 `:226-235`） | `handleReset` 直接用 `saved` 覆盖表单且无确认；没有任何模块阻止导航或确认丢弃脏表单（最大表单为 config 20 字段、synchronization 16 字段） | 误点重置即静默丢弃大量输入 | 跟踪 dirty 状态并在重置/关闭/导航时确认 |
| C-P2-8 | `group/index.tsx:378-380` 与 `:415-424`；`role/index.tsx:529-531` 与 `:575-584`（`organization/index.tsx:610-616` 正确禁用） | 默认用户组/默认角色有标记但删除按钮未禁用 | 可删除系统默认组/角色 | 采用 organization 的 `isPrimary` 禁用写法 |
| C-P2-9 | `connectors.form.credentialsHint`、`synchronizers.form.credentialsHint`（en 与 zh_cn） | 英文“leave the prefilled value to keep it unchanged”与中文“可留空保持原样”给出相反操作指引 | 两种做法实际都能工作（留空 → `undefined` → 后端跳过），但两种语言告诉用户做不同的事 | 对齐两份文案 |
| C-P2-10 | `email-settings/index.tsx:227-241`；`sms-settings/index.tsx:243-258`；`ldap/index.tsx:268-277`、`:229-245`、`:521-523`；`storage/index.tsx:249-258`、`:193-226`（正确范式） | SMTP/SMS 只有刷新与保存，没有测试发送；LDAP 的 `testLdapContext()` 不带参数，测的是已保存配置而非表单，且 `ldap.testHint` 位于表单底部远离按钮 | 管理员无法验证 SMTP/SMS 配置；LDAP 测试结果与当前表单不一致 | 为 SMTP/SMS 增加测试发送；LDAP 改为测试表单值并把提示移到按钮旁 |
| C-P2-11 | `permission/index.tsx:84-85`、`:116-117`、`:315-316`（对话框字段 `:630-717`，表格列 `:448-454`） | `FormState` 声明并回传 `parentId`/`parentName`，但没有任何输入渲染它们，表格也没有父级列 | 无法在控制台创建或修改权限层级 | 增加父级下拉（或从 `FormState` 移除这些字段） |
| C-P2-12 | `organization/index.tsx:151`、`:247-283`、`:214-245` | 组织树从分页平铺列表渲染（每页 20 条），`rowsByParent`/`hiddenOrgIds`/`visibleRows` 只基于当前页，而缩进由完整 `treeNodes` 计算 | 折叠父节点只隐藏同页子节点；缩进暗示的层级可能不在本页；折叠全部父节点后显示“无组织”但 `total` 非零 | 改为基于 `treeNodes` 渲染，或一次拉取整棵树 |
| C-P2-13 | `organization/index.tsx:317`（后端 `OrganizationApplicationService.java:118-124`） | 父级下拉只排除 `node.key === form.id`，未排除其子孙，而后端会拒绝（`ORGANIZATION_PARENT_CYCLE`） | 无数据损坏，但用户白白提交一次并得到通用 toast | 排除 `form.id` 的整棵子树 |
| C-P2-14 | `data-policy/index.tsx:584`（字段隐藏于 `:1368`）、`:577`（禁用于 `:1326`）、`:550-552`、`:1187`、`:1293` | `scope === 'NONE'` 时静默丢弃非空 `rowFilter`；只要 `maskPattern` 非空就提交 `mask`，即使对应策略下输入被禁用；只填 `keepPrefix`/`keepSuffix` 的脱敏行被静默跳过；条件行与脱敏行用数组索引作为 key | 用户输入被静默丢弃或提交陈旧值；删除行会复用 DOM 节点（含已打开的 `Select` 弹层） | 丢弃 `rowFilter` 时提示；策略切换时清空 `mask`；行 key 改用稳定 id |
| C-P2-15 | `synchronization/index.tsx:443-460`（日志路由 `routes/control/index.tsx:78-82`） | 运行后提示“同步完成”并重载，但从不链接到 `/logs/synchronizer` | 用户需要手动去找日志 | toast 增加跳转日志页的 action |
| C-P2-16 | `packages/api-client/src/models/social-provider.ts:35`；`social-service/index.tsx:468-475` | 模型定义了 `redirectUri` 且查询支持筛选，但模块从不读写该字段，表格列也没有 | 管理员无法查看或设置社交 provider 的 OAuth 回调地址 | 表单增加该字段、表格增加该列 |
| C-P2-17 | `organization/index.tsx:399`；`social-service/index.tsx:322`；`password-policy/index.tsx:88` | 数值强制转换默认值不一致（`Number(x) \|\| 0`、`Number.isFinite(x) ? x : 1`、`toNumber` 归零） | 输入错误会静默变成 0 或 1 且无错误提示 | 校验并拒绝，而不是默认值兜底 |
| C-P2-18 | `group-member/index.tsx:606`（搜索框 `:554-559`） | 提交按钮为 `type="submit"` 且与实时搜索输入同处一个 `<form>` | 在筛选框按回车会触发“添加成员” | 搜索输入独立成表单，或页脚按钮改 `type="button"` + 显式处理 |
| C-P2-19 | `identity/index.tsx:730`；`identity/index.tsx:748` | 编辑时禁用用户名字段但无解释、无 `aria-describedby`；邮箱用 `type="email"` 交给浏览器校验（未翻译提示），模块自身的邮箱校验永不触发 | 用户不知道为什么不能改用户名；邮箱错误提示未本地化 | 增加说明为什么用户名不可变；统一 `noValidate` + 显式校验 |
| C-P2-20 | `connector/index.tsx:103`；`synchronization/index.tsx:151,155`；`social-service/index.tsx:113`；`ldap/index.tsx:80,87`；`email-settings/index.tsx:70`；`sms-settings/index.tsx:70`（正确范式 `storage/index.tsx:91-92,148-150`） | `toForm()` 直接把后端返回的明文密钥写入表单状态（后端确实返回明文，见 `SynchronizationApplicationService.java:75`、`:304`） | 明文密钥进入 React state 与 DOM | 采用 storage 的 `secretConfigured` 范式（留空即不变），让明文密钥不进入前端状态 |
| C-P2-21 | `file/index.tsx:6`；`schedule/index.tsx:6`；`components/module-placeholder/index.tsx:26,34-35` | 占位模块自述清楚（标题、说明、徽标），且可从侧边栏访问 | 可接受；但文案没有说明模块将包含什么、何时交付 | 无需修复；若要改进可补充范围与计划 |

复核注记（v1.1）：

- **C-P2-5 部分修复**：与 M-P2-8 同源，`errorCode` 已可用于映射错误码，但 `describeError` 未附加 `traceId`。
- **C-P2-13 部分修复**：删除/保存失败的提示已按错误码本地化（含 `ORGANIZATION_PARENT_CYCLE`），但父级下拉仍未排除 `form.id` 的子树，用户仍会提交一次才被拒绝。
- **C-P2-1 至 C-P2-4、C-P2-6 至 C-P2-12、C-P2-14 至 C-P2-20 仍存在**：业务模块的交互与文案问题未在并行改动中处理。

### 6.4 共享包与跨项目

| ID     | 位置 | 问题 | 影响 | 修复 |
| ------ | ---- | ---- | ---- | ---- |
| X-P2-1 | `packages/share-ui/src/components/ui/*.tsx`（25 个文件 `import { cn } from 'cn'`）；`packages/share-ui/src/lib/utils.ts` | 生成组件使用 npm 包 `cn`（shadcn 官方 clsx+tailwind-merge 替代品），而 `lib/utils.ts` 另用 `clsx` + `tailwind-merge` 定义了同名 `cn`，规则要求 `cn` 只保留在 `lib/utils.ts` | 两套类名合并实现并存，合并语义可能不一致（尤其自定义 token 与 Tailwind v4 工具类），且 `clsx`/`tailwind-merge` 依赖实际冗余 | 统一到一处：要么让生成组件改用 `lib/utils.ts`（需评估预设不可变约束），要么删除 `lib/utils.ts` 的重复实现并在规则中明确 |
| X-P2-2 | `packages/share-ui/src/styles/globals.scss:4` | 使用 `@import url('tw-animate-css')`，而 `.agents/rules/frontend-ui.md` 明确要求 `@import url('tw-animate-css/dist/tw-animate.css')` | 与规则字面不符（当前 `styles:check` 仍通过，说明可解析），未来升级可能失效 | 改为规则指定的路径 |
| X-P2-3 | `apps/mgpt/src/hooks/use-gsap-reveal.ts` 与 `apps/sso/src/hooks/use-gsap-reveal.ts`；`apps/mgpt/src/hooks/use-navigation-progress.ts` 与 `apps/sso/src/hooks/use-navigation-progress.ts` | 两个 hook 在两个 app 中字节级相同 | 违反“共享动效应放在 `packages/share-ui` 或所属功能组件”的意图，修复需改两处 | 下沉到 `@brainid/share-ui`（`hooks/*` 导出已存在） |
| X-P2-4 | `packages/share-ui/src/components/navigation-progress.tsx:87` 与 `:62` | 同一元素既被内联 `style={{ transform, opacity }}` 驱动，又被 `gsap.to` 驱动 | 规则禁止“同一元素上运行两个竞争动画”，React 重渲染会与补间互相覆盖，可能抖动 | 移除内联 style，完全交给 GSAP（含 reduced-motion 分支的 `gsap.set`） |
| X-P2-5 | `packages/share-ui/src/components/charts/echart.tsx:70-95` | `ariaLabel` 可省略，此时不渲染 `role="img"`；第二个 effect 以 `[option]` 为依赖，调用方每次渲染传入新对象会重复 `setOption` | 图表可能没有无障碍名称（规则要求每个非装饰性图表设置 `ariaLabel`）；无谓重绘 | 让 `ariaLabel` 成为必填或省略时告警；用稳定 option 或深比较 |
| X-P2-6 | `packages/share-ui/src/components/date-range-picker.tsx:31`、`:80-96` | `clearLabel` 默认空串，渲染无无障碍名称的按钮；只选起点时不回调也不展示部分区间 | 屏幕阅读器无法识别“清除”按钮；用户以为选择未生效 | 默认提供本地化清除文案；展示已选起点并允许只选单日 |
| X-P2-7 | `packages/share-ui/test/*`（19 项） | 全部使用 `renderToStaticMarkup` 做字符串断言，无交互、键盘、焦点、reduced-motion、深色重绘行为测试；`DateRangePicker` 零测试 | 规则要求的键盘可达性与减动效行为无自动化保障 | 引入 jsdom + `@testing-library/react`（或 user-event）补行为测试，覆盖 `DateRangePicker` 区间逻辑与 `EChart` 主题/减动效分支 |
| X-P2-8 | 15 个 app 文件（示例 `apps/mgpt/src/components/audit-log/index.tsx:87`） | 硬编码 `emerald`/`sky`/`rose` 状态色（与 M-P2-6 同源） | 违反主题 token 规则，状态色不跟随主题、16 份副本易漂移 | 增加语义 token 与共享 `StatusBadge` 组合 |
| X-P2-9 | `apps/*/src/i18n/index.tsx:10`；`apps/*/index.html:2` | locale 不持久化、`lang` 不更新（与 S-P2-11、M-P2-5 同源） | 语言选择刷新即丢；屏幕阅读器语言错误 | 持久化 + 更新 `document.documentElement.lang` |
| X-P2-10 | `packages/share-ui/src/components/ui/sidebar.tsx:67` 等生成组件；`packages/api-client/entry/api-client.ts:1` | 预设生成组件与生成入口含注释，而 `.agents/rules/comment.md` 只允许 Java 注释 | 规则与技术栈冲突：每次用 shadcn CLI 或生成脚本重新生成都会重新引入违规 | 在 `comment.md` 中为“由 shadcn CLI / OpenAPI 生成器产出的文件”增加显式豁免 |
| X-P2-11 | `packages/api-client/src/git_push.sh`、`src/.npmignore`、`src/.openapi-generator-ignore`、`src/.openapi-generator/` | OpenAPI 生成器样板仍提交在仓库中 | 噪音与误用风险（`git_push.sh` 是生成器自带的推送脚本） | 在 `clean-generated.mjs` 中清理或加入 `.gitignore` |
| X-P2-12 | 仓库根（无 `.github`）；`e2e/*.spec.ts` 的 `test.skip` | 无前端 CI；E2E 未配置 base URL 时全部跳过（与 M-P1-8 同源） | lint/typecheck/单测/E2E 均无门禁，`npm run test:e2e` 假绿 | 增加 CI 工作流（lint + typecheck + test + e2e），未配置 base URL 时失败 |
| X-P2-13 | `packages/i18n/src/i18n.ts:52-60`、`:38-40`、`:97-105` | `setLocale` 在 loader 失败时直接抛出且调用方未处理；`availableLocales` 只反映预加载消息；默认 `missingKey` 返回原始 key，无开发期告警 | 切换语言失败会让 UI 静默保持旧语言或抛未捕获错误；缺失 key 会把 `login.foo` 这类原始 key 展示给用户 | 为 `setLocale` 增加失败语义与调用方处理；`availableLocales` 纳入 loader 资源；开发环境对缺失 key 告警 |

### 6.5 并行改动引入的新问题（v1.1 新增）

| ID  | 位置 | 问题 | 影响 | 修复 |
| --- | ---- | ---- | ---- | ---- |
| N-1 | `apps/mgpt/src/utils/client.ts`（12 行，含 `/** */` 块）；`apps/sso/src/utils/redirect.ts`（5 行）；`apps/sso/src/utils/handoff.ts`（5 行）；`apps/sso/src/modules/logout/index.tsx`（2 行 `//`）；`apps/sso/src/modules/login/index.tsx`（1 行 `//`） | 并行改动在 `.ts`/`.tsx` 中新增了约 25 行注释，其中包含 `/** ... */` 块注释 | 直接违反 `.agents/rules/comment.md`（注释仅允许出现在 Java 源文件，且只允许单行 `//`） | 删除这些注释，把“为什么”写进代码命名或本审查文档；若确需保留，先在 `comment.md` 增加显式豁免 |
| N-2 | `apps/sso/src/modules/login/index.tsx:107-113` | 能力门禁采用 fail-closed（`options?.phoneLoginEnabled === true` 等），字段缺失即视为不可用 | 若前端先于后端（或网关缓存的 OpenAPI 规范）发布，手机登录、扫码与社交登录会全部消失，用户只能账号密码登录 | 明确前后端发布顺序与最低后端版本；在登录页对“能力字段缺失”与“能力关闭”做可区分的降级提示 |
| N-3 | `apps/mgpt/src/utils/client.ts`（`AUTH_ENDPOINT_PATTERN = /\/(?:login\|logout\|sign)(?:\/\|$)/`） | 刷新与 401 重放逻辑会跳过任何 URL 中含 `login`/`logout`/`sign` 路径段的请求 | 当前 mgpt 业务路径不含这些段，风险低；但未来新增形如 `/apps/{id}/login-url` 的业务接口会被永久排除在刷新与重放之外，表现为“只有该接口 401” | 改为精确匹配认证端点前缀（如 `/apis/.../sign/` 与 `/login`、`/logout` 全路径），并为豁免列表补单元测试 |
| N-4 | `apps/mgpt/src/modules/storage/index.tsx`；`apps/mgpt/src/services/storage-config.ts` | 存储配置入口与路由已移除，但页面与服务代码仍保留在仓库中 | 不可达死代码：`storage-config.ts` 仍硬编码 API 前缀与手写信封（与 M-P2-13 叠加），未来后端就绪时容易忘记同步 | 在后端接口就绪前将两者移出构建并在任务跟踪中记录（不要在源码中加注释），就绪后连同 OpenAPI 一起重新接入 |

---

## 7. 值得肯定的做法

- **国际化扎实**：mgpt 两份语言文件各 1229 键、sso 各 100 键，键集合零差异、无空值、无占位符不匹配；除枚举与英文 placeholder 外，JSX 中没有硬编码用户可见文案。
- **服务层统一**：除 storage 与 users 导入外，所有模块都通过生成的 `@brainid/api-client` + `unwrap` 调用，请求形状受 OpenAPI 类型约束；`data-policies.ts` 因后端确实返回非信封体而正确跳过 `unwrap`。
- **异步数据处理一致**：列表普遍使用卸载安全标志、`reloadNonce` 重试、带稳定 id 与 `action: { label: retry }` 的错误 toast、`describeError` 提供详情；范围内无未处理的 Promise rejection。
- **共享原语的可访问性完好**：`EChart` 为每个图表设置 `role="img"` + `ariaLabel`；`NavigationProgress` 是真实的 `role="progressbar"` 且带 `aria-valuenow`；系统日志详情列使用 `sr-only` 表头；`Toaster` 在两个 app 中各挂载一次且参数完全符合规则。
- **动效合规（在实际运行处）**：`useGsapReveal` 读取 `readMotionTokens()` 并在 `prefersReducedMotion()` 时短路；`EChart` 在减动效下关闭动画；只动画 `transform` 与 `opacity`；`Table` 外层 `overflow-x-auto` 使宽表滚动而非溢出。
- **占位模块诚实**：`placeholder.description`（“该模块的路由、布局与国际化已接入，业务功能将在后续迭代中补齐。”）明确说明死路，而非伪造内容；`apps/mgpt/src` 内无 `//`、`/* */`、`TODO`、`console.*`、`innerHTML`、`eval`。
- **标杆模块**：`data-policy`（字段级校验 + 服务端 Validate 返回前三个字段错误 + `editing?.id` 守卫 + 稳定 toast id）、`storage`（`secretConfigured` + 测试表单值）、`access`（弹窗生命周期：打开时重置候选、请求中禁止关闭、搜索词变化清空选择、删完最后一行回退一页）。

---

## 8. 建议修复路线

1. **阶段 1 — 剩余 P0**：C-P0-1 应用编辑字段清零（唯一未修复的 P0）；随后清理 N-1 注释违规与 N-4 死代码。
2. **阶段 2 — 横切基础设施**：路由 `beforeLoad` 守卫（令牌与权限）、错误边界（两个 app）、导出 `FieldError` 并接入 `aria-invalid`、统一 `formatDate` 到 `@brainid/i18n`、挂载 `ThemeProvider`、按 `authorities` 做权限门禁、S-P1-2 重定向循环与 S-P1-1 恢复条件。
3. **阶段 3 — 高风险交互**：编辑详情请求竞态、候选选择陈旧、可选字段清空语义、批量操作部分失败、初始密码明文、协议详情入口。
4. **阶段 4 — 体验与合规 P2**：状态色 token 与共享 `StatusBadge`、破坏性按钮统一 `variant="destructive"`、统一 `noValidate`、语言持久化与 `lang` 更新、share-ui 去重（`cn`、hook、进度条）、规则豁免与生成样板清理。
5. **阶段 5 — 测试与 CI**：让 E2E 在未配置 base URL 时失败而非跳过；补分页/筛选/登出完整性/MFA 顺序用例；share-ui 补行为测试；增加前端 CI 工作流。

---

## 9. 残留风险与未验证项

- **未做运行时验证**：所有发现来自静态阅读并交叉核对后端与依赖源码；涉及时序的判断（进度条 300ms、`Collapsible` 卸载、`useGSAP` 只执行一次、TanStack 默认错误组件）依据已安装库源码推导，未在浏览器中观测。
- **C-P0-1 的映射细节**：结论基于 `ApplicationDto` 与 `Apps` 同为原始 `int` 且 `JpaServiceImpl.updateInternal` 写入所有非空列；若 DTO→实体映射器跳过缺失字段而非填零，影响范围会收窄到 `visible` 一个字段。
- **M-P0-1 的意图不可知**：若网关或未提交模块提供 `/config/storage`，该条降级为 P2（手写类型、未走生成客户端）。
- **401/403 真实响应体未确认**：未找到输出 ProblemDetail 的 Spring Security 入口点，因此 M-P0-2 的实际症状可能更差（原始 HTML 错误页）或更好。
- **社交回调 CSRF**：客户端直接转发 provider 的 `code`/`state`，保护完全依赖后端会话状态；未核对 `SocialSignOnEndpoint` 的 state 校验。
- **`VITE_ALLOWED_REDIRECT_ORIGINS` 未在仓库中配置**：生产构建若控制台与 SSO 不同源，`redirect_uri` 会被拒绝（mgpt 在 `apps/mgpt/src/utils/sso.ts:10` 设置）；需确认部署配置。
- **（v1.1 已消除）环境变量风险**：两个 `vite.config.ts` 现已在生产构建时校验 `VITE_ALLOWED_REDIRECT_ORIGINS`（sso）与 `VITE_SSO_LOGIN_URL`（mgpt），缺失或格式错误直接构建失败；部署仍需提供正确取值。
- **`createSsoAuthenticationClient()` 未传选项**（`apps/sso/src/utils/client.ts:3`），`withCredentials` 为 false；同源请求仍会带 Cookie，但未来若改为跨源 API base URL，remember-me 与登出会静默失效。
- **审计日期语义不透明**：`audit-log/index.tsx:136-137` 发送 `'YYYY-MM-DD 00:00:00'` / `'YYYY-MM-DD 23:59:59'`，后端 `HistoryViews.HistoryQuery` 将其视为不透明字符串，无法确认比较是否含边界与时区正确。
- **后端权限模型**：`PermissionInterceptor`（`brainid-communal/.../PermissionInterceptor.java:32-52`）只校验认证与 `principal.isRoleAdministrators()`，无按资源校验；前端亦无权限门禁。两者一致，故未单列为发现，但意味着 `permission` 模块的资源权限并未真正约束控制台操作，需确认是否为预期设计。
- **`@ui-sdk/react` 的 Checkbox**：其原生 input 带 `aria-hidden="true"` 与 `tabindex="-1"`（`node_modules/@ui-sdk/core/dist/foundation/forms/toggle-control.js`），可能影响 `access`、`identity`、`data-policy` 中复选框的键盘可达性；属共享依赖范围，未深入验证。
- **翻译质量**：仅抽查了 `credentialsHint` 与 `users.batchAddDialog.description` 等少数文案；键值对等性已程序化验证，但未逐条审阅 1229 个键的措辞。
- **`apps/mgpt/dist`、`apps/sso/dist` 与 `node_modules/.vite` 含构建产物**：仅用于估算包体积，未审计其与 `src` 是否一致。

---

## 10. 附录：验证命令

```bash
cd brainid-web
npm run lint
npm run typecheck
npm test
npm run styles:check --workspace @brainid/share-ui
npx playwright test --list
```

结果见第 2 节。E2E 需先启动 `npm run mock:api` 与两个 dev server（`npm run dev:sso`、`npm run dev:mgpt`），并设置 `E2E_MGPT_BASE_URL`（控制台）与 `E2E_BASE_URL`（冒烟）后方可实际执行。
