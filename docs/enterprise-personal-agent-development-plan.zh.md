# 企业级 Personal Agent：三端开发方案

[English](enterprise-personal-agent-development-plan.md) | 中文

本方案把[三端架构设计](enterprise-personal-agent.zh.md)落成可执行的开发计划，覆盖客户端、Java 服务端与 Vue 3 管理后台。它固定构建工具、核心依赖、工程结构、编码约定、测试门禁与里程碑拆分；精确版本由 Maven BOM 与 pnpm lockfile 锁定，下表中的基线是升级边界。

Vue 3 与 Vuetify 只用于管理后台。DEEPERSONAL 客户端仍是既有的 React Web 与桌面客户端，企业界面以 DEEPERSONAL 客户端插件形式扩展；把客户端 UI 换成 Vue 属于产品重写，不在本方案范围内。服务端保持 Java 17 + Spring Boot + Maven + MyBatis + MySQL 8。

## 三端技术栈

| 端 | 语言与运行时 | 构建 | UI 与框架 |
|---|---|---|---|
| 客户端 | TypeScript / Node 24 | pnpm、tsdown、Cordis 插件 | DEEPERSONAL Web 客户端（React）+ 企业客户端插件 |
| 服务端 | Java 17、Spring Boot 4.2 | Maven Wrapper 3.9、多模块 | Spring MVC、SSE、MyBatis、MySQL 8 |
| 管理后台 | TypeScript / Node 24 | pnpm、Vite 8 | Vue 3.5、Vuetify 4.3、Java API |

客户端与管理后台共享一个 pnpm 工作区，但不共享 UI 技术栈：客户端把 Cordis 插件组合进 deepersonal profile，管理后台把 Vue 插件、Pinia store 与路由模块组合进 Vite 应用。

## 客户端开发方案

### 插件与工程结构

| 包 | 关键配置 | 测试 |
|---|---|---|
| `deepersonal-identity-enterprise` | `serverUrl`、`issuer`、`clientId`、`redirectPort` | OIDC 发现模拟、登录态、刷新失败 |
| `deepersonal-llm-enterprise-catalog` | `refreshSeconds`、`etagStore` | 缓存命中、`304`、模型移除 |
| `deepersonal-llm-enterprise-gateway` | `serverUrl`、`requestTimeoutMs` | SSE 分片映射、取消、用量 |
| `deepersonal-telemetry-enterprise` | `batchSize`、`flushIntervalMs`、`outboxLimitBytes`、`captureContent` | 脱敏、发件箱恢复、重试与拆分 |
| `deepersonal-credentials-keychain` | `serviceName` | 各平台钥匙串往返 |
| `deepersonal-enterprise` | profile 插件行 | profile 装载、行覆盖、卸载 |

每个包都把 `@deepersonal/cordis` 声明为 peer 依赖，用 `ctx.effect()` 注册服务，并在挂载时校验配置。bundle 包自身不承载行为，只负责组合插件行。

### 依赖

| 包 | 基线 | 用途 |
|---|---|---|
| `@deepersonal/cordis` | 仓库工作区 | 插件上下文、服务、effect |
| `openid-client` | 6.9.1 | OIDC 发现、PKCE、令牌刷新 |
| `@napi-rs/keyring` | 2.1.2 | 原生操作系统凭据库 |
| `eventsource-parser` | 4.1.3 | server-sent events 解析 |
| `uuid` | 14.0.3 | 遥测批次的 UUIDv7 标识 |
| `zod` | 4.6.x | 目录与遥测响应的线上校验 |
| `vitest` | 5.1.2 | 单元与插件测试 |

### 构建与测试

- `pnpm run build:artifacts` 使用 tsdown 与仓库既有 bundle 流水线构建客户端插件。
- `pnpm run test` 覆盖新增包；聚焦运行时使用 `pnpm vitest run packages/enterprise`。
- 登录、模型选择器与遥测状态变更随附无密钥录制会话快照，满足仓库测试策略。
- 基于 Compose 的端到端测试启动服务端、加载 `enterprise` profile、完成登录、执行一轮，并断言事件到达管理后台。
- 任何包都不修改 `agent-loop`、`session`、`tools` 或模型可见请求路径。

