# BrainID 前端建设方案

| 项目     | 内容                             |
| -------- | -------------------------------- |
| 文档版本 | v1.22                            |
| 状态     | 草案（Draft）                    |
| 日期     | 2026-12-03                       |
| 适用版本 | BrainID 0.1.x                    |
| 读者     | 前端、后端、测试、运维、架构评审 |

修订记录：

| 版本  | 日期       | 说明                                                                                                                                        |
| ----- | ---------- | ------------------------------------------------------------------------------------------------------------------------------------------- |
| v1.0  | 2026-12-03 | 初稿，框架选型为 Angular 22 + NG-ZORRO                                                                                                      |
| v1.1  | 2026-12-03 | UI 组件基座确定为 shadcn/ui，框架相应调整为 React 19 + Vite                                                                                 |
| v1.2  | 2026-12-03 | 新增动效分层约束：微交互用 tw-animate-css / Tailwind transition，编排级动画用 motion                                                        |
| v1.3  | 2026-12-03 | UI 包命名为 `share-ui`，npm 包名 `@brainid/share-ui`                                                                                        |
| v1.4  | 2026-12-03 | 样式源码改为 SCSS，构建链路为 Sass → postcss-import → Tailwind                                                                              |
| v1.5  | 2026-12-03 | 新增 Playwright E2E 骨架与 ECharts 图表基座                                                                                                 |
| v1.6  | 2026-12-03 | 搭建 apps/sso 与 apps/mgpt 最小可运行骨架                                                                                                   |
| v1.7  | 2026-12-03 | 实现 SSO 登录、验证码、MFA、信任票据、登出与错误页                                                                                          |
| v1.8  | 2026-12-03 | 新增统一扫码登录（企业微信/飞书/钉钉）与单二维码 UI                                                                                         |
| v1.9  | 2026-12-03 | 通知与提醒统一使用 share-ui 右上角 toast，移除内联横幅                                                                                      |
| v1.10 | 2026-12-03 | 通知改用 shadcn 官方 Sonner 组件与 API                                                                                                      |
| v1.11 | 2026-12-03 | 登录页改为左右分栏品牌布局，支持账号/扫码模式切换                                                                                           |
| v1.12 | 2026-12-03 | 登录页增加账密/邮箱/手机 tabs 与分步登录，新增手机验证码接口                                                                                |
| v1.13 | 2026-12-03 | 登录页改为顶部导航、左侧品牌区、右侧二维码+表单双栏卡片                                                                                     |
| v1.14 | 2026-12-03 | 二维码失败态改为遮罩+刷新；取消分步登录，改回单页表单                                                                                       |
| v1.15 | 2026-12-03 | 其他登录方式按钮跳转 provider 授权页，新增社交回调落地页                                                                                    |
| v1.16 | 2026-12-03 | 实现记住我：HttpOnly Cookie、自动登录接口、登出清理                                                                                         |
| v1.17 | 2026-12-03 | shadcn/ui 固定使用 preset b1Yobvg0G（ui-sdk、ui-sdk-nova、mist）                                                                            |
| v1.18 | 2026-12-04 | 现有 share-ui 组件按 preset 重新生成迁移（Button/Input/Label/Checkbox/Card/Tabs/Field/Skeleton/Separator），移除 Radix 依赖                 |
| v1.19 | 2026-12-04 | SSO 路由由 react-router 迁移到 TanStack Router（代码式路由树、字符串保真搜索参数）                                                          |
| v1.20 | 2026-12-04 | 登录页左侧改为安全/多租户/单点特性介绍；新增忘记密码：邮箱/短信 OTP 验证后重置，接口 `/sign/login/password/send                             | reset` |
| v1.21 | 2026-12-04 | 动效引擎改为 GSAP（移除 motion），新增顶部导航进度条；SSO 源码按 modules/routes/components 目录重构                                         |
| v1.22 | 2026-12-04 | 过渡动效重构：页面淡入+缩放（页头/页脚不动）、Tab 按方向水平滑入、二维码/遮罩渐显与缩放                                                     |
| v1.23 | 2026-12-04 | 搭建 mgpt 管理控制台骨架；管理台接入 SSO 统一登录（一次性 congress 票据换取 Bearer 令牌），移除本地登录表单                                 |
| v1.24 | 2026-12-04 | mgpt 控制台布局采用 shadcn sidebar-08 风格：inset 侧边栏、可折叠分组菜单、面包屑内容区与移动端 Sheet 导航                                   |
| v1.25 | 2026-12-04 | 修复 SSO 社交登录回跳丢失 redirect_uri/handoff 参数；调整「其他登录方式」文字与图标间距                                                     |
| v1.26 | 2026-12-04 | mgpt 侧边栏按「概览/控制/其他」分组重构：身份管控、权限管控、访问控制、配置信息、日志审计采用二级菜单                                       |
| v1.27 | 2026-12-04 | mgpt 会话改为 sessionStorage 持久化，刷新页面保持登录状态                                                                                   |
| v1.28 | 2026-12-04 | 开发 mgpt 仪表盘：接入 Dashboard 统计与报表接口，新增 Badge/Progress 组件与 ECharts 图表卡片                                                |
| v1.29 | 2026-12-04 | 组织列表与上级组织选择均改为树形展示，并补充组织列表、组织树及增删改 mock 接口                                                              |
| v1.30 | 2026-12-04 | 开发用户管理页面：用户列表、搜索筛选、分页、新建/编辑/删除、批量添加与批量启用/停用/删除及 mock 数据                                        |
| v1.31 | 2026-12-04 | 开发用户组页面：用户组列表、搜索筛选、分页、新建/编辑/删除及 mock 数据                                                                      |
| v1.32 | 2026-12-04 | 开发用户组成员页面：按用户组筛选成员、添加/移除成员及 mock 数据                                                                             |
| v1.33 | 2026-12-04 | 开发应用管理页面：应用列表、搜索筛选、分页、新建/编辑/删除及 mock 数据                                                                      |
| v1.34 | 2026-12-04 | 开发角色页面：角色列表、搜索筛选、分页、新建/编辑/删除、角色成员管理及 mock 数据                                                            |
| v1.35 | 2026-12-04 | 开发权限目录页面：按应用筛选权限资源、搜索/类型筛选、新建/编辑/删除及 mock 数据                                                             |
| v1.36 | 2026-12-04 | 开发数据策略页面：按应用/数据集筛选、分页、新建/编辑/删除、访问条件与列脱敏配置、JSON 行过滤、策略校验及 mock 数据                          |
| v1.37 | 2026-12-04 | 开发访问控制页面：按主体类型（全部/用户组/用户/组织）查看应用访问、组织下级继承、搜索分页、批量添加授权与移除，适配 legacy 信封及 mock 数据 |
| v1.38 | 2026-12-04 | 开发会话管理页面：在线会话列表、用户名搜索、登录方式筛选、分页、强制下线及 mock 数据                                                        |
| v1.39 | 2026-12-04 | 开发机构配置与存储配置页面：机构基础/联系/地址/品牌信息编辑、Logo 预览；对象存储 OSS/MinIO/S3 表单、连接测试与 mock 契约（后端接口待接入）  |
| v1.40 | 2026-12-04 | 开发同步器管理与连接器管理页面：同步器列表/筛选/分页、新建/编辑/删除、立即同步；连接器列表/筛选/分页、新建/编辑/删除与即时开户开关，及 mock 数据 |
| v1.41 | 2026-12-04 | 开发社交服务与 LDAP 配置页面：社交渠道列表/筛选/分页、凭据与登录页展示配置、扫码渠道开关；LDAP 产品/连接/映射/TLS 表单与连接测试，及 mock 数据 |
| v1.42 | 2026-12-04 | 开发邮箱配置、短信服务与密码策略页面：SMTP 服务器/发件账号表单；阿里云/腾讯云/网易云信/邮件多渠道参数与条件字段；密码长度/字符/复杂度/锁定与有效期策略，及 mock 数据 |
| v1.43 | 2026-12-04 | 开发登录/访问/同步器/连接器/系统日志页面：共用审计日志列表组件（关键词、日期范围、结果筛选、分页），系统日志 JSON 详情弹窗，及 mock 数据 |
| v1.44 | 2026-12-04 | 日志页日期筛选改为基础组件：通过 shadcn CLI 新增 calendar/popover，share-ui 新增 DateRangePicker 组合替换原生 input[type=date] |
| v1.45 | 2026-12-04 | 日期范围选择器中文适配：改用标题式月份 caption（去除换行错位），中文使用单字星期与纯数字日期格子 |
| v1.46 | 2026-12-04 | 登录页按 `LoginOptions` 能力渲染（手机/社交/扫码/MFA 提示）；新增登录成功页与 congress 跳转失败页；登出无条件请求后端并支持重试；回调在本地会话有效时跳过兑换 |
| v1.47 | 2026-12-04 | 管理端 token 过期自动刷新并重放请求，失败清理会话回 SSO 登录；移存储配置导航与路由（暂缓，待后端实现）；组织错误码 i18n；生产构建校验 `VITE_SSO_LOGIN_URL`/`VITE_ALLOWED_REDIRECT_ORIGINS` |
| v1.48 | 2026-12-04 | 明确登录能力字段的发布耦合：后端先行或同批发布，缺失字段时仅保留账号密码登录 |
| v1.49 | 2026-12-04 | 新增门户应用 `apps/portal`（4202）：SSO 无 `redirect_uri` 登录后经 congress 票据进入门户首页，移除登录成功页 |
| v1.50 | 2026-12-05 | 门户面向全员：congress 按 `PORTAL`/`MANAGEMENT` 受众隔离；门户与管理端互相换票免登；退出统一走 SSO 并回门户 |

