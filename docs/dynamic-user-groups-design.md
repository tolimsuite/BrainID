# 动态用户组设计（实现基线）

范围来自 `docs/dynamic-user-groups-checklist.md`。本文件是本次并行开发的共同契约；实现时若必须调整契约，先更新本文件并通知相关同事。

## 一、数据模型

新增迁移 `migrations/db/1.6.0-changelog.xml`，并在 `migrations/db/brainid-changelog-master.xml` 与 `crates/brainid-core/src/migrations.rs` 的 `MIGRATION_FILES` 中登记。

`brainid_user_group` 新增列：

- `group_type VARCHAR(16) NOT NULL DEFAULT 'static'`：值为 `static` 或 `dynamic`。
- `filter_rule TEXT NULL`：动态组规则 JSON（见下）。静态组为 NULL。
- `is_enabled BOOLEAN NOT NULL DEFAULT TRUE`：是否启用。只允许动态组停用/启用。
- `last_refresh_time TIMESTAMP NULL`：最近一次成员计算完成的时间。

动态组成员仍写入 `brainid_user_group_member`（`is_deleted = FALSE` 的现行成员），因此认证策略、应用访问策略、用户中心等现有按用户组判断的地方自动生效。动态组成员只能由规则引擎写入，手工 add_member / remove_member 接口对动态组返回校验错误。

语义：
- 新建动态组、修改规则、手动刷新、重新启用：立即重算该组成员。
- 停用动态组：把它 `is_enabled` 置 FALSE，并清空它的有效成员关系。再次启用时重算。静态组不提供停用/启用。
- 删除动态组：允许（不再因为“组内有人”被拒绝），删除时一并清理成员。静态组保持原行为。
- 删除用户、用户被身份源同步删除后，不应再出现在动态组成员里。
- 停用用户的账号仍可被属性规则命中（例如规则仅按部门）；需要排除时在规则里加 `status` 条件。被逻辑删除的用户永远不参与匹配。
- 所有时间判断使用服务器当前时间；带时区的时间比较用 UTC，日期按东八区自然日处理。前端显示用现有格式。

## 二、规则 JSON

```json
{
  "match": "all",
  "conditions": [
    { "field": "status", "operator": "in", "value": ["enabled"] },
    { "field": "organization", "operator": "in_subtree", "value": ["org-id-1"] },
    {
      "match": "any",
      "conditions": [
        { "field": "emailVerified", "operator": "eq", "value": true },
        { "field": "lastAuthTime", "operator": "within_days", "value": 30 }
      ]
    }
  ]
}
```

节点是递归的：分组节点为 `{ match: "all" | "any", conditions: [节点...] }`；条件节点为 `{ field, operator, value? }`。`value` 对 `is_empty` / `is_not_empty` 可省略。

字段与可用运算符：

| field | 含义 | 类型 | 运算符 |
| --- | --- | --- | --- |
| username | 用户名 | 文本 | 文本通用运算符 |
| fullName | 姓名 | 文本 | 文本通用运算符 |
| nickName | 昵称 | 文本 | 文本通用运算符 |
| email | 邮箱 | 文本 | 文本通用运算符 |
| phone | 手机号 | 文本 | 文本通用运算符 |
| dataOrigin | 数据来源 | 文本 | 文本通用运算符 |
| identitySourceId | 身份源 ID | 文本 | 文本通用运算符 |
| identityBound | 是否已绑定第三方身份 | 布尔 | eq |
| status | 账号状态 | 枚举 | in / not_in，值为 enabled、disabled、locked、expired_locked、password_expired_locked |
| emailVerified | 邮箱已验证 | 布尔 | eq |
| phoneVerified | 手机已验证 | 布尔 | eq |
| authTotal | 登录次数 | 数字 | eq、gt、gte、lt、lte |
| createTime | 创建时间 | 日期时间 | after、before、within_days、not_within_days、is_empty、is_not_empty |
| lastAuthTime | 最近登录时间 | 日期时间 | 同上 |
| expireDate | 账号过期日期 | 日期 | 同上 |
| organization | 所属部门 | 部门 ID 数组 | in、not_in、in_subtree、not_in_subtree |