## 服务端开发方案

### Maven 工程结构

```text
server/
  pom.xml
  mvnw
  mvnw.cmd
  .mvn/wrapper/
  server-common/src/main/java/com/<company>/deepersonal/server/common/{error,tenant,crypto,id,web}/
  server-identity/src/main/java/.../identity/{api,application,domain,infrastructure}/
  server-directory/src/main/java/.../directory/{api,application,domain,infrastructure}/
  server-model/src/main/java/.../model/{api,application,domain,infrastructure}/
  server-gateway/src/main/java/.../gateway/{api,application,domain,provider/{deepseek,openai,azure,anthropic}}/
  server-telemetry/src/main/java/.../telemetry/{api,ingest,aggregate,retention}/
  server-audit/src/main/java/.../audit/{api,application,infrastructure}/
  server-app/src/main/java/.../app/{config,security,openapi}/
  server-*/src/main/resources/mapper/<module>/*.xml
  server-*/src/main/resources/db/migration/*.sql
  server-app/src/main/resources/{application.yml,application-local.yml}
```

`...` 展开为 `com/<company>/deepersonal/server`。每个模块固定 `api`、`application`、`domain`、`infrastructure` 四层；`server-gateway` 用 `provider` 替代 `infrastructure`，`server-telemetry` 拆为 `ingest`、`aggregate`、`retention`。Mapper XML 与 Flyway 迁移由模块自己拥有，`server-app` 只负责装配。

父 POM 继承 `spring-boot-starter-parent` 4.2.0 并导入 Spring Boot BOM；每个模块以 `--release 17` 编译，只有 `server-app` 产出可执行 jar。模块依赖只向 `server-common` 收敛；ArchUnit 强制任何模块不得穿透到另一个模块的持久化层。

### 核心依赖

| 依赖 | 基线 | 用途 |
|---|---|---|
| `spring-boot-starter-parent` | 4.2.0 | 父 POM 与依赖管理 |
| `spring-boot-starter-web` | Boot BOM | REST 控制器、SSE emitter |
| `spring-boot-starter-validation` | Boot BOM | 请求记录上的 Bean Validation |
| `spring-boot-starter-security` | Boot BOM | 认证与方法级授权 |
| `spring-boot-starter-oauth2-resource-server` | Boot BOM | 客户端与管理 API 的 JWT 校验 |
| `spring-security-oauth2-authorization-server` | 7.2.0 | 可选的本地身份 provider |
| `mybatis-spring-boot-starter` | 4.1.0 | MyBatis 集成、mapper 扫描 |
| `mysql-connector-j` | Boot BOM | MySQL 8 驱动 |
| `spring-boot-starter-flyway`、`flyway-mysql` | Boot BOM（Flyway 12.x） | 版本化 schema 迁移 |
| `springdoc-openapi-starter-webmvc-ui` | 3.2.1 | OpenAPI 3.1 生成与 UI |
| `resilience4j-spring-boot4` | 2.4.0 | 熔断、重试、限流 |
| `shedlock-spring`、`shedlock-provider-jdbc-template` | 6.6.0 | 集群安全的定时任务 |
| `mapstruct` | 1.6.3 | 编译期 DTO 映射 |
| `caffeine` | 3.x | 本地供应商与模型缓存 |
| `logstash-logback-encoder` | 8.1 | 结构化 JSON 日志 |
| `bcprov-jdk18on` | 1.80 | Argon2 密码哈希 |
| `micrometer-registry-prometheus` | Boot BOM | 指标端点 |
| `spring-boot-starter-data-redis` | Boot BOM | 可选的分布式配额与实时推送 |

Spring Boot 4 把自动配置拆到各技术模块。每项技术要加对应的 starter（例如 `spring-boot-starter-flyway`），只加厂商库不够；单加 `flyway-core` 不会执行迁移。

### 测试依赖