---

## 1. 背景与目标

BrainID 目前已经具备完整的后端能力，但缺少用户界面：

- 交互登录只有 JSON 接口（`/sign/login/get`、`/sign/login/signin`、`/sign/login/mfa` 等），没有登录页
- 管理端只有 REST API（身份、应用、权限、角色、数据策略、审计、会话、配置等），没有管理控制台
- OAuth 授权确认、SAML POST Binding、form-based SSO、错误页已经由 FreeMarker 渲染
- 网关只路由 `/apis/brainid.tolim.cn/v1alpha1/**`
- 管理端明确只接受 `Authorization: Bearer`，不接受 Session Cookie

本方案的目标：

1. 建设 **BrainID SSO Portal**：登录、验证码、MFA、社交/扫码入口、机构品牌、登出、异常页
2. 建设 **BrainID Management Console**：应用、身份、组织、用户组、权限目录、角色、数据策略、访问、审计、会话、配置、定时任务
3. 保持协议页面服务端渲染，不把协议流程改造成 SPA
4. 建立可持续的前端工程体系：类型安全、契约生成、自动化测试、独立部署

**非目标：**

- 不重写 OAuth/SAML/CAS/JWT 协议页面
- 不把 Spring Cloud Gateway 改造成静态资源服务器
- 不为管理端引入 Cookie/Session 鉴权
- 不建设开发者门户

---

## 2. 总体架构