文本通用运算符：`eq`、`ne`、`contains`、`not_contains`、`starts_with`、`ends_with`、`is_empty`、`is_not_empty`。文本比较大小写不敏感（沿用数据库 citext 的语义）。

- `organization.in`：用户直接属于数组里某个部门；`in_subtree`：用户属于该部门或其任一子部门（用 `brainid_organization.path_` 的祖先链展开）。
- `within_days` / `not_within_days`：value 是 0 到 36500 的整数（`MAX_WITHIN_DAYS`），判断时间是否在「现在往前 N 天」之内（含边界）；空时间算不满足 within，满足 not_within。
- `after` / `before`：value 是 ISO 8601 日期或日期时间字符串。
- 否定运算符（ne、not_contains、not_in、not_in_subtree、not_within_days）对空值返回 true，即“不等于 X”包含没有值的情况。
- 校验：不能为空分组；最多 50 个条件、嵌套最多 5 层；字段、运算符和 value 类型必须匹配；文本 value 是字符串（去掉首尾空格后不能为空，纯空格算空）；部门数组不能为空。校验失败返回清晰可读的错误（i18n 文案由 mgt 层给出）。
- 首版不支持：嵌套用户组（按用户组筛选）、手动例外名单、自定义扩展字段 `expand_`。前两者属于清单中的可选项。

## 三、共享模块 `crates/brainid-core/src/user_group`

该模块已合并进 `brainid-core`，作为 `brainid_core::user_group` 暴露，不再单独维护 workspace crate；依赖统一由 `brainid-core` 提供（`serde`、`serde_json`、`sqlx`、`chrono`、`uuid`、`thiserror`、`tracing`）。

对外接口（T1 负责实现；T2 的 handler 直接按此调用）：

```rust
pub const GROUP_TYPE_STATIC: &str = "static";
pub const GROUP_TYPE_DYNAMIC: &str = "dynamic";
pub const MAX_WITHIN_DAYS: i64 = 36_500;

pub fn parse_rule(raw: &str) -> Result<GroupRule, DynamicGroupError>;
pub fn validate_rule(rule: &GroupRule) -> Result<(), DynamicGroupError>;

pub struct RulePreview { pub total: i64, pub users: Vec<PreviewUser> }
pub struct PreviewUser { pub id: String, pub username: Option<String>, pub full_name: Option<String>, pub email: Option<String>, pub phone: Option<String>, pub avatar: Option<String>, pub org_display_path: Option<String> }
pub struct RefreshResult { pub total: i64, pub added: i64, pub removed: i64, pub last_refresh_time: chrono::NaiveDateTime }

pub async fn preview_rule(pool: &sqlx::PgPool, rule: &GroupRule) -> Result<RulePreview, DynamicGroupError>;
pub async fn refresh_group(pool: &sqlx::PgPool, group_id: &str) -> Result<RefreshResult, DynamicGroupError>;
pub async fn refresh_group_in_transaction(conn: &mut sqlx::PgConnection, group_id: &str) -> Result<RefreshResult, DynamicGroupError>;
pub async fn refresh_all_dynamic_groups(pool: &sqlx::PgPool) -> Result<(), DynamicGroupError>;
```

- `DynamicGroupError` 至少包含：`Database(#[from] sqlx::Error)`、`InvalidRule(String)`、`NotFound(String)`、`NotDynamic(String)`、`Disabled(String)`；实现 `std::error::Error` 并可供 mgt 转成 `BrainIdException`。
- `refresh_group` 在一个事务内：锁住组行（`FOR UPDATE`）、读当前成员、逐个候选计算、增删差异、写 `last_refresh_time`。成员新增时处理已软删除的旧行（同一 group_id + user_id 只能有一行有效记录；唯一索引含 is_deleted）。删成员用软删除或硬删除均可，但必须保证之后能再次加入。
- `refresh_group` 对 disabled 动态组返回 `Disabled`（mgt 停用接口自己清成员）。
- `refresh_all_dynamic_groups` 遍历所有启用的动态组逐个刷新；单组失败要记录下来且不静默吞掉，向调用方返回错误（调用方决定 log）。
- `preview_rule` 返回命中总数与前 20 个样例（按用户 id 排序或 create_time 倒序皆可），样例带 org_display_path。
- 规则比较在 Rust 内完成；候选用一次 `SELECT` 读出用户，加一次组织成员 + path 查询。不要在每次条件循环里访问数据库。
- 单元测试：规则 JSON round-trip、校验错误、每个字段和运算符、AND/OR 嵌套、空值语义、部门子树（构造 UserCandidate 即可，不需要数据库）；DB 集成测试可留待验证阶段。