| 依赖 | 基线 | 用途 |
|---|---|---|
| `spring-boot-starter-test` | Boot BOM | JUnit 5、AssertJ、MockMvc |
| `spring-security-test` | Boot BOM | JWT 与角色测试夹具 |
| `org.testcontainers:mysql` | 1.21.3 | 真实 MySQL schema 与迁移测试 |
| `wiremock-standalone` | 3.x | 供应商流式与错误桩 |
| `archunit-junit5` | 1.3.2 | 模块边界测试 |

### 分层与 MyBatis 约定

- 每个模块暴露 controller、application service、domain record 与 infrastructure adapter；controller 绝不直接调用 mapper。
- mapper 是 `src/main/resources/mapper` 下的 XML，通过 `@MapperScan` 注册；所有语句使用 `#{}` 参数，评审拒绝 `${}`。
- 分页在 mapper 中显式写 `LIMIT` 与 `COUNT`，不使用拦截器改写 SQL，保证执行计划可检查。
- 遥测插入使用 `ExecutorType.BATCH` 的批量 `SqlSession`；管理类写入使用普通事务。
- JSON 载荷列通过一个小的 Jackson type handler 映射，在不引入 JPA 的前提下保持 mapper API 有类型。
- 事务位于 application service，提交后工作使用 `@TransactionalEventListener(phase = AFTER_COMMIT)`，保证聚合不会在接入事务内运行。

### 模型网关实现

- `GatewayController` 返回 `SseEmitter` 并使用专用线程池；上游调用使用 JDK `HttpClient` 的 `BodyHandlers.ofLines()`，网关无需响应式栈。
- 每个上游实现一个 `ChatProvider` 适配器，把供应商无关请求翻译成上游调用，并把分片归一化为同一线上格式；DeepSeek、OpenAI 兼容、Azure OpenAI 与 Anthropic 共享同一契约。
- `Resilience4j` 为每个供应商提供熔断器与超时；用户配额在派发前预占，并用上游 usage 块对账。
- 供应商凭据只在网关调用内部解密；持久化的只有密文、密钥版本与轮换时间。
- 客户端断开时取消上游请求，心跳注释让空闲 SSE 连接穿过 Ingress 保持存活。

### 遥测接入实现

- 批次携带 `Idempotency-Key`；`telemetry_batch` 与 `telemetry_event` 在同一事务插入，用 `(batch_id, event_id)` 上的 `INSERT IGNORE` 做去重保护。
- 接入路径在触碰数据库之前，用 Bean Validation 与带版本的 JSON schema 校验信封。
- 分区维护与聚合是 ShedLock 下的定时任务；聚合在提交后读取事件，并按有界区间更新摘要表。
- 原始事件、摘要与批次各自有保留任务，组织可以缩短原始数据保留期而不丢失看板。
- 接入指标暴露批次大小、插入延迟、重复率与聚合滞后，供告警使用。

### 构建与质量

- `./mvnw verify` 运行单元测试、Testcontainers 集成测试、ArchUnit 与 JaCoCo；行覆盖率低于 80%、认证与网关包低于 90% 时构建失败。
- Spotless 应用 google-java-format，Maven Enforcer 锁定 Java 17 与 Maven 3.9，Failsafe 把集成测试与 Surefire 分开执行。
- `springdoc` 在测试阶段生成 `openapi.json`；CI 对比生成文件，漂移即失败。
- OWASP 依赖检查与容器扫描在安全 profile 中运行，不进入每次本地构建。
- Flyway 迁移只向前；回滚以新的向前迁移交付，绝不使用 down 脚本。

## Web 管理端开发方案

### 工程结构

```text
apps/admin-web/
  package.json
  vite.config.ts
  tsconfig.json
  index.html
  src/
    main.ts
    App.vue
    api/{client.ts,models.ts,users.ts,monitoring.ts}/
    api/generated/schema.d.ts
    components/{AppShell,PageHeader,EmptyState,ErrorState,StatusChip}.vue
    features/
      models/{views,components,queries.ts}/
      users/{views,components,queries.ts}/
      monitoring/{views,components,queries.ts}/
      auth/{views,queries.ts}/
    layouts/{DefaultLayout,AuthLayout}.vue
    plugins/{vuetify,pinia,router,i18n,query}.ts
    router/{index.ts,guards.ts}
    stores/{auth.ts,ui.ts}
    locales/{en.ts,zh.ts}
    styles/{tokens.css,global.css}
    types/env.d.ts
  tests/{unit,component}/
  public/
```

