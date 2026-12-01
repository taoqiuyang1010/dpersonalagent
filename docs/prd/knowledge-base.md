# 知识库功能 PRD

| 项目 | 内容 |
|---|---|
| 产品 | Deepersonal 智能体中台 |
| 模块 | 知识库 |
| 版本 | v0.1（MVP） |
| 状态 | 评审稿 |
| 日期 | 2026-12-01 |
| 关联页面 | 知识库管理、知识库详情、上传文档、编辑知识库 |

## 0. 原型与交付物

- 可交互原型：[knowledge-base-prototype.html](knowledge-base-prototype.html)
- 列表页：[assets/knowledge-base-overview.png](assets/knowledge-base-overview.png)
- 编辑知识库：[assets/knowledge-base-edit.png](assets/knowledge-base-edit.png)
- 知识库详情：[assets/knowledge-base-detail.png](assets/knowledge-base-detail.png)
- 上传文档：[assets/knowledge-base-upload.png](assets/knowledge-base-upload.png)

## 1. 背景与目标

智能体需要基于企业文档回答问题。当前用户没有统一入口上传、组织和授权文档，也没有对文档解析状态的可见性。

MVP 要完成：

1. 用户可创建多个知识库，按公开、组织、部门、个人四种范围共享。
2. 支持常见办公文档批量上传、解析、删除、重新解析。
3. 用户可查看每个文件的类型、大小、状态、更新时间和失败原因。
4. 知识库可按名称搜索，按共享范围筛选。
5. 权限与组织架构一致，用户只能看到自己有权访问的知识库和文件。
6. 为后续对话检索提供稳定的文档/分块数据。

### 非目标

- 不做在线文档协同编辑。
- 不做网页爬取、第三方云盘同步、企业微信/飞书文档同步（后续版本）。
- 不做知识图谱、人工标注和复杂 RAG 调参。
- 不在 MVP 做文档版本合并；同名文件按独立文件处理，可后续增加版本。
- 不实现跨租户共享。

## 2. 用户与权限

| 角色 | 能力 |
|---|---|
| 知识库所有者 | 编辑/删除知识库、上传/删除文件、修改共享范围 |
| 同部门成员 | 对“部门共享”知识库只读；可复制到自己的知识库 |
| 同组织成员 | 对“组织共享”知识库只读 |
| 所有登录用户 | 对“公开”知识库只读 |
| 组织管理员 | 可查看/管理本组织全部知识库 |
| 非授权用户 | 列表不可见，直接访问返回 403/404 |

规则：

- 新建知识库默认“私有”，所有者是当前用户。
- “公开”指当前租户内公开，不是互联网公开。
- 共享范围变更立即生效；已打开的详情页下一次请求按新权限判断。
- 删除知识库仅所有者/管理员可操作；删除后文件进入回收站保留 30 天（MVP 可只做二次确认后软删除）。

## 3. 信息架构

```text
智能体中台
└─ 核心功能
   └─ 知识库
      ├─ 知识库列表
      │  ├─ 筛选：全部 / 公开 / 组织 / 部门 / 个人
      │  ├─ 搜索知识库
      │  ├─ 新建知识库
      │  └─ 编辑 / 删除知识库
      └─ 知识库详情
         ├─ 文件列表
         ├─ 上传文档
         ├─ 搜索/筛选文件
         ├─ 删除、重新解析、下载
         └─ 查看解析失败原因
```

## 4. 页面与交互

### 4.1 知识库列表

顶部：

- 标题“知识库管理”
- 说明“管理和组织您的知识库文件”
- 右侧“新建知识库”主按钮

筛选：

```text
全部 / 公开 / 组织 / 部门 / 个人
```

- 默认“全部”。
- 筛选按知识库共享范围过滤，不是文件范围。
- 搜索框按知识库名称、说明模糊匹配。

卡片字段：

- 图标：公开/组织/部门/个人不同图标
- 知识库名称
- 文件数量
- 最近更新时间，显示相对时间（刚刚、N 分钟前、N 小时前、N 天前）
- 共享范围徽标（编辑弹窗中展示，列表可通过图标/筛选识别）
- 悬浮显示“编辑”“删除”操作

空状态：

```text
还没有知识库
创建第一个知识库，上传文档后即可让智能体基于它回答。
[新建知识库]
```

无筛选结果：

```text
没有符合条件的知识库
清除筛选
```

### 4.2 新建/编辑知识库

参考图二。

字段：

| 字段 | 必填 | 规则 |
|---|---|---|
| 知识库名称 | 是 | 2–50 字符，同一所有者下不能重名 |
| 说明 | 否 | 最多 500 字 |
| 租户 | 只读 | 当前租户，例如“体验中心” |
| 所属部门 | 只读/可选 | 默认当前用户部门；管理员可调整 |
| 共享范围 | 是 | 私有 / 部门共享 / 组织共享 / 公开 |
| 所有者 | 只读 | 当前用户；编辑时显示原所有者 |
| 高级设置 | 否 | 分段长度、重叠长度、解析语言；MVP 默认折叠 |