### 共享类型

`GroupRule`、`RuleMatch`、`RuleNode`、`RuleCondition` 放 `crates/brainid-core/src/user_group/src/rule.rs`。`serde` 使用 camelCase（`match` 字段是关键字，用 `r#match`）。前端会发送和接收同样的 JSON。

## 四、mgt 接口（`apps/brainid-mgt`）

模型与响应（JSON camelCase）：

`UserGroupListResult`（列表与 get 共用）增加字段：`groupType: "static"|"dynamic"`、`filterRule: object`（仅动态组）、`enabled: boolean`、`lastRefreshTime: date-time`、`memberCount: integer`。

`UserGroupCreateParam` 增加：`groupType`（缺省 static）、`filterRule`（groupType=dynamic 时必填）。`UserGroupUpdateParam` 只改基本信息，不接受改类型。

新增：
- `PUT /apis/brainid.tolim.cn/v1/user_group/update_rule`，body `{ id, filterRule }`，返回刷新结果。
- `POST /apis/brainid.tolim.cn/v1/user_group/preview_rule`，body `{ filterRule }`，返回 `{ total, users: [UserGroupMemberListResult...] }`（最多 20 个）。
- `POST /apis/brainid.tolim.cn/v1/user_group/refresh/{id}`，返回 `{ total, added, removed, lastRefreshTime }`。
- `PUT /apis/brainid.tolim.cn/v1/user_group/disable/{id}` 与 `PUT /apis/brainid.tolim.cn/v1/user_group/enable/{id}`，只允许动态组；返回 true（沿用现有 ok_response 格式）。

其它行为：
- `user_group/list` 支持 `groupType` 过滤，并返回上面的新字段；`memberCount` 用子查询算当前有效成员数。
- `user_group/get/{id}` 也返回新字段。
- 动态组的 add_member / remove_member 请求返回 400 校验错误，i18n 新 key（中文“动态用户组成员由规则自动生成，不能手动修改”，英文对应）。
- 动态组删除不检查成员数，删除时清理成员行。
- `user_group/create` 创建动态组时校验 filterRule 并立即 refresh；任何刷新失败不能留下半成品组（尽量放在同一事务里，或创建后失败时回滚删除）。
- 权限沿用现有 admin guard 和 CSRF / lock 中间件。新路由要检查 `csrf_policy.rs`、`lock_specs.rs` 是否需要登记；不需要就不动。
- 审计：给新路由补 `audit.rs` 的 SPECS。`update_rule` 用已有的 `EventType::UpdateUserDynamicGroupFilterRule`；`refresh` / enable / disable 用 `EventType::UpdateUserDynamicGroup`。创建/更新/删除动态组尽量使用已有的 `CreateUserDynamicGroup` / `UpdateUserDynamicGroup` / `DeleteUserDynamicGroup`（可以在 audit middleware 里按 body groupType 或按 id 查 group_type 选择 event_type；若成本高，先用现有 CreateUserGroup 系列，不阻塞其它工作）。
- 自动刷新：在 mgt 写操作成功后触发 `refresh_all_dynamic_groups`。推荐在路由中间件中：请求成功（2xx）且方法不是 GET、路径属于影响成员的数据（`/user`、`/organization`、`/user_group`、身份源同步）后调用；刷新失败时记录 tracing 错误，不改变已成功响应的状态。也可以在相关 handler 里调用。确保用户启停、改资料、删除、部门变动、身份源同步之后成员会更新。
- 由于身份源同步是异步的：在 mgt 的主循环里加一个轻量的定时刷新（例如每 60 秒，只用 tokio::time::interval），保证异步同步后的最终一致。注意不要与中间件同时重算同一组时发生死锁（`refresh_group` 用 `FOR UPDATE` 串行化）。