`apps/admin-web` 是 Vue 应用：`features` 按域垂直切分，`api/generated` 由代码生成器拥有，共享组件放在 `components`。

SPA 通过 `POST /api/admin/auth/login` 登录；Java 返回十五分钟访问令牌，并设置 HttpOnly、SameSite=Strict 的刷新 Cookie。访问令牌只在内存中，`401` 时通过 Cookie 刷新一次；不存在 BFF 或服务端会话存储。开发时 Vite 把 `/api` 代理到 Java，生产由 Nginx 提供静态构建并代理 `/api`。

### Vue 3 + Vuetify 约定

- 所有组件使用 `<script setup lang="ts">` 与 Composition API；评审拒绝 Options API 组件。
- Vuetify 4 提供布局（`v-app`、`v-navigation-drawer`、`v-app-bar`）、表单（`v-form` 加规则函数）与服务端表格（`v-data-table-server`）；Vuetify 3 文档不是本代码库的参考。
- 服务端状态使用 TanStack Query；Pinia 只存会话、主题与 UI 偏好，保证缓存 API 数据只有一个所有者。
- 功能按 `src/features/<name>` 垂直切分；跨功能引用走 `src/api` 或 `src/components`，绝不引用另一个功能的内部实现。
- 所有文案走 `vue-i18n` 的中英文词典，布局在 1280 px 与 1920 px 下都不出现横向滚动。

### Web 依赖

| 包 | 基线 | 用途 |
|---|---|---|
| `vue` | 3.5.46 | UI 框架 |
| `vuetify` | 4.3.5 | 组件库与主题 |
| `vite`、`@vitejs/plugin-vue` | 8.4.0、6.0.11 | 开发服务器与生产构建 |
| `typescript` | 5.9.x | 类型检查基线 |
| `vue-router` | 5.5.3 | 路由与守卫 |
| `pinia` | 4.1.0 | 会话与 UI 状态 |
| `@tanstack/vue-query` | 5.108.4 | 服务端状态缓存 |
| `axios` | 1.21.1 | 带拦截器的 HTTP 客户端 |
| `vee-validate`、`@vee-validate/zod` | 4.15.1 | 表单状态与 schema 校验 |
| `zod` | 3.25.x | 表单 schema，受 VeeValidate 适配器约束 |
| `echarts`、`vue-echarts` | 6.1.0、8.3.2 | 监控图表 |
| `vue-i18n` | 11.4.24 | 中英文词典 |
| `@mdi/font` | 7.4.47 | Vuetify 图标集 |
| `sass`、`vite-plugin-vuetify` | 1.108.2、2.1.3 | 主题编译与自动导入 |
| `openapi-typescript` | 7.13.0 | 生成的 API 类型 |
| `vitest`、`@vue/test-utils`、`msw`、`playwright`、`vue-tsc` | 5.1.2、2.6.0、3.0.8、1.65.1、3.3.14 | 单元、组件、Mock 与端到端测试 |

### 页面与功能

- 模型管理：供应商列表与编辑器、连通性测试、密钥轮换、目录表、访问规则与修订发布。
- 人员管理：服务端筛选的用户列表、组织树、角色分配、配额、MFA 重置与设备吊销。
- 监控：实时会话看板、会话时间线、token 与成本图表、工具失败率、遥测滞后与 CSV 导出。
- 认证：登录跳转、OIDC 回调、注销、会话过期处理，以及登录后返回原页面。
- 布局：导航抽屉、面包屑、语言切换、主题切换与全局错误提示条。
- 审计视图：管理变更与密钥轮换，展示操作者、目标与请求 ID。

### 状态、路由与 API

