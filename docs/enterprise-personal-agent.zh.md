# 企业级 Personal Agent：三端架构设计

[English](enterprise-personal-agent.md) | 中文

本文定义 Deepersonal 企业发行版的目标架构：运行在每位用户机器上的 personal agent、Java 控制平面，以及用 Node.js 工具链构建的 Vue 管理后台。实现状态由包清单与新增它的拉取请求承载。

设计保留"一切皆插件"的产品规则。客户端能力是由企业 bundle 挂载的 Cordis 插件，服务端对外提供可替换的 provider 接口，管理后台则是直接调用 Java API 的 Vue 3 单页应用。

## 目标与约束

### 产品目标

- 每位用户都在本地机器上运行 agent，可访问本地文件、shell、工作区与工具。
- 用户没有企业身份和有效会话时，不能执行任何 agent 轮次。
- 管理员集中配置模型供应商与模型访问权限，客户端从服务端获取模型列表。
- 执行数据以异步、近实时的方式到达服务端，且不拖慢轮次。
- 供应商 API key 只存在于服务端，客户端机器不保存任何 key。

### 约束

- 客户端仍使用现有 deepersonal 运行时；企业能力以插件和一个 bundle 的形式交付，而不是 fork agent 循环。
- 服务端使用 Java 17、Spring Boot 与 MySQL 8；管理后台是用 Node.js 工具链构建的 Vue 3 单页应用。
- 客户端以会话日志为事实来源，遥测是持久会话事件的投影。
- 三端独立部署，API 独立版本化。
- 设计需要支持客户端只能访问企业服务端的隔离网络部署。

## 三端拓扑

| 端 | 运行位置 | 运行时 | 职责 |
|---|---|---|---|
| 客户端 | 每位用户的工作站 | deepersonal 运行时、Cordis 插件、Web 或桌面外壳 | 本地 agent 执行、本地工具、会话日志、遥测发件箱 |
| 服务端 | 企业机房或云 | Java 17、Spring Boot、MySQL 8 | 身份、人员目录、模型注册表、模型网关、遥测接入、审计 |
| 管理后台 | 企业网络 | 用 Node.js 与 Vite 构建的 Vue 3 SPA；静态托管 | 模型、人员、监控三类运营工作流 |

客户端只通过 HTTPS 与 server-sent events 访问服务端。管理后台以静态文件形式托管，并直接调用 Java 管理 API；Java 服务端是唯一后端。MySQL 只允许服务端连接。

```text
+---------------------+        HTTPS / SSE        +----------------------+
|  Client (per user)  |  ---------------------->  |  Server (Java 17)    |
|  deepersonal + enterprise   |  <----------------------  |  Spring Boot + MySQL |
|  plugins            |   model stream, catalog   |  client + admin APIs |
+---------------------+                           +----------+-----------+
                                                             ^
                                                             | HTTPS
                                                  +----------+-----------+
                                                  | Admin SPA (Vue 3)    |
                                                  | static host, no BFF  |
                                                  +----------------------+
```

### 信任边界

- 从服务端视角看，客户端机器不可信；每个客户端请求都要经过认证、授权、限流与校验。
- 服务端是唯一持有供应商凭据并签发企业令牌的组件。
- 管理后台浏览器不可信；Java 服务端认证管理员，返回短期访问令牌，并把刷新令牌放在 HttpOnly、SameSite=Strict 的 Cookie 中。浏览器不持有任何服务凭据。
- 数据库只接受服务端连接，服务端在落库前加密供应商密钥。

## 客户端架构

客户端是一棵插件树。新增的 `enterprise` profile 依次叠加 `deepersonal-base`、Web 应用与 `deepersonal-enterprise`；bundle 补丁把企业插件行插在基础行之后，因此用户或管理员可以用更靠后的补丁覆盖任意一行。桌面应用通过现有 profile runner 使用同一 profile。

### 插件组成

| 包 | Cordis 接口 | 职责 |
|---|---|---|
| `deepersonal-identity-enterprise` | `ctx.enterpriseIdentity`、客户端登录视图 | 登录、令牌刷新、当前用户、设备身份 |
| `deepersonal-llm-enterprise-catalog` | `ctx.enterpriseModels` | 拉取模型列表、缓存并发布更新 |
| `deepersonal-llm-enterprise-gateway` | `ctx.llm` 上的 LLM 适配器 | 把组装好的请求映射到服务端网关，并映射回流式分片 |
| `deepersonal-telemetry-enterprise` | `session/event` 订阅者与发件箱 worker | 脱敏、批量、持久化并上传执行事件 |
| `deepersonal-credentials-keychain` | `ctx.credentials` 上的凭据 provider | 把刷新令牌存入操作系统钥匙串 |
| `deepersonal-enterprise` | bundle 补丁 | 把上述插件行组合进 `enterprise` profile |