```text
                          ┌─────────────────────────────┐
                          │          Browser            │
                          └──────────────┬──────────────┘
                                         │
              ┌──────────────────────────┼──────────────────────────┐
              │                          │                          │
   sso.tolim.cn/                sso.tolim.cn/apis/**      mgpt.tolim.cn/
              │                          │                          │
   ┌──────────▼──────────┐    ┌──────────▼──────────┐    ┌──────────▼──────────┐
   │  brainid-sso-web    │    │  brainid-gateway    │    │  brainid-mgpt-web   │
   │  nginx 静态资源      │    │  API 路由 / CORS     │    │  nginx 静态资源      │
   └─────────────────────┘    └───────┬───────┬─────┘    └─────────────────────┘
                                       │       │
                              ┌────────▼──┐ ┌──▼────────┐
                              │brainid-   │ │brainid-   │
                              │oauth      │ │mgpt       │
                              └───────────┘ └───────────┘

   mgpt.tolim.cn/apis/** 同样指向 brainid-gateway
```

核心原则：

- **两个 SPA、两个部署单元**：SSO 与管理工作台安全边界不同、体积不同、发布节奏不同
- **一个代码仓库**：共享 UI、API 客户端、认证、国际化，避免重复实现
- **同源优先**：每个前端与其 API 路径同域，减少跨域和 Cookie 复杂度
- **网关只做 API**：静态资源由 nginx/CDN 托管
- **协议页面继续 FreeMarker**：SPA 只负责应用型界面

---

## 3. 技术选型

| 层次       | 选型                                                                                                                                                |
| ---------- | --------------------------------------------------------------------------------------------------------------------------------------------------- |
| 框架       | React 19 + Vite，函数组件 + Hooks                                                                                                                   |
| UI         | **shadcn/ui** 固定预设 `b1Yobvg0G`（`ui-sdk` 基座、`ui-sdk-nova`、`mist`），组件源码内置于 `packages/share-ui`                                      |
| 路由       | TanStack Router（代码式路由树，SSO 搜索参数按原始字符串解析与序列化）                                                                               |
| 状态       | TanStack Query 管理服务端状态，Zustand 管理轻量客户端状态                                                                                           |
| 样式       | SCSS（Sass）+ Tailwind CSS + CSS Variables Design Token                                                                                             |
| 动效       | **GSAP**（`gsap` + `@gsap/react` `useGSAP`）：路由/页面过渡、Tab 切换、状态渐显、进度动画；preset 控件的 hover/focus 微反馈保留 Tailwind transition |
| 图表       | ECharts 6，由 `@brainid/share-ui` 的 `EChart` 统一封装                                                                                              |
| 构建       | Vite                                                                                                                                                |
| 包管理     | npm workspaces（Node.js 24 自带 npm）                                                                                                               |
| 运行时     | Node.js 24 LTS                                                                                                                                      |
| 语言       | TypeScript strict                                                                                                                                   |
| 单测       | Vitest                                                                                                                                              |
| E2E        | Playwright（`e2e/`，`E2E_BASE_URL` 驱动）                                                                                                           |
| 规范       | ESLint + Prettier + Stylelint + Husky + lint-staged                                                                                                 |
| API 客户端 | OpenAPI Generator CLI（`typescript-axios`）                                                                                                         |

选择 React + shadcn/ui 的理由：

- 企业级中后台生态成熟：TanStack Router / Table / Query、React Hook Form + Zod 覆盖路由、列表、表单与校验
- shadcn/ui 以源码复制方式交付组件，不存在黑盒依赖，可完全控制样式、可访问性与升级节奏
- Tailwind CSS + CSS Variables 与多租户品牌、深色模式、运行时主题切换天然契合
- 全仓库统一一套组件基座，避免 Ant Design、MUI、Element Plus 等多套组件库并存

**UI 基座约束（强制）：**

- 所有前端界面必须基于 shadcn/ui 构建，**不得引入第二套 UI 组件库**（Ant Design、MUI、Chakra UI、Element Plus、NG-ZORRO、Bootstrap 等）
- shadcn/ui 初始化只允许使用 `npx shadcn@latest init --preset b1Yobvg0G --base ui-sdk --template vite`；预设 ID、`ui-sdk` 基座、`ui-sdk-nova` 样式、`mist` 配色、Raleway 字体与 `shadcn/tailwind.css` 均不可修改
- shadcn/ui 组件源码统一收敛到 `packages/share-ui`，通过 `components.json` 与 `shadcn` CLI 添加并提交源码，不安装为不可修改的 npm 依赖
- 主题使用 CSS Variables 定义 Design Token，业务代码只使用 Tailwind 语义化类名，不覆盖组件内部结构样式
- 图标统一使用 `lucide-react`；组件变体使用 CVA，类名合并使用 preset 的 `cn` 包（`lib/utils.ts` 保留 clsx + tailwind-merge 兼容导出）
- 交互原语使用 preset 生成的 `@ui-sdk/react` 组件，保留其键盘导航、焦点管理与 ARIA 语义
- 样式源码统一使用 SCSS（不使用 `.css`）；构建链路固定为 Sass → `postcss-import` → Tailwind（`@tailwindcss/postcss`），不使用 `@tailwindcss/vite` 直接处理 `.scss`
- `tw-animate-css` 通过 `@import url('tw-animate-css')` 交由 PostCSS 解析，避免 Sass 直接内联其 Tailwind 指令
- 过渡与编排动效统一使用 **GSAP**（`gsap` + `@gsap/react` `useGSAP`），禁止引入 `motion` 或其他动画库；时长与缓动从 CSS 变量经 `readMotionTokens()` 读取，缓动用 `CustomEase` 统一注册
- preset 组件的 hover/focus/disabled 等微反馈保留其自带 Tailwind `transition-*`（preset 不可修改）；Sonner 等第三方组件保留自身 CSS 动画
- 所有动画必须支持 `prefers-reduced-motion`（`prefersReducedMotion()` / `gsap.matchMedia()`），且只动画 `transform` / `opacity`；进度条用 `scaleX`
- 通知、提醒与临时错误统一使用 `@brainid/share-ui` 的 `toast`，固定在右上角；禁止使用内联横幅、警告条或块级错误框
- 每个应用根节点挂载一次 shadcn 官方 `Toaster`：`<Toaster position="top-right" richColors closeButton offset={16} />`；调用 `toast.success` / `toast.info` / `toast.warning` / `toast.error`，重复消息用稳定 `id` 覆盖，可恢复错误通过 `action` 提供重试
- `sonner` 不在 `ui-sdk-nova` 注册表中，`Toaster` 继续使用 shadcn 官方 Sonner 源码（`sonner.tsx`），这是 preset 迁移的唯一例外
- 该约束已固化为仓库规则 `.agents/rules/frontend-ui.md`