共享范围卡片：

```text
私有          仅自己可见
部门共享      同部门用户可见
组织共享      同组织用户可见
公开          当前租户所有用户可见
```

操作：

- 取消：关闭弹窗，不保存。
- 创建/更新：校验名称，成功后关闭弹窗并刷新列表。
- 编辑时名称、说明、共享范围可改；所有者不可改。
- 删除知识库需要二次确认，提示文件数量。

### 4.3 知识库详情

顶部：

- 返回知识库列表
- 知识库名称、说明、共享范围、文件总数
- 所有者/部门信息
- 上传文档按钮
- 更多操作：编辑知识库、删除知识库

文件列表列：

```text
文件名 / 类型 / 大小 / 状态 / 分块数 / 上传人 / 更新时间 / 操作
```

状态：

| 状态 | 含义 | 用户操作 |
|---|---|---|
| 上传中 | 文件正在传输 | 取消 |
| 解析中 | 正在提取文本/切分 | 等待 |
| 可用 | 已完成解析和索引 | 搜索、下载、删除 |
| 解析失败 | 不支持/损坏/超时 | 查看原因、重新解析 |
| 已删除 | 软删除 | 恢复（后续版本） |

操作：

- 搜索文件名。
- 按类型筛选（全部、文档、表格、演示、文本、图片）。
- 删除文件：二次确认。
- 重新解析：仅失败/可用文件；清空旧分块后重新执行。
- 下载原文件：仅所有者/管理员。

### 4.4 上传文档

入口：详情页“上传文档”。

交互：

- 点击选择文件，支持多选。
- 支持拖拽文件到上传区域。
- 每个文件显示文件名、大小、进度、状态。
- 上传成功后自动开始解析；解析完成刷新列表。
- 单个文件失败不影响其他文件。
- 超出大小/类型限制的文件在客户端直接拒绝，并说明原因。
- 支持取消正在上传/解析的文件。

支持格式（MVP）：

| 类别 | 扩展名 | 解析方式 |
|---|---|---|
| PDF | pdf | 文本层提取；扫描件后续 OCR |
| Word | docx | 段落/表格提取 |
| Excel | xlsx, xls, csv | 工作表转文本/表格 |
| PowerPoint | pptx | 幻灯片文本 |
| 纯文本 | txt, md, html, json | 直接读取/清洗 |
| 图片 | png, jpg, jpeg, webp | 后续 OCR；MVP 可只存原图并标记“不可检索” |

单文件上限 100 MB，单次最多 20 个文件；每个知识库建议不超过 5,000 个文件。

### 4.5 解析与失败处理

- 上传完成后进入异步解析任务。
- 解析成功：写入分块、向量索引，状态为“可用”。
- 解析失败：保留原文件，显示可读原因（文件损坏、加密、无文本、格式不支持、解析超时）。
- 可重试；重试前清理旧分块，避免重复检索。
- 密码保护/加密文档：提示“文档已加密，请解除密码后重新上传”。

## 5. 数据模型

```sql
CREATE TABLE knowledge_base (
  id            CHAR(36) NOT NULL,
  org_id        CHAR(36) NOT NULL,
  department_id CHAR(36) NULL,
  owner_id      CHAR(36) NOT NULL,
  name          VARCHAR(100) NOT NULL,
  description   VARCHAR(500) NULL,
  visibility    VARCHAR(20) NOT NULL, -- PRIVATE / DEPARTMENT / ORGANIZATION / PUBLIC
  status        VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
  created_at    TIMESTAMP(6) NOT NULL,
  updated_at    TIMESTAMP(6) NOT NULL,
  PRIMARY KEY (id),
  KEY idx_kb_org_visibility (org_id, visibility),
  KEY idx_kb_owner (owner_id),
  CONSTRAINT fk_kb_org FOREIGN KEY (org_id) REFERENCES org (id),
  CONSTRAINT fk_kb_owner FOREIGN KEY (owner_id) REFERENCES app_user (id)
);

CREATE TABLE knowledge_document (
  id            CHAR(36) NOT NULL,
  knowledge_base_id CHAR(36) NOT NULL,
  org_id        CHAR(36) NOT NULL,
  uploaded_by   CHAR(36) NOT NULL,
  file_name     VARCHAR(255) NOT NULL,
  mime_type     VARCHAR(128) NOT NULL,
  size_bytes    BIGINT NOT NULL,
  storage_key   VARCHAR(500) NOT NULL,
  status        VARCHAR(20) NOT NULL, -- UPLOADING / PARSING / READY / FAILED / DELETED
  chunk_count   INT NOT NULL DEFAULT 0,
  failure_reason VARCHAR(500) NULL,
  created_at    TIMESTAMP(6) NOT NULL,
  updated_at    TIMESTAMP(6) NOT NULL,
  PRIMARY KEY (id),
  KEY idx_document_kb (knowledge_base_id),
  CONSTRAINT fk_document_kb FOREIGN KEY (knowledge_base_id) REFERENCES knowledge_base (id)
);

CREATE TABLE knowledge_chunk (
  id            CHAR(36) NOT NULL,
  document_id   CHAR(36) NOT NULL,
  org_id        CHAR(36) NOT NULL,
  chunk_index   INT NOT NULL,
  content       MEDIUMTEXT NOT NULL,
  token_count   INT NOT NULL,
  embedding_ref VARCHAR(255) NULL,
  created_at    TIMESTAMP(6) NOT NULL,
  PRIMARY KEY (id),
  KEY idx_chunk_document (document_id),
  CONSTRAINT fk_chunk_document FOREIGN KEY (document_id) REFERENCES knowledge_document (id)
);
```