所有注册都使用 `ctx.effect()` 或 `ctx.on()`，因此卸载插件会一并移除服务、监听器、定时器与排队中的工作。配置在挂载时校验；缺少服务端 URL 或 issuer 会让 profile 加载失败，而不是回退到默认值。

### 登录与会话生命周期

客户端必须在启动 agent 轮次前完成认证。上一次登录之后，本地会话文件保持可读，用户离线时仍能查看历史；在身份服务持有有效访问令牌之前，执行类控件保持禁用。

1. 客户端用 PKCE 与回环重定向打开系统浏览器，访问服务端的 OIDC 授权端点。
2. 浏览器把授权码返回给回环监听器，客户端用它换取访问令牌与可轮换的刷新令牌。
3. 客户端把刷新令牌存入操作系统钥匙串，访问令牌只保留在内存中。
4. 身份服务在访问令牌过期前以及收到 `401` 时刷新；刷新失败会清除会话并把界面切回登录视图。
5. 管理员停用用户或吊销设备时，服务端吊销该设备的刷新令牌。

Host 与界面同时执行登录门禁：网关适配器与策略插件在发出任何模型请求前调用 `ctx.enterpriseIdentity.requireAccess()`，因此被修改过的客户端也无法绕过登录界面。

### 模型目录与模型调用

目录服务携带用户的访问令牌请求 `GET /api/v1/client/models`，按 `ETag` 缓存响应，并在启动、登录后、每五分钟以及服务端返回 `304` 时刷新。目录更新会发布 `enterprise/models/updated`，模型选择器只渲染服务端允许该用户所在组使用的模型。

模型访问是显式的。只有当某条启用中的访问规则指向该用户或其某个角色编码时，目录才包含对应模型；因此配置好供应商与模型不会自动授权任何人，没有任何规则的账号拿到的是空目录。

LLM 适配器在 `ctx.llm` 上注册 provider 路由 `enterprise`，实现与其他适配器相同的 `stream(options)` 契约。它把组装好的 `GenerateOptions` 发送到 `POST /v1/chat/completions`，并把网关的 server-sent events 翻译成 `StreamChunk`：文本、推理、工具调用、用量与结束原因。适配器在请求前从目录解析模型的上下文窗口与能力；若模型已从目录移除，下一次请求会以带类型的 `model-unavailable` 错误拒绝，而会话保持完整。

服务端把与 provider 无关的请求映射到已配置的供应商，注入供应商凭据，执行访问策略与配额，并把供应商响应流转发回来。供应商凭据从不离开服务端，客户端也不再需要任何供应商专用适配器。

### 执行遥测

遥测插件订阅持久的 `session/event` 流，以及少量用于延迟观测的实时 `agent/*` 事件，并且从不阻塞循环：入队是对有界队列的同步追加，上传由独立 worker 执行。

- 持久事件覆盖会话创建、轮次、步骤、工具调用与结果、模型请求头、助手结算、重试、取消与错误。
- 默认载荷只携带标识、时间戳、耗时、模型与工具名称、状态码、token 数量以及脱敏后的参数摘要；prompt 文本、工具输出、文件内容、环境变量与凭据都被排除。
- 服务端下发的策略可以为某个用户组开启内容采集；被采集的内容由服务端加密落盘，只能通过经过审计且单独授权的查询读取。
- 本地脱敏在事件进入发件箱之前执行：密钥被替换，绝对路径被归约为稳定哈希，超长字段被截断并记录原始大小。
- 界面显示遥测状态指示器，包含待上传、已上传与失败数量，以及一个不会暴露载荷的重试诊断操作。

### 本地状态与离线行为

- 发件箱位于 `$DEEPERSONAL_HOME/enterprise/telemetry`，仅所有者可读，大小上限可配置，并能跨重启与进程崩溃保留。
- 离线时客户端继续执行本地工具并排队遥测；模型调用以明确的 `server-unreachable` 错误失败，因为网关是唯一的模型路径。
- 发件箱超过上限时，客户端丢弃最旧的低优先级事件，并记录一个由下一批次上报的 `telemetry/dropped` 计数。
- 注销会在有限次发件箱刷新之后清除访问令牌与内存中的目录，但不会删除本地会话；未上传的批次等待下一次登录。