---

## 4. 仓库结构

```text
brainid-web/
├── package.json          # 根工作区，声明 apps/* 与 packages/*
├── package-lock.json
├── tsconfig.base.json
├── tsconfig.json         # Playwright 配置与 e2e 的类型检查
├── eslint.config.mjs
├── playwright.config.ts
├── .prettierrc
├── .nvmrc
├── apps/
│   ├── sso/
│   │   ├── src/
│   │   ├── public/
│   │   ├── vite.config.ts
│   │   └── Dockerfile
│   └── mgpt/
│       ├── src/
│       ├── public/
│       ├── vite.config.ts
│       └── Dockerfile
├── packages/
│   ├── share-ui/        # @brainid/share-ui，shadcn/ui 基座：组件、布局、表单、空状态、主题
│   │   ├── components.json
│   │   ├── src/
│   │   │   ├── components/ui/   # shadcn/ui 生成组件（源码提交）
│   │   │   ├── components/      # 共享组合组件：布局、表格、表单、空状态、错误页
│   │   │   ├── lib/utils.ts     # cn 等工具
│   │   │   └── styles/globals.scss
│   │   └── package.json
│   ├── api-client/      # OpenAPI 生成客户端
│   │   ├── .openapi_config.yaml
│   │   ├── openapitools.json
│   │   ├── scripts/
│   │   │   ├── normalize-openapi.mjs
│   │   │   ├── clean-generated.mjs
│   │   │   └── generate-entry.mjs
│   │   ├── entry/       # axios 实例、Bearer 拦截器、API 聚合入口
│   │   └── src/         # 生成产物：api/ 与 models/
│   ├── authentication/
│   │   ├── clients/     # SSO、管理工作台登录客户端
│   │   ├── core/        # 类型、token 存储、envelope
│   │   ├── http/        # Bearer axios 实例
│   │   └── security/    # PKCE、重定向校验
│   ├── i18n/
│   │   ├── src/         # 翻译、回退、插值、Intl 格式化、资源加载
│   │   └── test/
│   └── share-utils/
│       ├── src/         # 字符串、集合、格式化、异步、存储、校验
│       └── test/
├── e2e/
│   └── smoke.spec.ts
└── docs/
    ├── architecture.md
    ├── auth-flow.md
    └── deployment.md
```

约束：

- 根 `package.json` 使用 `workspaces` 声明 `apps/*` 与 `packages/*`
- 统一使用 npm，提交 `package-lock.json`，CI 使用 `npm ci` 安装
- `apps/*` 只放路由、页面、应用级配置
- `packages/*` 放可复用能力，不允许反向依赖 `apps/*`
- `packages/share-ui` 是唯一的 UI 组件来源，必须基于 shadcn/ui；`apps/*` 不得自带另一套组件库
- `packages/api-client` 只允许生成代码，业务封装放在各 app 的 `services/`
- 所有包使用 TypeScript Project References 或路径别名

---

## 5. 认证与安全设计

### 5.1 SSO Portal

使用的后端接口：

```text
GET  /apis/brainid.tolim.cn/v1alpha1/sign/login/get
POST /apis/brainid.tolim.cn/v1alpha1/sign/login/signin
POST /apis/brainid.tolim.cn/v1alpha1/sign/login/mfa
GET  /apis/brainid.tolim.cn/v1alpha1/sign/login/trust?ticket=...
GET  /apis/brainid.tolim.cn/v1alpha1/sign/logout
GET  /apis/brainid.tolim.cn/v1alpha1/sign/inst/get
POST /apis/brainid.tolim.cn/v1alpha1/sign/auth/token/refresh?refresh_token=...
```

流程：

1. 页面加载时调用 `/sign/login/get`，获取机构信息、验证码类型、登录 state
2. 用户提交账号密码/验证码后调用 `/sign/login/signin`
3. 如需二次验证，调用 `/sign/login/mfa`
4. 成功后保存 access token、refresh token、用户信息、权限列表
5. 调用 `/sign/inst/get` 或登录响应中的机构信息渲染品牌
6. 登出调用 `/sign/logout`，清理本地状态
7. 进入 OAuth 授权流程时，按后端返回的 `redirect_uri` 跳转

**登录表单：**

- 账密：账号 + 密码同页提交；邮箱登录依赖后端 `LOGIN_ATTRIBUTE_TYPE=3`（用户名/手机/邮箱）
- 手机：手机号 + 验证码 + “获取验证码”同页提交；验证码通过 `POST /sign/login/otp/mobile` 发送，接口按手机号 60 秒限流，要求登录 state 有效
- 手机验证码登录要求 `brainid.login.mfa=true` 且已配置短信服务商；否则后端返回未启用提示
- 二维码失效/异常时保留二维码画面，用遮罩覆盖并显示“刷新二维码”
- 记住我默认开启（`LOGIN_REMEMBER_ME=true`，有效期 `LOGIN_REMEMBER_ME_VALIDITY`，0 表示默认 7 天）；数据库需存在 `brainid_remember_me` 表
- MFA 流程在二次验证完成后才下发 remember-me，待验证阶段不写入