- 路由守卫在进入每个受保护路由前检查 Java 会话，并在登录后保留原目标路径。
- Axios 实例附加 Bearer token，在 `401` 时通过 HttpOnly Cookie 刷新一次，把 `application/problem+json` 转成带类型的错误，刷新失败后跳转登录。
- API 类型与路径常量来自 `openapi-typescript`；手写响应接口在评审中被拒绝。
- TanStack Query 的 key 按功能集中管理，每次变更只失效受影响的列表与详情 key。
- 加载、空数据与错误都是显式组件，表格与图表不会渲染含义不明的空白状态。

### 测试

- Vitest 与 Vue Test Utils 覆盖组件与 composable，API Mock 由 MSW 提供。
- Playwright 在 Compose 栈上覆盖登录、创建供应商、停用用户与监控下钻。
- SPA 对认证刷新、路由守卫与 problem-details 映射有单元测试；Java 拥有 API 契约与集成测试。
- 覆盖率门禁只排除生成代码；手写 API 适配器与守卫保持 80% 以上行覆盖。

## 目录与命名约定

- 服务端基础包为 `com.<company>.deepersonal.server`，第三段即 Maven 模块名；模块绝不 import 另一个模块的 `infrastructure` 包。
- Mapper XML 与 Flyway 迁移属于拥有该表的模块；迁移版本使用时间戳（`V20261128120000__...sql`），模块之间不会撞号。
- Vue feature 使用单数域切片（`models`、`users`、`monitoring`）；跨功能访问只走 `src/api` 或 `src/components`，绝不引用另一个 feature 的 `views` 或 `components`。
- `src/api/generated` 只由 `openapi-typescript` 写入；手改在评审中被拒绝，生成在 typecheck 之前运行。
- 包名为 `@deepersonal/admin-web`；服务端构件为 `server-parent` 聚合下的 `server-<module>`。

## 主题与视觉规范

分面契约由[管理端视觉主题](enterprise-admin-visual-theme.zh.md)与[客户端视觉主题](enterprise-client-visual-theme.zh.md)拥有；本节汇总管理端 token，客户端继承 DEEPERSONAL 的 `--dsw-*` 主题并通过客户端插件增加企业 chrome。

管理后台采用克制的企业级视觉语言，与 DEEPERSONAL 产品族一致，但不复用其 React 组件。信息密度优先：中性色表面、单一强调色、0.5 px 细分隔线，不使用装饰性渐变，强调靠字号与墨色而不是字重。默认浅色主题；深色主题可用，且每个新页面都必须验证。

| Token | 浅色 | 深色 | 用途 |
|---|---|---|---|
| `primary` | `#3457D5` | `#8AA4FF` | 主操作、选中态、链接 |
| `secondary` | `#5C6B84` | `#A0A9B7` | 次级操作、辅助文本 |
| `background` | `#F5F6F8` | `#0E1116` | 页面底色 |
| `surface` | `#FFFFFF` | `#161A21` | 卡片、表格、弹层 |
| `surface-variant` | `#EDF0F4` | `#1E242D` | 分区、表头、hover |
| `outline` | `#DCE1E8` | `#2A313C` | 0.5 px 分隔线与边框 |
| `on-surface` | `#1A1D23` | `#E7EAF0` | 主文本 |
| `on-surface-variant` | `#5F6B7A` | `#A0A9B7` | 次文本与标签 |
| `error` | `#C62828` | `#EF9A9A` | 错误与危险操作 |
| `warning` | `#B26A00` | `#FFCC80` | 警告 |
| `success` | `#2E7D32` | `#A5D6A7` | 成功态 |
| `info` | `#1565C0` | `#90CAF9` | 提示与辅助链接 |

色板是起始契约，不是写死的品牌：部署可以通过环境变量替换 `primary` 与 logo，所有组件消费 token，而不是字面值。

### 尺寸契约