### 一切皆插件

- 不需要修改 `agent-loop`、`session`、`tools` 或模型可见请求路径；企业行为挂接在已有文档化的扩展点上。
- 新的模型可见输入都是记录在会话日志中的会话事件，从而保持"模型历史可从日志重建"的规则。
- 产品组合全部位于一个 bundle 与一个 profile；禁用该 bundle 即可回到原生 deepersonal 行为，无需改代码。
- 服务端与管理后台在各自的栈内遵循同一规则：provider 适配器、身份 provider、遥测 sink 与管理模块都是组合时注册的可替换接口。

## 服务端架构

服务端是一个 Spring Boot 应用，按 Maven 模块拆分，最终产出单个可部署单元。它负责身份、人员目录、模型注册表、模型网关、遥测接入与审计。第一版只使用 MySQL 作为持久存储；Redis 与对象存储是可选的横向扩展组件。

### 模块划分

| 模块 | 职责 |
|---|---|
| `server-common` | 错误、problem details、租户上下文、时间、ID、加密辅助 |
| `server-identity` | OIDC 资源服务器、令牌签发与轮换、重用检测、设备会话 |
| `server-directory` | 组织、用户、用户组、角色、配额、账户状态 |
| `server-model` | 供应商注册表、模型目录、访问规则、密钥加密与轮换 |
| `server-gateway` | provider 适配器 SPI、请求翻译、流式传输、限流、用量核算 |
| `server-telemetry` | 批量接入、幂等、事件存储、聚合、保留策略 |
| `server-audit` | 针对每次管理变更的追加式审计记录 |
| `server-app` | 启动、安全装配、OpenAPI、Flyway、健康检查与指标 |

模块之间通过 `server-common` 或消费方模块拥有的接口通信，一个模块绝不直接访问另一个模块的 repository。ArchUnit 测试强制依赖方向。

### 模型网关

- 网关对外提供 OpenAI 兼容的 chat-completions 端点，并为推理与工具调用元数据附加企业原生扩展。
- `ChatProvider` 适配器 SPI 隔离 DeepSeek、OpenAI 兼容、Azure OpenAI 与 Anthropic 供应商；新增供应商意味着新增一个适配器与一条注册表记录。
- 供应商 API key 使用 AES-256-GCM 加密，密钥加密密钥由环境或 KMS 提供；密文、密钥版本与轮换时间落库，明文绝不进入日志或管理 API。
- 限流与配额按用户、组、模型、组织生效；限制在上游调用前执行，用量取自供应商返回的 usage 块。
- 失败映射为稳定的问题码：`auth_required`、`model_not_allowed`、`quota_exceeded`、`provider_unavailable`、`provider_timeout` 与 `invalid_request`。

### 身份与人员目录

- 访问令牌是服务端签发的短时 JWT；刷新令牌是不透明的，落库前哈希，每次使用都轮换，重用即拒绝。
- 人员记录保存登录身份、组织、组、角色、账户状态与配额；停用用户会吊销刷新令牌，并在短 TTL 之后拒绝新的访问令牌。
- OIDC 联邦是首选登录路径，同时为试点与隔离网络部署提供 Argon2id 本地密码模式与 TOTP。
- 设备记录支持列表与吊销，丢失的笔记本可以被切断，而无需修改用户密码。
- 角色检查使用管理 API 的方法级授权，每次变更都写入包含操作者、目标、变更前后值与请求 ID 的审计记录。

### 遥测接入

1. 客户端携带 `Idempotency-Key: <batchId>` 提交批次，服务端拒绝重复批次，不会重复插入事件。
2. 服务端在开启事务之前校验信封、schema 版本、事件数量与按用户限流。
3. 事件通过一次 JDBC 批量写入分区表，同一事务记录批次行。
4. 异步聚合器把事件折叠为会话、工具、模型用量与错误摘要；看板读取摘要，排查问题读取原始事件。

保留策略由策略驱动：原始事件默认保留九十天，聚合数据保留两年，两者都按组织可配置。夜间任务删除过期分区，并可选地归档到对象存储。

### 数据模型