**其他登录方式（企业微信/飞书/钉钉）：**

- 点击卡片内的 provider 图标调用 `GET /sign/logon/oauth20/authorize/{provider}` 获取授权地址，浏览器跳转到 provider 授权页
- 授权完成后 provider 回跳 SPA `/passport/callback/{provider}`，页面调用后端 callback 接口换取 `AuthJwt` 并建立会话
- 浏览器社交登录的回调路径为 `/passport/callback/{provider}`；扫码登录的回调仍为 `/apis/brainid.tolim.cn/v1alpha1/sign/logon/oauth20/callback/{provider}`

**发布耦合（能力字段 fail-closed）：**

- 登录页把 `/sign/login/get` 返回的 `mfaEnabled`、`phoneLoginEnabled`、`qrEnabled`、`socialProviders` 视为 fail-closed：字段缺失即按该登录方式不可用处理。
- 后端必须先于前端发布，或与前端同批发布；最低后端版本为本分支构建出的版本。
- 若前端先连接到旧后端，登录页只保留账号密码登录，并在能力字段缺失时静默降级；不得把缺失字段解释为“已启用”。

**统一扫码登录：**

- 前端调用 `POST /sign/logon/qrcode` 获取 `ticket`、`pollToken`、`scanUrl`，仅把 `scanUrl` 生成二维码
- 手机扫码打开 `GET /sign/logon/qrcode/scan/{ticket}`，后端按 UA 路由：`wxwork` → `wecom`、`Lark/Feishu` → `feishu`、`DingTalk` → `dingtalk`，并 302 到对应 provider 授权
- 授权回调成功后手机跳转 `/login?qr=success`，桌面用 `ticket + pollToken` 轮询 `GET /sign/logon/qrcode/status`，一次性取回 `AuthJwt`
- `pollToken` 不下发到二维码，避免二维码被拍照后直接窃取登录结果
- 企业微信 provider key 为 `wecom`：`clientId` = corpId，`clientSecret` = corpSecret，`agentId` = agentId

**协议页认证的关键依赖：**

BrainID 后端已存在通过 `congress` Cookie 认证的逻辑，但当前登录接口没有写入该 Cookie。方案要求后端配合补齐：

- 登录成功时由服务端下发 `congress` Cookie
- 属性：`HttpOnly`、`Secure`、`SameSite=Lax`、`Path=/`
- 域名：按部署域名配置，避免跨站泄露
- 登出时清除

这样浏览器直接跳转协议端点时才能携带 SSO 会话。

### 5.2 Management Console

管理台不维护本地登录表单，统一跳转 SSO Portal：

```text
GET  {sso}/login?redirect_uri={mgpt}/login/callback&handoff=congress
POST /apis/brainid.tolim.cn/v1alpha1/sign/login/congress   # SSO 登录后签发一次性票据
POST /apis/brainid.tolim.cn/v1alpha1/login/congress        # mgpt 兑换管理端 AuthJwt
POST /apis/brainid.tolim.cn/v1alpha1/logout
GET  /apis/brainid.tolim.cn/v1alpha1/access/session/fetch
POST /apis/brainid.tolim.cn/v1alpha1/access/session/terminate
```

流程：

1. 未登录访问 mgpt 时，浏览器跳转 SSO Portal 登录页，并携带 `redirect_uri` 与 `handoff=congress`
2. SSO 登录（含 MFA/扫码等）成功后，前端调用 `POST /sign/login/congress` 获取一次性票据，追加到回调地址
3. mgpt 回调页调用 `POST /login/congress` 兑换 AuthJwt，写入内存会话并进入控制台
4. congress 票据一次有效、3 分钟过期；SSO 与 mgpt 需共享 Redis 持久化会话

约束：

- 所有管理请求必须带 `Authorization: Bearer <access_token>`
- 不使用 Cookie/Session 鉴权
- 401 统一跳转 SSO 登录并清理状态
- 403 展示无权限页，不静默失败
- 管理台不展示本地登录表单，登录入口统一由 SSO Portal 提供

### 5.3 Token 策略

| 项            | 方案                                                                                                                                                                                           |
| ------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| access token  | 保存在内存，不写 `localStorage`                                                                                                                                                                |
| refresh token | 优先存放于 `HttpOnly + Secure + SameSite` Cookie，由同源 BFF 或网关代理刷新                                                                                                                    |
| 记住我        | 登录成功且未处于 MFA 待验证时下发 `BRAINID_REMEMBER_ME` HttpOnly Cookie（`Secure`、`SameSite=Lax`、默认 7 天）；`/sign/login/remember` 自动登录，登出清除 Cookie 与 `brainid_remember_me` 记录 |
| 刷新          | 单飞（single-flight），并发 401 只触发一次刷新                                                                                                                                                 |
| 轮换          | 使用后端已有的 refresh token 轮换与重用检测                                                                                                                                                    |
| 登出          | 调用后端登出、清除内存与 Cookie、清理路由状态                                                                                                                                                  |
| URL 安全      | 禁止把 token 放入 URL；`redirect_uri` 必须白名单校验                                                                                                                                           |
| 公共客户端    | OAuth 使用 Authorization Code + PKCE                                                                                                                                                           |

如果第一阶段不引入 BFF，可临时把 refresh token 放入 `sessionStorage`，但必须在 1.0 前收敛到 HttpOnly Cookie 方案。

### 5.4 安全基线

- 生产环境使用同源部署，CORS 只保留必要来源
- 配置 CSP、HSTS、`X-Content-Type-Options`、`Referrer-Policy`、`X-Frame-Options`
- 管理端禁止被 iframe 嵌入
- 所有外部跳转校验协议与域名；`redirect_uri` 仅允许同源或 `VITE_ALLOWED_REDIRECT_ORIGINS` 白名单
- 错误信息不泄露堆栈和内部路径
- 依赖漏洞扫描进入 CI