## 五、管理后台前端（`web/apps/mgt` 与 `web/packages/api-client`）

- 用户组列表：显示类型标签（静态 / 动态）、成员数、启用状态、上次刷新时间；按类型筛选；新建动态用户组入口。
- 新建动态组：基本信息 + 规则编辑器（字段、运算符、值，可加条件、可切换 all/any，支持一层或多层条件组）+ 预览匹配（人数 + 样例用户）+ 保存。
- 动态组详情：基本信息、只读成员列表（隐藏添加/移除或禁用按钮）、规则摘要、编辑规则（保存前可预览、保存后展示新增/移除人数）、立即刷新按钮、停用/启用（可选但尽量做）。
- 规则编辑：保存失败时在界面上展示接口错误；字段/运算符变化时重置 value。规则摘要用中文/英文翻译，不用拼硬编码中文。
- 新增文案全部走 `@brainid/site-i18n` 的 zh-CN 与 en-US 资源，两边都补。
- 在 `web/packages/api-client/src/models` 加/改对应模型与 `user-group-api.ts` 的方法：updateRule、previewRule、refresh、enable、disable；列表/详情结果加新字段。OpenAPI 文档由 T2 修改；T3 同步改 api client 并跑 `bun run --filter @brainid/api-client typecheck`。
- 依赖只用现有 antd 6 / ProComponents；不要加新库。
- 添加 frontend 测试（至少规则摘要或规则编辑组件；现有 `web/apps/mgt/test/user-group.test.tsx` 可参考），`bun run --filter @brainid/mgt test` 能过。

## 六、跨服务集成（auth / uc / open-api）

- 认证策略快照 `apps/brainid-auth/src/infra.rs` 的 user_group 查询直接从 member 表读取，动态成员物化后自动生效；需要确认停用动态组已清成员。
- `apps/brainid-auth/src/oidc_app.rs` 的 app access policy、`apps/brainid-uc/src/user.rs` 的 user_group_ids 同理。
- Open API 的 user 写操作（create/update/delete 等）成功后也要触发动态组刷新（调用共享 crate 的 `refresh_all_dynamic_groups`，或对受影响用户 refresh）。
- 认证策略的登录时判定不应读取过期快照：`load_policy_snapshot` 每次登录查询数据库，无需额外缓存。新增测试验证：动态组成员在认证策略命中、移除后不命中。

## 七、验证

- `cargo fmt --all --check`
- `cargo clippy --workspace --all-targets -- -D warnings`
- `cargo test --workspace`
- `bash scripts/verify-all.sh`（如本机 PostgreSQL + Redis 可用，需跑完）
- `cd web && bun run typecheck && bun run test`，`bun run build:api-client`，`cargo run --locked -p openapi-client-check`
- 本地测试可用 Docker 中已运行的 PostgreSQL（localhost:5432）、Redis、RabbitMQ；先看 `scripts/tests` 与 `.github/workflows/ci.yml` 的环境变量。

## 八、写作用域（防冲突）

- T1：`migrations/db/1.6.0-changelog.xml`、`migrations/db/brainid-changelog-master.xml`、`crates/brainid-core/src/migrations.rs`、`crates/brainid-core/src/user_group/**`、根 `Cargo.toml`、`Cargo.lock`，以及 mgt / open-api 的 `Cargo.toml` 新增依赖。
- T2：`apps/brainid-mgt/src/{handlers, models, services, handlers/db.rs, audit.rs, lock_specs.rs, csrf_policy.rs, main.rs}` 与 `crates/brainid-communal/src/entity/account.rs`、两套 i18n messages、`api-docs/openapi/v3_0/apis_api_0.1.12-ga.json`。
- T3：`web/apps/mgt/**`、`web/packages/api-client/**`。
- T4：`apps/brainid-auth/src/**`、`apps/brainid-uc/src/**`、`apps/brainid-open-api/**`、`crates/brainid-synchronizer/**`（只在必要处改）。
- 不重叠。若确实需要改他人文件，先发消息给 lead，由 lead 协调。