说明：

- 原文件存对象存储/本地加密目录，数据库只存 `storage_key`。
- `visibility` 只在知识库级；MVP 文件继承知识库权限。
- 软删除使用 `status=DELETED`，回收站后续实现。
- 向量存储在独立向量库/扩展表，`embedding_ref` 保存引用。

## 6. API 设计

前缀 `/api/v1/knowledge`，Bearer JWT，所有接口按 `org_id` 与权限过滤。

### 知识库

```http
GET    /bases?visibility=ALL|PUBLIC|ORGANIZATION|DEPARTMENT|PRIVATE&query=
POST   /bases
PUT    /bases/{id}
DELETE /bases/{id}
```

`POST /bases`：

```json
{
  "name": "RAgents客服",
  "description": "渠道运营相关的文档和资料",
  "departmentId": "d-2",
  "visibility": "ORGANIZATION"
}
```

### 文件

```http
GET    /bases/{id}/documents?query=&type=&status=&page=0&size=20
POST   /bases/{id}/documents/upload-url   // 返回预签名上传地址
POST   /bases/{id}/documents/{documentId}/complete
DELETE /bases/{id}/documents/{documentId}
POST   /bases/{id}/documents/{documentId}/reparse
GET    /bases/{id}/documents/{documentId}/download
```

上传流程：

1. 客户端请求 upload-url（文件名、大小、MIME）。
2. 直传对象存储/本地上传端点。
3. 调用 complete，创建解析任务。
4. 轮询或 SSE 获取上传/解析状态。
5. 状态 READY 后可用于对话检索。

错误码：

```text
KB_NAME_EXISTS
KB_FORBIDDEN
DOCUMENT_TYPE_UNSUPPORTED
DOCUMENT_TOO_LARGE
DOCUMENT_ENCRYPTED
DOCUMENT_PARSE_FAILED
DOCUMENT_LIMIT_EXCEEDED
```

## 7. 异常与边界

- 上传中断：保留临时文件，前端显示“重试”，24 小时清理。
- 同名文件：允许上传，作为独立文档；列表显示同名不同 id。
- 删除知识库：需二次确认；有解析任务时先取消任务再软删除。
- 权限变化：正在上传的文件按上传时权限校验，完成时再次校验。
- 多人同时编辑：`updated_at` 乐观锁，冲突提示刷新。
- 文件内容安全：服务端检查 MIME 与扩展名，拒绝可执行文件和超限文件；下载使用短期签名 URL。

## 8. 验收标准（P0）

1. 可创建知识库，四种共享范围可选，列表筛选正确。
2. 可编辑名称、说明、共享范围；名称重复时报错。
3. 可上传 PDF、DOCX、XLSX、PPTX、TXT、MD、CSV 至少各一个。
4. 上传过程显示进度，成功后状态从“解析中”变为“可用”。
5. 不支持的格式/超大文件被拒绝且给出具体原因。
6. 解析失败文件展示失败原因，可重新解析。
7. 文件可删除；删除后从列表消失，原文件按权限不可下载。
8. 不同共享范围下，其他用户只能看到自己被授权的知识库。
9. 知识库搜索与范围筛选组合正确。
10. 所有越权访问返回 403/404，不泄露其他租户数据。

## 9. 埋点

```text
knowledge_base.create / update / delete
knowledge_document.upload_start / upload_complete / parse_failed / delete / reparse
knowledge_base.open / search
```

字段：用户、组织、知识库 id、文档 id、文件类型、大小、结果、耗时；不记录文档正文。

## 10. 后续版本

- 回收站与恢复
- 文档版本与替换
- OCR/扫描件
- 网页/云盘同步
- 文档权限到文件级
- 知识库问答评测与引用回溯
- 文件夹与批量移动