---

## 6. API 契约与客户端生成

BrainID 已有可生成、可校验的 OpenAPI 文档：

```text
api-docs/openapi/v3_0/apis_api_v1alpha1.json
```

前端使用 OpenAPI Generator CLI（`typescript-axios`）生成客户端，生成结果提交到仓库，业务层只写领域封装，不手写 DTO 和 URL。

### 6.1 生成流水线

`packages/api-client` 的 `npm run gen` 依次执行：

1. **normalize-openapi.mjs**
   - 将中文 tag 映射为稳定的英文 API 类名，例如 `用户` → `Users`、`OAuth 2.0 认证` → `AuthzOauth20`
   - 合并 path 级与 operation 级参数，去重
   - 为路径中的 `{param}` 补齐缺失的 path 参数
   - 将 `oneOf: [$ref, $ref]` 的请求体简化为单一 `$ref`
2. **openapi-generator-cli**
   - 生成器：`typescript-axios`
   - 配置：`.openapi_config.yaml`（`supportsES6`、`useSingleRequestParameter`、`withSeparateModelsAndApi`）
   - 类型映射：`set=Array`
   - 输出：`src/api/` 与 `src/models/`
3. **clean-generated.mjs**
   - 将生成的 `Set<...>` 统一替换为 `Array<...>`
   - 清理行尾空白与多余空行
4. **generate-entry.mjs**
   - 扫描 `src/api` 中导出的 API 类
   - 生成 `entry/api-client.ts`：axios 实例、Bearer 拦截器、参数序列化、全部 API 类聚合
   - 导出 `createBrainIdAxiosInstance`、`createApiClient`、`apiClient`、`axiosInstance`

### 6.2 命令

```bash
npm run openapi:generate   # 重新生成 src/ 与 entry/api-client.ts
npm run build:api-client   # 编译到 dist/
npm run typecheck          # 类型检查
```

### 6.3 CI 约束

1. 先执行 `./gradlew :api-docs:validateOpenApiDocs`
2. 再执行 `npm run openapi:generate`
3. 对 `packages/api-client/src` 与 `packages/api-client/entry` 执行 `git diff --exit-code`
4. 生成结果与提交内容不一致时 CI 失败
5. 生成代码禁止手工修改；需要调整时修改 normalize/clean/entry 脚本或后端 OpenAPI

### 6.4 错误处理

- 网关返回 RFC 7807 Problem Details
- 前端统一映射为 `{ status, code, title, detail, correlationId }`
- 页面根据 `code` 展示可操作提示
- 保留 `X-Correlation-Id`，便于前后端联合排查

---

## 7. 功能范围

### 7.1 SSO Portal

| 页面           | 说明                                                                           |
| -------------- | ------------------------------------------------------------------------------ |
| `/login`       | 账密/邮箱/手机 tabs、单页表单、验证码/短信码、扫码遮罩刷新、机构品牌、语言切换 |
| `/login/mfa`   | 二次验证                                                                       |
| `/login/trust` | CAS/信任票据登录落地                                                           |
| `/logout`      | 登出确认与跳转                                                                 |
| `/error`       | 400/401/403/404/500/503                                                        |
| `/consent`     | 如后端确认页需要 SPA 承载，则只做审批交互；否则保留 FreeMarker                 |

### 7.2 Management Console

按后端包结构映射：

| 模块         | 后端对应                                             |
| ------------ | ---------------------------------------------------- |
| Dashboard    | `mgpt/dashboard`                                     |
| 身份管理     | `mgpt/identity`                                      |
| 组织         | `mgpt/organization`                                  |
| 用户组       | `mgpt/group`                                         |
| 应用         | `mgpt/application`                                   |
| 应用协议详情 | OAuth2/OIDC、SAML、CAS、JWT、Token-based、Form-based |
| 权限目录     | `mgpt/permission`、manifest 同步状态                 |
| 角色与成员   | `mgpt/permission`                                    |
| 数据策略     | `mgpt/permission/data`                               |
| 访问与会话   | `mgpt/access`、`mgpt/session`                        |
| 审计         | `mgpt/history`                                       |
| 配置         | `mgpt/config`                                        |
| 同步         | `mgpt/synchronization`                               |
| 文件         | `mgpt/file`                                          |
| 定时任务     | `mgpt/schedule`                                      |

> 存储配置（`/settings/storage`）：**暂缓，待后端实现**。导航入口、路由、页面与服务代码均已
> 移除（`apps/mgpt/src/modules/storage`、`apps/mgpt/src/services/storage-config.ts`），i18n
> 文案键保留；待后端提供对象存储接口后从版本历史恢复并重新接入。

页面通用能力：

- 列表：分页、排序、筛选、列配置、导出
- 表单：新增/编辑抽屉或模态框、校验、脏数据提示
- 详情：只读信息、关联对象、操作日志
- 权限：路由守卫 + 按钮级权限
- 国际化：中文、英文
- 图表：ECharts，主题与 shadcn token 同步，支持暗色与 reduced motion
- 空状态、加载态、错误态、重试

---

## 8. 部署方案

### 8.1 域名与路径

```text
sso.tolim.cn/            → brainid-sso-web
sso.tolim.cn/apis/**     → brainid-gateway → brainid-sso

mgpt.tolim.cn/           → brainid-mgpt-web
mgpt.tolim.cn/apis/**    → brainid-gateway → brainid-mgpt
```

可选单入口方案：