| 维度 | 取值 | 用途 |
|---|---|---|
| 说明文字 | 12 px / 18 px / 400 | 辅助说明、时间戳、脚注 |
| 表格与详情 | 13 px / 20 px / 400 | 表格单元、描述、表单提示 |
| 正文 | 14 px / 22 px / 400 | 段落、对话框、导航 |
| 区块标题 | 16 px / 24 px / 500 | 卡片标题、对话框标题 |
| 页面标题 | 20 px / 28 px / 500 | 页面头部 |
| KPI | 24 px / 32 px / 500 | 看板数字 |
| 等宽 | 13 px / 20 px / 400 | ID、密钥、代码 |
| R0 | 0 | 与容器齐平的边、相邻表格单元、分裂控件 |
| R4 | 4 px | 行内代码、键帽、小徽标 |
| R8 | 8 px | 紧凑图标按钮、标签、紧凑菜单项 |
| R12 | 12 px | 按钮、输入框、选择器、导航行、标准菜单项 |
| R16 | 16 px | 菜单/气泡外层、代码块 |
| R20 | 20 px | 内容卡片、设置卡片 |
| R28 | 28 px | 对话框、主面板 |
| 中性细线 | 0.5 px | 卡片边框、分隔线、表格行线、图表网格 |
| 状态边框 | 1 px | 错误/警告/成功边框、虚线提示 |
| 焦点环 | 2 px，偏移 2 px | 所有可交互元素的键盘焦点 |

文本使用 `Inter`、`PingFang SC`、`Microsoft YaHei`、`system-ui` 与 `sans-serif`；代码与标识符使用 `JetBrains Mono`、`Cascadia Code`、`ui-monospace`。R0 是唯一的锐角：只用于与容器齐平的边、相邻表格单元与分裂控件，绝不用于独立按钮或卡片。中性细线在任何密度下都是 0.5 px；1 px 只用于状态色与虚线边框，2 px 只用于焦点环，避免状态和焦点被误读为被动分隔线。

### 布局与密度

- 顶栏 56 px，导航抽屉 240 px、折叠后 64 px，内容区最大宽度 1600 px，避免宽屏把表格拉成难以阅读的长行。
- 间距遵循 8 px 网格与 4 px 半步；表格行高 40 px，卡片内边距 24 px，页面内边距 24 px，1440 px 以上为 32 px。
- 表格使用服务端分页、粘性表头、数字右对齐与 `surface-variant` 行 hover；不使用斑马纹。
- 数字列使用等宽数字，日期通过同一个 formatter 渲染，保证表格与图表显示同一时区。

### 材质与线宽

- 卡片使用 0.5 px 中性边框且无阴影；只有菜单、气泡、对话框与浮层使用 elevation，其阴影已包含细线，不再叠加第二层边框。
- 深色模式使用近黑表面而不是纯黑，几何保持不变；图表从深色 token 重新渲染，而不是对浅色图做滤镜。
- 圆角默认使用普通圆弧；支持 `corner-shape` 的浏览器可应用 superellipse(1.5)，不支持的引擎保持同样尺寸并回退圆弧。
- 圆角、细线与字体值位于 Vuetify 主题与 CSS 变量中；功能组件消费变量，绝不写死像素值。

### 图标、图表与可访问性

- 图标来自 MDI outlined，行内 20 px、导航 24 px；纯图标控件必须有 tooltip 与 `aria-label`，不混用 filled 与 outlined。
- ECharts 消费由 token 生成的图主题：六色、色盲友好的系列色板，0.5 px 网格线，不使用渐变与 3D 效果。
- 文本满足 WCAG 2.1 AA 的 4.5:1，大字与控件满足 3:1，焦点环以 2 px 偏移清晰可见，所有可交互元素都可键盘到达。
- 对话框与菜单支持 Esc 关闭，表单错误通过 `aria-describedby` 关联，`prefers-reduced-motion` 下移除非必要过渡。

### 品牌与实现

- `VITE_BRAND_NAME`、`VITE_BRAND_LOGO`、`VITE_BRAND_PRIMARY` 配置部署品牌；默认是中性名称 "Enterprise Console"，而不是上游产品名。
- 产品可以描述为 built on DEEPERSONAL，但不得以暗示官方背书的方式使用 Deepersonal 名称或 logo，遵循仓库品牌规范。
- 明暗主题在 `src/plugins/vuetify.ts` 中定义一次；圆角、细线、字体在该文件映射为 CSS 变量，功能组件只消费变量。
- 主题变更需要 1280 px 与 1920 px 两种主题的截图；没有验证深色模式的新页面不算完成。