| 表 | 用途 | 关键列 |
|---|---|---|
| `org` | 租户边界 | `id`、`name`、`status`、`created_at` |
| `app_user` | 人员 | `id`、`org_id`、`login`、`display_name`、`status`、`created_at` |
| `role` / `user_role` | 授权 | `user_id`、`role`、`scope` |
| `refresh_token` | 会话材料 | `id`、`user_id`、`device_id`、`token_hash`、`expires_at`、`revoked_at` |
| `model_provider` | 上游供应商 | `id`、`kind`、`base_url`、`secret_ciphertext`、`key_version`、`enabled` |
| `model` | 目录条目 | `id`、`provider_id`、`upstream_name`、`context_window`、`capabilities`、`enabled` |
| `model_access_rule` | 授权规则 | `model_id`、`subject_type`、`subject_id`、`quota` |
| `telemetry_batch` | 投递记录 | `id`、`user_id`、`device_id`、`received_at`、`event_count` |
| `telemetry_event` | 原始执行事件 | `id`、`org_id`、`batch_id`、`session_id`、`seq`、`type`、`occurred_at`、`payload` |
| `session_summary` | 看板汇总 | `session_id`、`user_id`、`started_at`、`ended_at`、`turns`、`token_in`、`token_out`、`errors` |
| `audit_log` | 管理审计链 | `id`、`actor_id`、`action`、`target`、`detail`、`created_at` |

`telemetry_event` 按 `occurred_at` 做月度分区，主键是 `(occurred_at, id)`，因为 MySQL 要求分区键出现在每个唯一键中。它建立 `(org_id, occurred_at)`、`(session_id, seq)` 与 `(user_id, occurred_at)` 索引。标识符使用 UUIDv7，使插入顺序跟随时间，同时避免序列瓶颈。

### 对外 API

| 方法与路径 | 调用方 | 用途 |
|---|---|---|
| `GET /api/v1/client/bootstrap` | 客户端 | 用户资料、组织、特性开关、遥测策略 |
| `GET /api/v1/client/models` | 客户端 | 允许访问的模型目录，带 `ETag` |
| `POST /v1/chat/completions` | 客户端 | 经网关的流式模型调用 |
| `POST /api/v1/telemetry/batches` | 客户端 | 幂等的执行事件上传 |
| `POST /oauth2/token`、`/oauth2/revoke` | 客户端 | 令牌交换、轮换、吊销 |
| `GET /api/admin/v1/providers`、`/models` | 管理 SPA | 模型管理 |
| `GET /api/admin/v1/users`、`/roles` | 管理 SPA | 人员管理 |
| `GET /api/admin/v1/sessions`、`/telemetry/query` | 管理 SPA | 监控、检索、导出 |

所有客户端 API 使用带版本的路径、problem-details 错误与请求 ID。管理 API 需要 Java 服务端签发的管理员 Bearer token，并且绝不返回已存储的供应商密钥。

## 管理后台

管理后台是用 Node.js 工具链构建、以静态文件托管的 Vue 3.5 单页应用。它直接调用 Java 管理 API；Java 服务端是唯一后端，负责认证、授权与全部业务 API。

### 技术栈与边界

- Node.js 24 + Vite 8 构建 Vue 3.5 + Vuetify 4.3 SPA；生产产物是静态 HTML、JavaScript 与 CSS。
- `POST /api/admin/auth/login` 在 JSON 中返回十五分钟访问令牌，并设置三十天 HttpOnly、SameSite=Strict 刷新 Cookie；访问令牌只存在内存。
- 每个管理请求携带 `Authorization: Bearer`；`401` 时通过 Cookie 刷新一次并重试。登出会吊销刷新令牌并清除 Cookie。
- SPA 绝不把令牌写入 `localStorage`，不连接 MySQL，也不接收供应商密钥。
- 优先同源托管：Nginx 或 Java 静态资源处理器提供 SPA，并把 `/api` 代理到 Java。若 SPA 使用独立源，Java 需允许该源并允许凭据。

### 模型管理

- 列出供应商及其健康状态、base URL、密钥版本与启用状态，并支持创建、编辑、轮换与连通性测试。
- 管理目录条目：上游模型名、显示名、上下文窗口、能力、默认推理强度与启用状态。
- 按组织、组或用户授予模型访问权，可选 token 配额与并发会话上限。
- 发布目录修订版本，客户端在下一次刷新时获取，无需重启。