## 九、本轮明确不做（记录在案）

- 手动例外名单、嵌套用户组、expand_ 自定义字段。
- 动态组随用户登录实时重算（用物化成员 + 刷新）。
- 排队的异步计算任务、计算失败重试队列（定时重算兜底）。
- 规则修改历史版本、回滚。
- 导入导出规则、复制用户组。
- Open API 新增用户组管理接口（现有 Open API 没有用户组接口，本轮不新增）。

## 实际导出接口

### T1 `crates/brainid-core/src/user_group`（最终实现）

`src/lib.rs` 根导出（`rule` / `evaluation` / `service` / `error` 模块也公开）：

```rust
pub const GROUP_TYPE_STATIC: &str = "static";
pub const GROUP_TYPE_DYNAMIC: &str = "dynamic";
pub const MAX_WITHIN_DAYS: i64 = 36_500;

pub fn parse_rule(raw: &str) -> Result<GroupRule, DynamicGroupError>;
pub fn validate_rule(rule: &GroupRule) -> Result<(), DynamicGroupError>;
pub fn evaluate_rule(rule: &GroupRule, candidate: &UserCandidate, now: chrono::DateTime<chrono::Utc>) -> bool;

pub struct RulePreview { pub total: i64, pub users: Vec<PreviewUser> }
pub struct PreviewUser { pub id: String, pub username: Option<String>, pub full_name: Option<String>, pub email: Option<String>, pub phone: Option<String>, pub avatar: Option<String>, pub org_display_path: Option<String> }
pub struct RefreshResult { pub total: i64, pub added: i64, pub removed: i64, pub last_refresh_time: chrono::NaiveDateTime }
pub struct UserCandidate { pub id: String, pub username: Option<String>, pub full_name: Option<String>, pub nick_name: Option<String>, pub email: Option<String>, pub phone: Option<String>, pub data_origin: Option<String>, pub identity_source_id: Option<String>, pub status: Option<String>, pub email_verified: Option<bool>, pub phone_verified: Option<bool>, pub has_identity_binding: bool, pub auth_total: Option<i64>, pub create_time: Option<chrono::NaiveDateTime>, pub last_auth_time: Option<chrono::NaiveDateTime>, pub expire_date: Option<chrono::NaiveDate>, pub avatar: Option<String>, pub organizations: Vec<CandidateOrganization> }
pub struct CandidateOrganization { pub id: String, pub path: Option<String>, pub display_path: Option<String> }

pub async fn preview_rule(pool: &sqlx::PgPool, rule: &GroupRule) -> Result<RulePreview, DynamicGroupError>;
pub async fn refresh_group(pool: &sqlx::PgPool, group_id: &str) -> Result<RefreshResult, DynamicGroupError>;
pub async fn refresh_group_in_transaction(conn: &mut sqlx::PgConnection, group_id: &str) -> Result<RefreshResult, DynamicGroupError>;
pub async fn refresh_all_dynamic_groups(pool: &sqlx::PgPool) -> Result<(), DynamicGroupError>;

pub enum DynamicGroupError { Database(#[from] sqlx::Error), InvalidRule(String), NotFound(String), NotDynamic(String), Disabled(String) }
```

