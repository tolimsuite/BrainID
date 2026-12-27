# 动态用户组（第二轮）设计

在第一轮（已提交在 feat/dynamic-user-groups）的基础上补齐：异步重算与计算中状态、规则变更历史、手动例外名单、嵌套用户组、自定义扩展字段。

## 数据库（1.7.0 迁移，lead 负责写文件）

`brainid_user_group` 新增：
- `refresh_status VARCHAR(16) NOT NULL DEFAULT 'idle'`：idle / pending / running / success / failed。静态组永远 idle。
- `refresh_error TEXT`：最后一次失败的错误摘要（可空）。
- `refresh_generation BIGINT NOT NULL DEFAULT 0`：每次请求重算自增，用于判断运行期间是否又被标脏。
- `refresh_started_time TIMESTAMP`：最近一次领取时间；用于回收 worker 崩溃遗留的 running。

新表 `brainid_user_group_rule_history`：
- `id_ VARCHAR(64)` 主键，`group_id VARCHAR(64)`，`version_ INTEGER NOT NULL`，`filter_rule TEXT NOT NULL`，`create_by VARCHAR(64)`，`create_time TIMESTAMP NOT NULL`。
- 唯一索引 `uk_user_group_rule_history_version (group_id, version_)`。每一次动态组创建（第 1 版）和规则更新（max + 1）都写一行。静态组没有历史。

新表 `brainid_user_group_exception`：
- `id_ VARCHAR(64)` 主键，`group_id`，`user_id`，`exception_type VARCHAR(16)`（include / exclude），`create_by`，`create_time`，`update_by`，`update_time`，`is_deleted BOOLEAN DEFAULT FALSE`。
- 唯一索引 `uk_user_group_exception (group_id, user_id, exception_type, is_deleted)`。
- 只有动态组可以配置例外；例外对组成员的影响是 `apply(rule) OR include` 再 `NOT exclude`（exclude 优先）。

## 规则 JSON 扩展（brainid_core::user_group）

### 嵌套用户组
- 新字段 `userGroup`，运算符只有 `in`、`not_in`，value 是非空的用户组 id 字符串数组。
- 语义：用户当前是（`in`）或不是（`not_in`）所列用户组中任一组的有效成员（读 `brainid_user_group_member` 的当前成员）。可引用静态组或动态组。
- 保存规则时必须校验引用的组存在（未删除、启用与否都算存在）；并做全部动态组的依赖环检测（包括自引用）。有环或引用不存在的组时拒绝保存/创建。
- 求值：`UserCandidate` 增加 `user_group_ids: HashSet<String>`，`load_candidates` 额外加载全部有效 user_group_member（group_id → user_id）填进去。

### 自定义扩展字段
- 新字段 `customField`，文本类运算符（eq、ne、contains、not_contains、starts_with、ends_with、is_empty、is_not_empty）。
- `RuleCondition` 增加可选 `key: Option<String>`。customField 必须带非空 key（≤200 字符）；其它字段不能带 key。
- 值来自 `brainid_user.expand_`：按 JSON 对象解析；key 用点号路径（如 `department.code`）；取到字符串直接比较，数字/布尔转成字符串比较；对象、数组、缺失、非法 JSON 都视为空值。
- 前端只在 field=customField 时显示 key 输入框。

## 异步刷新状态机（brainid_core::user_group）

- 触发脏标记：`request_group_refresh(pool, id)` 或 `request_refresh_all(pool)`；对每个目标组执行：
  `refresh_generation = refresh_generation + 1`，`refresh_status = CASE WHEN refresh_status = 'running' THEN 'running' ELSE 'pending' END`。只算启用的 dynamic 组。
- 领取：worker 找 `is_enabled AND group_type='dynamic' AND 未删除 AND (refresh_status='pending' OR (refresh_status='running' AND refresh_started_time < now - 10min))`，按 `FOR UPDATE SKIP LOCKED` 锁一行，置 running、refresh_started_time=now，返回 id 和捕获的 generation。
- 执行 `refresh_group(pool,id)`（它已负责成员增删与 last_refresh_time）；完成后：
  - 成功：若 `refresh_generation` 仍等于捕获值 → `success`，否则 → `pending`；清 error 与 started。
  - 失败：若 generation 未变 → `failed` + error（截断，例如 500 字符），否则 → `pending`；清 started。