### 人员管理

- 创建、停用、删除用户，并分配组织、组、角色与配额。
- 编辑成员的模型授权：成员抽屉列出组织已配置的全部模型，勾选即通过 `POST /api/admin/v1/access-rules` 授权，取消勾选则删除该授权。通过成员角色获得的模型以“角色授予”展示，并在此保持只读。
- 重置 MFA、吊销设备与刷新令牌，并查看活跃会话。
- 第一版支持 CSV 导入用户，SCIM 作为后续扩展。
- 在管理员保存角色变更之前，展示该用户的有效权限。

### 监控

- 近十五分钟内活跃会话的实时视图，包含用户、模型、工具数量与错误状态。
- 基于原始遥测事件的会话时间线，支持按组织、用户、模型、工具与错误码过滤。
- token、成本、工具失败率、模型延迟与每客户端遥测滞后的看板。
- 网关错误率、遥测滞后与配额耗尽的告警规则，并推送到企业现有告警通道。
- 在审计链之下，把筛选后的事件与摘要导出为 CSV。

### 管理安全

- 管理员账户与终端用户账户分离，并强制 MFA。
- 每次写入都经过角色授权与服务端校验，并记录操作者与请求 ID 的审计。
- 供应商密钥在界面上只写不读，绝不出现于响应、日志或导出。
- 会话 Cookie 在闲置三十分钟后过期；空闲页面自动注销并清除缓存数据。

## 契约与协议

### 认证

- 客户端与管理后台都使用 OIDC Authorization Code + PKCE；本地密码模式走服务端自己的授权端点，而不是密码模式。
- 访问令牌有效期十五分钟；刷新令牌有效期三十天，每次使用都轮换，并以哈希形式存储。
- 客户端把刷新令牌存入操作系统钥匙串；管理端浏览器把访问令牌放在内存，把刷新令牌放在 HttpOnly、SameSite=Strict 的 Cookie 里。
- `401` 触发一次刷新尝试，第二次失败会清除会话并回到登录。

### 模型目录

```json
{
  "revision": "2026-11-28T10:00:00Z-7f3a",
  "models": [
    {
      "id": "deepseek-chat",
      "displayName": "DeepSeek Chat",
      "provider": "deepseek",
      "contextWindow": 131072,
      "maxOutputTokens": 8192,
      "capabilities": ["text", "tools", "reasoning"]
    }
  ]
}
```

`revision` 值就是 `ETag`，收到 `304` 时保留缓存目录。目录不包含用户无权访问的供应商与模型，因此客户端无法枚举完整注册表。

### 知识库检索开关

除非请求为这一次调用关闭检索，网关都会以企业知识为依据作答。客户端把按会话的开关写成 `X-Knowledge-Retrieval: off` 请求头，或在请求体里写 `knowledgeEnabled: false`；内置客户端没有按会话的请求头通道，因此在提示文本末尾附加一个内联标记，网关在转发前删掉该标记。关闭检索的请求不执行检索、不产生知识库检索用量、回答中不出现任何来源标注，并在回答开头说明知识库检索已关闭。开关属于单个会话，因此一个会话可以由大模型直接作答，另一个会话继续以知识为依据作答。

### 遥测信封

```json
{
  "schemaVersion": 1,
  "batchId": "0193b5f4-6c1e-7a2b-9d0c-2f5a8e1b7c34",
  "client": { "version": "0.2.3", "deviceId": "..." },
  "user": { "id": "...", "orgId": "..." },
  "sessionId": "...",
  "events": [
    {
      "eventId": "...",
      "seq": 42,
      "type": "tool/call",
      "occurredAt": "2026-11-28T10:00:01.123Z",
      "payload": { "tool": "bash", "status": "ok", "durationMs": 812 }
    }
  ]
}
```

投递语义是至少一次。服务端按 `(batchId, eventId)` 去重；客户端以指数退避重试，遇到 `413` 拆分批次，遇到 `429` 遵守 `Retry-After`，遇到 `401` 刷新令牌。事件按 `seq` 在会话内保序；服务端拒绝不支持的 schema 版本批次，而不是静默丢弃。

### 错误与版本

- 错误使用 `application/problem+json`，包含 `type`、`title`、`status`、`code`、`detail` 与 `traceId`。
- 客户端与管理 API 在路径中带版本；允许新增字段，破坏性变更需要新版本。
- 客户端在 `X-Client-Version` 中发送版本；服务端对安全修复强制最低版本，并在 problem detail 中报告所需版本。