```text
brainid.tolim.cn/sso/    → brainid-sso-web
brainid.tolim.cn/mgpt/   → brainid-mgpt-web
brainid.tolim.cn/apis/** → brainid-gateway
```

开发环境：`apps/sso` 的 Vite 将 `/apis` 代理到 `http://localhost:9000`（可用 `VITE_API_PROXY_TARGET` 覆盖），与网关 CORS 中的 `http://localhost:4200` 对齐。`apps/mgpt` 通过 `VITE_SSO_LOGIN_URL` 指向 SSO 登录页（开发默认 `http://localhost:4200/login`）；SSO 通过 `VITE_ALLOWED_REDIRECT_ORIGINS` 放行 mgpt 的回调来源。生产构建要求这两项显式配置（后者必须包含 mgpt 回调 origin），缺失或格式错误时 Vite 构建直接失败。

两种方案都要求：

- SPA 的 `baseHref` 与部署路径一致
- 静态资源使用内容哈希，长期缓存
- `index.html` 不缓存
- 未知前端路由回退到对应 `index.html`
- `/apis/**` 不参与 SPA 回退

### 8.2 构建产物

```text
dist/sso/browser/
dist/mgpt/browser/
```

### 8.3 容器化

每个 app 一个多阶段 Dockerfile：

```text
node:24 → npm ci → npm run build → nginx:alpine
```

要求：

- 使用非 root 用户运行
- 只复制 `dist/*/browser` 和 nginx 配置
- 提供 `/healthz`
- 镜像标签与后端版本对齐

---

## 9. CI/CD 与质量门禁

流水线阶段：

1. `npm ci`
2. `./gradlew :api-docs:validateOpenApiDocs`
3. `npm run openapi:generate`
4. `git diff --exit-code -- packages/api-client/src packages/api-client/entry`
5. `npm run lint`
6. `npm run typecheck`
7. `npm test`
8. `npm run build`
9. Playwright E2E（可选，按需触发）
10. Docker build / push

质量门禁：

- `package-lock.json` 必须提交，禁止使用 `npm install --no-save` 绕过锁文件
- TypeScript strict，禁止隐式 `any`
- 单元测试覆盖率不低于约定阈值
- 初始包体积预算：warning 4MB / error 6MB
- 单组件样式预算：warning 6KB / error 10KB
- 生成代码必须与 OpenAPI 文档一致，`src/` 与 `entry/api-client.ts` 禁止手工修改
- 除 shadcn/ui 外不得出现第二套 UI 组件库依赖；新增 UI 必须基于 `packages/share-ui` 扩展
- `packages/share-ui` 样式通过 `npm run styles:check --workspace @brainid/share-ui`，覆盖 Sass → PostCSS → Tailwind 全链路
- 依赖审计无高危漏洞

---

## 10. 测试策略

| 层次     | 工具                     | 范围                                                      |
| -------- | ------------------------ | --------------------------------------------------------- |
| 单元测试 | Vitest                   | 服务、守卫、拦截器、工具函数、组件逻辑                    |
| 契约测试 | OpenAPI 校验             | 请求/响应结构与文档一致                                   |
| 组件测试 | Vitest + Testing Library | 表单、列表、权限指令                                      |
| E2E      | Playwright               | 登录、MFA、刷新、登出、授权码 + PKCE、管理 CRUD、权限拒绝 |
| 安全测试 | 手工 + 自动化            | XSS、CSRF、开放重定向、CSP、Cookie 属性                   |

E2E 骨架：`playwright.config.ts` 与 `e2e/` 已完成；SSO 用例设置 `E2E_BASE_URL`，mgpt 用例设置 `E2E_MGPT_BASE_URL` 后运行 `npm run test:e2e`，应用落地前用 `npm run test:e2e:list` 校验配置。

关键 E2E 场景：

1. 密码 + 验证码登录成功
2. 错误密码提示
3. MFA 流程
4. access token 过期后自动刷新
5. refresh token 重用被拒绝
6. 管理端无权限访问返回 403 页面
7. OAuth 授权码 + PKCE 完整闭环
8. 登出后受保护页面不可访问

---

## 11. 实施计划

按 2 名前端 + 1 名后端配合估算。

### 阶段 0：准备（1 周）

- 确定框架与仓库结构（React 19 + Vite）
- 初始化 npm workspaces
- 初始化 shadcn/ui 基座：`packages/share-ui`、`components.json`、Tailwind CSS、`cn` 工具
- 配置 Lint、TypeScript、Vitest、Playwright
- 搭建 CI 骨架
- 确定设计 Token、主题、国际化方案

**交付：** 可运行的空壳工程、CI 通过。

### 阶段 1：认证闭环（2–3 周）

- 生成 API 客户端
- 实现 token 存储、刷新、拦截器、路由守卫
- 实现 SSO 登录页、验证码、MFA、登出
- 实现管理端登录页
- 后端配合补齐 `congress` Cookie 下发
- 完成登录相关 E2E

**交付：** 可以通过浏览器完成 SSO 登录与管理端登录。

### 阶段 2：管理台核心（3–4 周）

- Dashboard
- 用户、组织、用户组
- 应用列表与详情
- 权限目录、角色、角色成员
- 通用列表、表单、详情组件

**交付：** 管理台覆盖核心 IAM 配置能力。

### 阶段 3：策略与运维（2–3 周）

- 数据策略（行过滤、列脱敏）
- 访问与会话管理
- 审计与登录历史
- 机构配置、密码策略、邮件/短信、社交登录
- 同步任务与定时任务
- 国际化与主题完善

**交付：** 管理台功能完整。

### 阶段 4：加固与发布（1–2 周）

- E2E 全量回归
- 性能与包体积优化
- 安全头、CSP、Cookie 属性检查
- Docker 镜像与部署清单
- 发布文档与回滚方案