- `RulePreview` / `PreviewUser` / `RefreshResult` 额外实现了 `serde::Serialize`（camelCase）。`GroupRule { r#match: RuleMatch, conditions: Vec<RuleNode> }`，`RuleNode` 是 `Group(GroupRule) | Condition(RuleCondition)` 的 untagged 枚举；`RuleCondition { field: RuleField, operator: RuleOperator, value: Option<serde_json::Value> }`；`RuleField`（serde camelCase）和 `RuleOperator`（serde snake_case）是枚举（另导出 `ACCOUNT_STATUSES`、`MAX_CONDITIONS`、`MAX_NESTING_DEPTH`、`MAX_WITHIN_DAYS`、`RuleMatch`）。
- `parse_rule` 只做 JSON→`GroupRule` 解析（枚举值由 serde 校验，未知字段/运算符返回 `InvalidRule`），不调用 `validate_rule`；`preview_rule`/`refresh_group` 内部会调用 `validate_rule`。
- `DynamicGroupError` 恰好是设计中的 5 个变体，未新增（mgt 的穷尽 match 不用改）。
- `refresh_group_in_transaction` 与 `refresh_group` 共用同一主体：不 begin/commit，使用调用方事务（供 mgt 把 update_rule/enable 的写状态与 refresh 放进同一事务）；`refresh_group` 负责 begin→调用→commit，出错时随事务回滚。
- `refresh_group` 单事务：`SELECT ... FOR UPDATE` 锁组 → 成员非动态 `NotDynamic`、停用 `Disabled`、不存在 `NotFound` → 解析并校验 `filter_rule`（空规则 `InvalidRule`）→ 读候选并 Rust 求值 → 读现行成员并差异增删 → 写 `last_refresh_time`。新增前删除该 group+user 的所有旧行再插入 `is_deleted=FALSE` 新行（`create_by`/`update_by`=`SYSTEM`）；移除为硬删除；`total` 为命中人数，`added`/`removed` 为本次增删人数。
- `refresh_all_dynamic_groups` 只遍历 `group_type='dynamic' AND is_enabled=TRUE AND 未删除` 的组，逐组调用 `refresh_group`；单组失败 `tracing::error!`（结构化字段 `group_id`、`error`）并继续，结束后返回第一个错误（无失败返回 `Ok(())`）。
- `preview_rule` 先 `validate_rule`，返回命中总数与按 `id_` 升序的前 20 个样例；`org_display_path` 为该用户各组织 `display_path` 以 `,` 连接（空为 `None`）。
- `IdentityBound`（JSON `identityBound`）是布尔字段，仅支持 `eq`；`UserCandidate.has_identity_binding: bool` 默认 false；`load_candidates` 用一次额外查询 `brainid_user_idp_bind b JOIN brainid_third_party_user t ON t.id_ = b.third_party_user_id`（两边 is_deleted 非真）取有绑定的 user_id 集合并置 true。
- 时间语义：存储的 naive timestamp 按东八区墙上时间解释（沿用 mgt 会话 timezone=Asia/Shanghai），统一转 UTC 比较；纯日期按东八区 00:00 处理。`within_days N` = `now - N 天 <= 时间 <= now`（含边界；未来时间不算；N ∈ 0..=36500，validate 拒绝越界，求值用 `TimeDelta::try_days` + `DateTime::checked_sub_signed`，越界/溢出按 within=false、not_within=true 处理且不 panic）；`after` 严格大于、`before` 严格小于；value 支持 RFC 3339、naive datetime、`YYYY-MM-DD`。`last_refresh_time` 以 Asia/Shanghai 的 naive `NaiveDateTime` 写入数据库。
- 校验：分组非空；条件总数 ≤50；分组层级 ≤5（根算第 1 层）；文本 trim 后非空；`is_empty`/`is_not_empty` 不接受值（`null` 视为省略）；status 为非空的已枚举值字符串数组；organization 为非空字符串数组；`within_days`/`not_within_days` 为 0..=36500 的整数（`MAX_WITHIN_DAYS`）；`identityBound` 仅 eq 布尔；`after`/`before` 为可解析的 ISO 8601 字符串。错误消息带路径（如 `rule.conditions[0].conditions[1]`）。
- 迁移 `1.6.0-dynamic-user-group`：`brainid_user_group` 加 `group_type VARCHAR(16) NOT NULL DEFAULT 'static'`、`filter_rule TEXT`、`is_enabled BOOLEAN NOT NULL DEFAULT TRUE`、`last_refresh_time TIMESTAMP`。
- 验证：`cargo test -p brainid-core user_group`（36 单元 + 4 个需 `BRAINID_TEST_DATABASE_URL` 的 PostgreSQL 集成测试）、`cargo clippy -p brainid-core --all-targets --all-targets -- -D warnings`、`cargo fmt -p brainid-core`；`BRAINID_TEST_DATABASE_URL=postgres://brainid:brainid@localhost:5432/brainid cargo test -p brainid-core migrations::` 8/8 通过。