## 安全、隐私与合规

### 密钥与凭据

- 供应商凭据以轮换的密钥加密密钥做静态加密，服务端在写入后绝不返回明文。
- 令牌签名密钥按计划轮换，并发布 JWKS 端点。
- 管理服务凭据由部署平台注入，不保存在管理后台配置中。
- 客户端刷新令牌位于操作系统钥匙串，发件箱不包含任何凭据。

### 数据分级

| 级别 | 示例 | 处理方式 |
|---|---|---|
| 管理数据 | 用户记录、角色、模型配置 | 受控管理 API、每次变更审计、加密备份 |
| 执行元数据 | 会话 ID、工具名、耗时、token 数、错误 | 默认遥测、按租户查询、保留策略 |
| 内容 | Prompt、工具输出、文件文本 | 默认关闭、静态加密、仅通过经审计且单独授权的查询访问 |

### 审计与保留

- 每次管理变更与每次密钥轮换都写入审计记录。
- 内容访问需要显式角色，并且每次查询都写入审计记录。
- 原始遥测默认保留九十天，聚合数据保留两年，两者都是按组织的设置。
- 删除请求按保留策略移除用户的原始事件、摘要与会话，而删除行为本身的审计记录保留。

## 部署与运维

### 运行时中间件

| 中间件 | 是否必需 | 用途 | 部署建议 |
|---|---|---|---|
| MySQL 8.0+ | 必需 | 控制面、遥测、审计、ShedLock 锁 | 托管 HA、时间点恢复、看板只读副本 |
| Redis 7+ | 可选 | 分布式配额、限流、管理端实时推送 | 管理端认证使用无状态访问令牌与哈希刷新令牌，不需要会话存储 |
| OIDC 身份 provider | 使用外部身份时必需；试点可用服务端内置 | 管理员与客户端登录 | 优先企业现有 IdP（Keycloak、Entra ID、ADFS） |
| Ingress 或负载均衡 | 必需 | TLS、路由、WAF | `/` 提供静态管理 SPA；`/api/**`、`/v1/**`、`/oauth2/**` 路由到 Java |
| KMS 或 Vault | 生产必需；试点用环境 KEK | 供应商密钥与令牌签名密钥 | 轮换与审计 |
| 对象存储（S3 或 MinIO） | 可选 | 遥测归档、导出 | 保留期超过数据库容量时启用 |
| SMTP | 第一版可选 | 邀请、密码重置 | 与邮件投递一起启用 |
| 可观测性栈（Prometheus、Grafana、Loki、Tempo） | 推荐 | 指标、日志、trace、告警 | Actuator 与 OTLP 端点 |
| 消息队列（Kafka 或 RabbitMQ） | v1 不需要 | 规模化遥测扇出或缓冲 | 接入负载需要时再引入 |
| 备份存储 | 必需 | MySQL 时间点恢复 | 异地或对象存储 |

MySQL 是 Java 服务端唯一的硬依赖。管理端认证是无状态的：短期访问令牌加 MySQL 中的哈希刷新令牌，因此不需要会话存储或 BFF。Redis 仍可选，用于分布式配额与管理端实时推送。客户端除 Java 的 HTTPS 端点外不依赖任何中间件。第一版不需要消息队列：遥测写入 MySQL，聚合在 ShedLock 下以进程内任务运行。

### 拓扑

```text
Development (docker compose):
  mysql:8.4   redis:7   server:8080   admin-web:5173 (Vite)   client: deepersonal --profile enterprise

Production (Kubernetes):
  ingress (TLS) -> static admin SPA (Nginx or CDN)
  ingress (TLS) -> server (3+) -> MySQL (managed, HA)
  ingress (TLS) -> server gateway -> model providers (egress)
  server -> Redis (optional: quotas, admin live feed)
  server -> object storage (optional: telemetry archive)
```

Java 服务端是唯一后端，也是唯一写 MySQL 的组件。管理端认证使用无状态访问令牌与哈希刷新令牌，因此不需要 BFF 或服务端会话存储。网关可横向扩展，除上游调用之外，流式连接是无状态的。MySQL 启用时间点恢复，为看板配置只读副本，并按 Pod 规划连接池。

### 配置