## 接口契约与代码生成

- Springdoc 从注解发布 OpenAPI 3.1，并在构建时产出 `server/openapi/openapi.json`。
- `pnpm run gen:api` 为管理端与客户端协议包运行 `openapi-typescript`，两端共享同一 schema。
- CI 重新生成 schema 与类型，任一已提交产物与源码不一致即失败。
- MSW handler 与 Playwright fixture 由同一 schema 派生，保证 Mock 载荷符合契约。
- 同一版本内允许新增字段；破坏性变更递增路径版本，并附弃用说明。

## 质量门禁

| 范围 | 工具 | 门禁 |
|---|---|---|
| 服务端格式 | Spotless、Maven Enforcer | `./mvnw verify` 在格式或依赖违规时失败 |
| 服务端测试 | JUnit 5、Testcontainers、WireMock、ArchUnit、JaCoCo | 行覆盖 80%，认证与网关 90% |
| Web 类型与风格 | `vue-tsc`、ESLint 10、Prettier 3 | `pnpm lint` 与 `pnpm typecheck` 通过 |
| Web 测试 | Vitest、Vue Test Utils、MSW、Playwright | 单测覆盖 80%，关键路径进入 e2e |
| 契约 | springdoc、openapi-typescript | 生成的 schema 与类型和提交一致 |
| 安全 | OWASP 依赖检查、Trivy、gitleaks、`pnpm audit` | 高危阻断合并 |

## 构建与联调

- `docker compose up -d mysql redis` 启动 MySQL 8.4 与可选的 Redis 实例。
- `./mvnw -pl server-app -am spring-boot:run` 以默认 profile 启动服务端。
- `pnpm --filter @deepersonal/admin-web dev` 在 Vite 上启动 Vuetify SPA；`/api` 代理到 Java。
- `pnpm deepersonal --profile enterprise` 以本地服务端启动客户端。
- 任何 controller 或 schema 变更后，先运行 `pnpm run gen:api` 再提交。

## 迭代计划

| 里程碑 | 服务端 | 管理后台 | 客户端 | 退出条件 |
|---|---|---|---|---|
| M0 脚手架 | 父 POM、common、app、Flyway 基线 | Vue 空壳、CI | 插件包、bundle 骨架 | 三端可在 Compose 上启动 |
| M1 身份 | 身份与目录模块、JWT、RBAC | 登录、用户、角色、设备 | 身份插件、登录门禁 | 登录、用户 CRUD 与客户端门禁通过 e2e |
| M2 模型 | 模型注册表、网关流式、配额 | 供应商与目录页面 | 目录与网关插件 | 真实供应商完成流式轮次 |
| M3 遥测 | 接入、幂等、聚合、保留 | 监控页面、时间线、导出 | 遥测插件、发件箱 | 事件五秒内可见；离线恢复通过 |
| M4 加固 | 审计导出、密钥轮换、压测 | 告警、看板、审计视图 | 钥匙串打包、升级测试 | 安全扫描与试点签收 |

每个里程碑只有在服务端契约、管理端页面、客户端插件与测试一起通过时才退出；任何客户端功能都不得早于其服务端契约上线。

## 风险与待决

- Spring Boot 4.2、MyBatis 4.1 与 springdoc 3.2 构成版本组；必须成套升级，并验证 OpenAPI 输出。
- 管理端 SPA 把访问令牌放在内存、刷新令牌放在 HttpOnly Cookie；SPA 非 same-origin 时，Java 只能对配置的管理端源允许凭据。
- Vuetify 4 与 Vuetify 3 在主题与组件 API 上存在差异；代码库锁定 4.x，不得混用 3.x 示例。
- SSE 终止于 Java；超时、心跳、取消与背压需要端到端测试，而不只是单元测试。
- MySQL 分区与聚合延迟取决于批量大小与索引选择；M3 退出前必须用遥测压测确定两者。
- `@napi-rs/keyring` 是原生模块，Electron 打包必须按平台重新编译并验证签名。
- TypeScript 5.9 是生态验证基线，Zod 3.25 受 VeeValidate 约束；两项升级都是独立评估的变更。
