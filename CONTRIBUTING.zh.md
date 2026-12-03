# 参与贡献 BrainID

感谢你为 BrainID 贡献代码。BrainID 是身份与授权平台：安全性、正确性与可预测行为比功能数量更
重要。

## 开始之前

- 修改代码前先阅读 [`AGENTS.md`](AGENTS.md) 与 [`.agents/rules/`](.agents/rules/) 下的规则。
  Java、数据库、加密、Web、API 路由、错误处理、测试与注释规则都是强制要求。
- 非简单改动请先开 Issue，确认方案与范围。
- 创建新抽象前先搜索仓库中是否已有实现，优先复用或扩展。
- 保持产品边界：应用只声明权限目录；角色、角色成员与数据策略只在 BrainID 管理后台配置。禁止
  引入应用自定义角色、本地登录表单或其他登录流程。
- 禁止提交凭据、私钥、生产 keystore 或生产数据。测试 keystore 是唯一例外，且只能包含测试
  材料。

## 分支

- `main` 是唯一的长期分支与发布分支。
- 从最新的 `origin/main` 创建短生命周期分支：`<type>/<name>`，例如 `feat/manifest-retry` 或
  `fix/session-cookie`。
- 一个分支只负责一个任务；提交 Pull Request 前先 rebase 到 `origin/main`。
- 禁止直接推送 `main`，禁止改写共享历史。

## 提交

- 使用单行 Conventional Commits：`<type>: <subject>`；破坏性变更使用
  `<type>!: <subject>`。
- 类型使用 `feat`、`fix`、`refactor`、`docs`、`test`、`build`、`ci`、`perf`、`style` 或
  `chore`。
- subject 使用小写英文、祈使语气，不超过 72 个字符，结尾不加句号，也不加 scope。
- 一个提交只做一件事。不要添加 body、变更列表或额外 trailer。
- 行为变更必须同时新增或更新测试。禁止为了让改动通过而禁用测试。

示例：

```text
feat: add manifest sync retry controls
fix: keep the session cookie on gateway redirects
refactor: consolidate data policy evaluation
docs: add the bilingual readme
```

## 代码规范

- 使用 Java 25、Gradle Wrapper 9.9.3 与 Spring Boot 4.2；禁止引入第二套构建工具。
- Java 包名必须位于 `cn.tolim.brainid` 下。按功能组织包，禁止创建根级 `controller`、
  `service` 或 `repository` 包。
- 使用构造器注入、`jakarta.*` API，以及 record 表示不可变请求、响应与值对象。未经明确决策，
  禁止引入 Lombok、MapStruct 或其他代码生成库。
- 禁止把持久化实体作为 HTTP 请求或响应类型。
- 保持依赖方向：`brainid-communal-*` 是共享库；`brainid-oauth` 与 `brainid-mgpt` 是可部署
  应用；`brainid-gateway` 只负责路由。共享模块不得依赖应用模块。
- 平台 SDK 面向外部应用，目标 Java 17。禁止把 `brainid-platform` 模块的 release 级别提高到 25。
- `brainid-platform-sdk-sso` 依赖 `-core`；`-spring` 聚合 `-core`、`-sso` 与 `-manifest`。
  `brainid-mgpt` 仅因解析 manifest 依赖 `-manifest`。
- PostgreSQL 是唯一的关系数据库。表和列使用小写下划线命名，表前缀为 `brainid_`，Redis key
  前缀为 `brainid:`。数据库结构由外部初始化，本仓库不再内置迁移脚本。
- 所有 API 路由必须以 `/apis/brainid.tolim.cn/v1alpha1` 开头。成功响应不要包一层 `data`；
  失败响应统一交给全局错误处理器。
- Controller 保持轻薄：绑定、校验、调用一个应用服务并映射结果。禁止在 Controller 中做业务分支、
  调用仓储、开启事务或引用持久化类型。
- 遵循 [`.agents/rules/defensive-programming.md`](.agents/rules/defensive-programming.md)：只在
  边界校验，失败要显式暴露，不要添加臆测性的防御代码。
- 不要格式化或重命名无关代码。

## 测试与检查

提交 Pull Request 前运行：

```bash
./gradlew test
./gradlew clean build
./gradlew :api-docs:validateOpenApiDocs
git diff --check
```

OpenAPI 文档虽然由任务生成，但会作为客户端输入提交到仓库。修改 Controller、请求类型或响应类型
后，运行 `./gradlew :api-docs:generateOpenApiDocs`，并提交重新生成的
`api-docs/openapi/v3_0/apis_api_v1alpha1.json`。

数据库集成测试带有 `database` 标签，默认跳过。可通过 Docker（Testcontainers）或测试数据库
地址启用：

```bash
./gradlew test -Pdb=true
BRAINID_TEST_DATABASE_URL=... ./gradlew test -Pdb=true
```

任何行为变更都必须补测试。Bug 修复必须包含能复现失败的回归测试。遵循
[`.agents/rules/testing.md`](.agents/rules/testing.md)：

- 测试包与生产包保持一致，类名使用 `<ClassUnderTest>Test`；
- 使用 JUnit Jupiter 与 AssertJ；只有无法用简单 fake 替代协作者时才使用 Mockito；
- 测试必须确定、独立：不访问真实网络、不依赖系统时钟、不使用 `Thread.sleep`；
- 生产数据库语义重要时使用 Testcontainers，禁止用 H2 替代 PostgreSQL 语义；
- 安全与失败路径修复必须包含回归测试。

## Pull Request

- Pull Request 保持小而聚焦，一个 PR 解决一个问题。
- 说明改了什么、影响哪些模块、如何验证，以及是否存在迁移或人工步骤。
- 标题与描述使用英文。
- 只有评审通过且所有意见处理完毕才能合并。合并前 rebase 到 `main`，保持历史线性。
- 不要包含生成文件、构建产物、编辑器文件或无关重构。
  `api-docs/openapi/v3_0/apis_api_v1alpha1.json` 是有意保留的例外：它由任务生成，但为客户端
  使用而提交。

## 安全

请勿在公开 Issue 中披露安全漏洞。请使用
<https://github.com/tolimsuite/BrainID/security/advisories/new> 的私密安全公告，或私下联系
TOLIM Technologies Pte. Ltd.，并提供复现步骤与受影响版本。

## 许可证

提交贡献即表示你同意该贡献按仓库的
[GNU 通用公共许可证第 3 版](LICENSE) 授权，并确认你有权以该许可证提交它。

Copyright (C) 2026 TOLIM Technologies Pte. Ltd.