- 服务端配置来自环境变量与 Spring profile，密钥来自平台密钥库。
- 客户端从企业 bundle 配置中获取服务端 URL 与 client id，试点时可以用 profile 补丁覆盖。
- 管理后台从环境变量读取 Java API URL、OIDC 设置与自己的会话密钥。
- 每个组件都暴露健康端点，并在必填配置缺失或非法时拒绝启动。

### 可观测性

- 指标：请求量、错误率、延迟、网关 token 吞吐、接入滞后、每客户端发件箱年龄与数据库连接池饱和度。
- 追踪：每次模型调用一条 trace，每批遥测一条 trace，并携带来自客户端的请求 ID。
- 日志是带租户与请求 ID 的结构化 JSON；内容与密钥绝不写入日志。
- 告警覆盖网关可用性、接入滞后超过五分钟，以及管理变更失败超过阈值。

## 测试策略

| 层次 | 测试 | 门禁 |
|---|---|---|
| 客户端插件 | 使用 Cordis 测试上下文的 Vitest 单测；登录、目录与遥测状态的录制会话快照 | `pnpm run test`、快照套件 |
| 服务端模块 | JUnit 5、Mockito、Testcontainers MySQL、WireMock 供应商桩、ArchUnit 边界 | `mvn verify` |
| 管理 SPA | Vitest、Vue Test Utils、MSW、针对 Java API 的 Playwright | `pnpm run test`、Playwright |
| 契约 | OpenAPI 3.1 schema 校验，生成的 TypeScript 类型提交到管理与客户端仓库 | schema diff 门禁 |
| 端到端 | Compose 全栈：登录、目录同步、流式轮次、控制台可见遥测 | 夜间无密钥 e2e |

客户端插件测试遵循仓库规则：凡影响模型可见或产品可见行为的变更，都更新无密钥录制会话快照。服务端测试通过 Flyway 拥有自己的 MySQL schema，绝不依赖共享数据库。

## 交付计划

1. 搭建 Maven 多模块服务端、`apps/admin-web` SPA、`packages/enterprise` 插件与 `enterprise` profile bundle，并接通三条流水线。
2. 交付身份、人员目录与三个管理页面（基于种子数据），并在同一里程碑落地客户端登录与门禁。
3. 交付模型注册表、目录端点、网关流式传输与客户端适配器，然后用真实供应商验证完整轮次。
4. 交付遥测接入、客户端发件箱、聚合与监控视图，然后验证保序、幂等与离线恢复。
5. 加固：MFA、密钥轮换、配额、保留任务、审计导出、压测与试点上线。

每个里程碑的退出条件是：其端到端路径在 Compose 栈中跑通，且所属测试通过；里程碑绝不上线服务端契约尚未定义的客户端功能。

## 仓库布局

```text
server/                     Java 17 Maven multi-module application
  pom.xml
  server-common/
  server-identity/
  server-directory/
  server-model/
  server-gateway/
  server-telemetry/
  server-audit/
  server-app/
apps/admin-web/             Vue 3 SPA, static build
packages/enterprise/
  identity-enterprise/      @deepersonal/identity-enterprise
  llm-enterprise-catalog/   @deepersonal/llm-enterprise-catalog
  llm-enterprise-gateway/   @deepersonal/llm-enterprise-gateway
  telemetry-enterprise/     @deepersonal/telemetry-enterprise
  credentials-keychain/     @deepersonal/credentials-keychain
packages/bundle/enterprise/ @deepersonal/enterprise
```

`packages/enterprise` 将成为新的包组，拥有自己的组 README 与产品分类。Maven 模块位于 pnpm 工作区之外，管理应用加入现有 `apps/*` 工作区 glob。Java 服务端与静态 Vue SPA 独立于客户端发布节奏部署；SPA 自身没有运行时后端。

## 待决事项

- 企业身份 provider 由服务端自身承担，还是使用 Keycloak、Entra ID 等外部 OIDC provider；两种情况下服务端都可以作为资源服务器。
- 网关线上协议严格保持 OpenAI 兼容，还是为推理与工具流暴露 DEEPERSONAL 原生 schema；当前设计是在兼容基础之上增加原生扩展。
- 是否允许对任何用户组开启内容采集，以及哪个角色可以查询被采集的内容。
- 第一版是单组织并预留 `org_id`，还是从第一天就支持多租户。
- 管理后台是复用 deepersonal 客户端组件，还是保持独立的 Vuetify 设计系统；静态 SPA 边界让这一选择可逆。