**交付：** 可发布的 SSO 与管理台镜像。

---

## 12. 验收标准

- 用户可以通过浏览器完成登录、MFA、登出全流程
- 管理端所有请求使用 Bearer，不依赖 Cookie/Session
- access token 不落 `localStorage`，refresh token 使用安全存储
- OAuth Authorization Code + PKCE 端到端通过
- 管理台覆盖身份、应用、权限、角色、数据策略、审计、会话、配置
- 协议页面保持 FreeMarker，不因前端改造而改变协议行为
- OpenAPI 生成客户端与文档一致，CI 无 diff
- E2E 覆盖关键路径并稳定通过
- 生产部署同源、CORS 收敛、CSP 生效
- 首屏与路由懒加载满足体积预算
- 所有界面组件基于 shadcn/ui 基座，未引入第二套 UI 组件库

---

## 13. 风险与对策

| 风险                                      | 对策                                                                                                                                                              |
| ----------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 后端接口在 alpha 阶段变动                 | 以 OpenAPI 为准，生成客户端 + CI diff；接口变更必须同步文档                                                                                                       |
| SSO Cookie 未下发导致协议跳转失败         | 阶段 1 优先补齐服务端 Cookie 下发，并纳入 E2E                                                                                                                     |
| Token 存 `localStorage` 带来 XSS 风险     | access token 内存化，refresh token HttpOnly Cookie；必要时引入轻量 BFF                                                                                            |
| 两个前端重复建设                          | 共享 `ui`、`api-client`、`authentication`、`i18n` 包，代码评审约束                                                                                                |
| 协议页被误改造成 SPA                      | 明确非目标；协议页只做样式与文案调整                                                                                                                              |
| 多租户品牌差异                            | 机构信息由 `/sign/inst/get` 或登录响应驱动，主题运行时切换                                                                                                        |
| shadcn/ui 组件源码定制后难以升级          | 组件统一收敛在 `packages/share-ui`，升级前集中同步并回归；定制差异记录在包内                                                                                      |
| 随意引入第二套组件库导致风格割裂          | `.agents/rules/frontend-ui.md` 强制约束，CI 依赖检查 + 代码评审拦截                                                                                               |
| Tailwind v4 官方不支持 Sass/Less 预处理器 | 固定 Sass → postcss-import → Tailwind 顺序，`styles:check` 纳入 CI；不使用 `@tailwindcss/vite` 直接处理 SCSS                                                      |
| ECharts 不解析 oklch 颜色                 | `@brainid/share-ui` 在注入 ECharts 主题前将 `--chart-*` 等 token 转成 rgb/rgba，并提供单元测试                                                                    |
| 社交 OAuth state 缓存在进程内 Caffeine    | 单实例部署；多实例前迁移到 Redis，扫码会话本身已使用 Redis/MomentaryService                                                                                       |
| 各 provider 未登记回调地址                | 在企业微信/飞书/钉钉应用后台登记 `/passport/callback/{provider}`（浏览器授权）与 `/apis/brainid.tolim.cn/v1alpha1/sign/logon/oauth20/callback/{provider}`（扫码） |
| 国际化遗漏                                | 资源 key 校验、缺失 key 构建失败                                                                                                                                  |
| 发布耦合                                  | 两个 app 独立镜像、独立发布，共享版本号策略                                                                                                                       |

---

## 14. 交付物

- `brainid-web` 仓库与 npm workspaces
- 两个可构建、可部署的 SPA
- 共享 UI、认证、国际化、API 客户端包
- OpenAPI 生成脚本与 CI diff 检查
- Dockerfile、nginx 配置、部署说明
- E2E 测试套件
- 架构、认证流程、部署三份文档
- 与后端版本对齐的发布清单

---

## 15. 决策记录与待确认事项

### 15.1 已决策

1. **UI 组件基座必须使用 shadcn/ui**：框架相应确定为 React 19 + Vite，组件源码内置于 `packages/share-ui`，不得引入第二套组件库（2026-12-03）
2. **图表库使用 ECharts 6**：由 `@brainid/share-ui` 的 `EChart` 统一封装主题、暗色与 reduced motion（2026-12-03）
3. **E2E 使用 Playwright**：`e2e/` 骨架已建立，通过 `E2E_BASE_URL` 指向待测应用（2026-12-03）
4. **应用骨架**：`apps/sso`（4200）与 `apps/mgpt`（4201）已建立最小 Vite + React + share-ui 壳（2026-12-03）
5. **mgpt 控制台骨架**：TanStack Router 代码式路由树、分组侧边栏、移动端导航、中英双语与 15 个管理模块占位页（2026-12-04）
6. **管理台统一登录**：mgpt 不再提供本地登录表单，跳转 SSO Portal；SSO 登录成功后通过一次性 congress 票据回调 mgpt 兑换管理端 Bearer 令牌（2026-12-04）
7. **SSO 登录闭环**：登录、验证码、MFA、信任票据、登出、错误页已实现，支持中英文与机构品牌（2026-12-03）
8. **统一扫码登录**：SSO 登录页展示单个二维码，按扫码 App（企业微信/飞书/钉钉）路由到对应 provider（2026-12-03）

### 15.2 待确认（阶段 0 结束前）

1. 前端代码放置方式：独立仓库 `brainid-web`，还是作为当前仓库的子目录
2. 域名方案：`sso.tolim.cn` + `mgpt.tolim.cn` 双域名，还是单域名路径分流
3. refresh token 存储：第一阶段是否引入 BFF，还是临时使用 `sessionStorage`
4. 管理端 MFA：是否在首版开放，或等后端能力就绪
5. OAuth 授权确认页：保留 FreeMarker，还是改为 SPA 审批路由
6. 设计资源：品牌色、Logo、字体、深色模式是否首版支持