- `process_pending_refresh(pool) -> Result<bool, DynamicGroupError>`：领取并处理一个任务；没有任务返回 false。mgt 主循环里每 500ms~1s 调用直到 false（按需）；多实例靠锁不会重复处理同一组。
- 现有同步函数 `refresh_group(pool,id)` 保留给测试与内部使用；`refresh_all_dynamic_groups` 不再被 HTTP 请求调用。
- 所有原调用点（mgt 中间件、mgt 60s 定时、open-api 写用户后、mgt create/update_rule/enable/refresh 等）都改成 `request_*`，不得在请求里等全量重算。

## API / 响应

- `UserGroupListResult` 增加 `refreshStatus`（字符串）、`refreshError`（仅失败时可能有）。`enabled=false` 的组刷新状态显示 idle。
- 把 `UserGroupRefreshResult` 改成异步受理结果：`{ refreshStatus: string }` 即可（可保留 queued 字段）。旧 fields total/added/removed/lastRefreshTime 从 refresh 响应去掉；前端改为读详情里的 `refreshStatus` 并轮询（约 1.2s 一次，pending/running 时）。
- `update_rule`、`refresh/{id}`、`enable/{id}`、`disable/{id}` 都只做“写状态 + 标 pending”并立即返回；不等待重算。创建动态组：校验规则 + 写组 + 写第 1 版历史 + 标 pending，同一事务，立即返回。
- 新接口：
  - `GET /app/v1/user_group/rule_history/{id}?current=1&pageSize=20` → `Page<UserGroupRuleHistoryResult>`，字段 id、groupId、version、filterRule、createBy、createTime（按 version 倒序）。
  - `GET /user_group/exception_list/{id}?exceptionType=include|exclude&current=1&pageSize=20&fullName=` → `Page<UserGroupMemberListResult>`（复用成员结果；按 user_id 排序）。
  - `POST /user_group/exception/add/{id}`，JSON body `{ "exceptionType": "include"|"exclude", "userIds": [...] }`，返回 true；同类型已存在则忽略。
  - `DELETE /user_group/exception/remove/{id}?exceptionType=...&userIds=a,b`（沿用 remove_member 的 query 约定），返回 true。
  - 新接口在 lock_specs / csrf / audit 中按现有习惯登记；例外变化触发 `request_group_refresh`。
- `update_rule` 要写历史；`create` 动态组写第 1 版；两个接口都要在事务里做。
- 所有 OpenAPI 与 api-client 同步更新（mgt-api / mgt-frontend 分片见任务）。

## 前端

- 用户组列表/详情：`refreshStatus` 以标签显示（pending/running = 「计算中…」，success = 最近刷新时间，failed 显示失败与错误）；pending/running 时定时轮询；「立即刷新」按钮调用后变为计算中。
- 规则配置 tab：显示规则历史（版本、时间、编辑者、规则摘要或 JSON 查看），以及修改规则成功后的等待提示。
- 例外名单：规则配置或新 tab 中分「手动加入」「手动排除」两栏，可添加（选择用户）、移除、搜索分页；仅动态组显示。
- 规则编辑器：
  - 字段新增 `userGroup`（用户组多选，in/not_in）与 `customField`（文本运算符，需 key 输入）。
  - 用户组选项：调已有用户组列表接口（pageSize 取足够大或复用已有 hooks）；显示组名。
- 保持既有单测/类型检查。

## 文件边界

- lead：1.7.0 迁移、master、migrations.rs；docs/、CHANGELOG。
- core-engine：crates/brainid-core/src/user_group/** 与相关字段/接口；不改别的。
- mgt-api：apps/brainid-mgt/src/** 与 two i18n messages、api-docs/**（先做动态组部分；logout 部分等交接）。
- mgt-frontend：web/apps/mgt/**、web/packages/api-client/**。
