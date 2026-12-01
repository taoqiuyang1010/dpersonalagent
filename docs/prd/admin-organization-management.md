# 管理端组织管理 PRD

| 项目 | 内容 |
|---|---|
| 产品 | Deepersonal 管理端 |
| 模块 | 组织管理 |
| 版本 | v0.1（MVP） |
| 状态 | 评审稿 |
| 日期 | 2026-12-01 |
| 关联页面 | 组织管理、人员管理、用户创建/编辑 |

## 0. 原型与交付物

- 可交互原型：[admin-organization-management-prototype.html](admin-organization-management-prototype.html)
- 总览图：[assets/organization-overview.png](assets/organization-overview.png)
- 新建部门：[assets/organization-dept-create.png](assets/organization-dept-create.png)
- 编辑用户：[assets/organization-user-edit.png](assets/organization-user-edit.png)
- 已实现页面：[assets/admin-organization-implemented.png](assets/admin-organization-implemented.png)

原型中的部门树、部门 CRUD、用户创建/编辑/删除、分配部门、添加已有成员均可点击操作，数据保存在浏览器内存中，刷新后重置。

实现状态（v0.2）：部门树、部门 CRUD、根部门改名、用户创建/编辑/删除/恢复、部门分配、按部门成员列表已接入管理端与后端接口。

## 1. 背景与目标

当前管理端只支持创建用户、修改用户状态和角色；组织仅有扁平的 `org` 租户记录，没有部门层级，也不能把人员分配到具体部门。

本模块要补齐：

1. 组织下部门的创建、编辑、删除。
2. 部门树浏览与部门下人员维护。
3. 保留现有用户创建能力，并增加用户删除、修改、分配部门。

**MVP 目标（可用且闭环）**

- 管理员能创建部门树，并对部门改名、调整上级、删除空部门。
- 管理员能把已有用户分配/调整到部门。
- 管理员能创建用户并直接指定部门。
- 管理员能修改用户基本信息、部门、状态，能删除用户。
- 所有操作完成后列表、部门人数、当前选中部门即时刷新。
- 所有写操作有成功反馈、失败原因和危险操作确认。

### 非目标

- 不实现多租户切换；管理端仍只管理当前登录管理员所属组织。
- 不实现组织本身（租户）的创建/删除。
- 不实现审批流、部门负责人审批、自动同步 LDAP/企业微信。
- 不实现复杂的数据权限矩阵；沿用当前管理员角色权限。
- 不实现用户批量导入（可作为后续版本）。

## 2. 用户与权限

| 角色 | 能力 |
|---|---|
| 组织管理员 | 当前组织内全部部门、人员管理 |
| 普通用户 | 不可进入管理端组织管理 |
| 超级管理员 | 与组织管理员相同，但可跨组织；MVP 保留现有登录与权限模型 |

约束：

- 所有查询和写入必须带 `org_id` 作用域。
- 管理员不能删除自己。
- 不能删除/停用最后一个可用的组织管理员。
- 部门删除只能删除空部门；有子部门或成员时必须先处理。

## 3. 信息架构

```text
管理端
└─ 组织管理
   ├─ 左侧：部门树
   │  ├─ 新建部门
   │  ├─ 编辑部门
   │  └─ 删除部门
   └─ 右侧：部门人员
      ├─ 搜索 / 状态筛选 / 包含子部门
      ├─ 新建用户（现有能力 + 部门）
      ├─ 添加已有成员
      ├─ 编辑用户（显示名、部门、状态、角色）
      ├─ 分配/调整部门
      └─ 删除用户
```

保留现有“人员管理”入口，作为组织管理的全局人员视图；组织管理下的人员列表是**按部门过滤**的同一份数据。

## 4. 页面与交互

### 4.1 组织管理页

布局：

- 顶部：页面标题“组织管理”、说明、刷新、新建部门。
- 左侧 280–320px：部门树面板。
  - 根节点“总部 / 当前组织”，不可删除。
  - 每个节点显示部门名称、人数；选中项高亮。
  - 节点悬浮操作：新增子部门、编辑、删除。
  - 支持全部展开/收起；MVP 默认全部展开。
- 右侧：选中部门的人员面板。
  - 面包屑：组织管理 / 总部 / 研发部。
  - 工具条：搜索账号/姓名、状态筛选、包含子部门开关、添加成员、新建用户。
  - 表格列：账号、姓名、状态、角色、部门、创建时间、操作。
  - 操作：编辑、分配部门、删除。
  - 分页；默认 20 条。
- 空状态：
  - 无子部门：“暂无子部门，创建第一个部门”。
  - 无成员：“该部门暂无成员，可添加已有成员或新建用户”。

### 4.2 新建/编辑部门

字段：

| 字段 | 必填 | 规则 |
|---|---|---|
| 部门名称 | 是 | 2–50 字符，同父级下不能重名 |
| 上级部门 | 是 | 默认当前选中部门；可改为其他部门；不能选择自己和自己的后代 |
| 部门编码 | 否 | 2–50，字母/数字/下划线/短横线；组织内唯一 |
| 排序 | 否 | 整数，默认 100；同级升序 |
| 状态 | 是 | 启用/停用；停用后不可再分配新成员，已有成员保留 |

编辑时若调整上级：

- 校验不能形成环。
- 保存后树刷新，选中节点保持。
- 若新上级被停用，禁止保存。

删除部门：

- 有子部门：阻止，提示“请先删除或移动子部门”。
- 有成员：阻止，提示“请先将成员移动到其他部门”。
- 根部门：不可删除。
- 删除确认弹窗展示部门名称和人数。

### 4.3 添加已有成员

- 入口：人员面板“添加成员”。
- 弹窗内搜索本组织用户（账号/姓名），支持多选。
- 显示用户当前部门；选择目标部门默认当前选中部门。
- 已在该部门的用户不可重复选择。
- 提交后：目标部门人数 +N，表格刷新；跨部门移动的记录写入操作日志。
- 取消不产生变更。

### 4.4 新建用户（保留现有功能）

现有字段保留：账号、显示名、初始密码、角色。

新增：

- **所属部门**：默认当前选中部门，必填。
- 提交成功后关闭弹窗、清空表单、刷新当前部门列表和部门人数。
- 账号重复、密码不足 8 位、角色为空等错误就地展示。

### 4.5 编辑用户

可修改：

- 显示名（必填，2–50）
- 所属部门（必填，不能选停用部门）
- 状态（启用/停用）
- 角色（复用现有角色编辑）

不可修改：

- 登录账号（避免破坏登录与历史数据）
- 创建时间

保存成功后刷新表格与部门人数。

### 4.6 删除用户

- 入口：行操作“删除”。
- 二次确认，展示账号与显示名。
- 校验：
  - 不能删除自己。
  - 不能删除最后一个可用的组织管理员。
- MVP 采用**软删除**：用户状态置为 `DELETED`，从默认列表隐藏，保留历史会话、用量与审计记录；账号不可再次创建（避免历史归属歧义）。
- 成功后刷新列表、部门人数，并提示“已删除”。

### 4.7 分配部门

- 可在用户行直接“分配部门”，也可在编辑弹窗修改。
- 弹窗展示当前部门，选择目标部门（仅启用部门）。
- 不允许选择停用部门；不允许跨组织。
- 提交后目标部门人数 +1，原部门人数 -1。

## 5. 数据模型

现有 `org` 保留为租户组织。新增部门表，并把用户关联到部门。

```sql
CREATE TABLE department (
  id           CHAR(36) NOT NULL,
  org_id       CHAR(36) NOT NULL,
  parent_id    CHAR(36) NULL,
  name         VARCHAR(50) NOT NULL,
  code         VARCHAR(50) NULL,
  sort_order   INT NOT NULL DEFAULT 100,
  status       VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
  created_at   TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at   TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  UNIQUE KEY uk_department_org_code (org_id, code),
  UNIQUE KEY uk_department_parent_name (org_id, parent_id, name),
  KEY idx_department_org_parent (org_id, parent_id),
  CONSTRAINT fk_department_org FOREIGN KEY (org_id) REFERENCES org (id),
  CONSTRAINT fk_department_parent FOREIGN KEY (parent_id) REFERENCES department (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

ALTER TABLE app_user
  ADD COLUMN department_id CHAR(36) NULL,
  ADD COLUMN deleted_at TIMESTAMP(6) NULL,
  ADD KEY idx_app_user_department (department_id),
  ADD CONSTRAINT fk_app_user_department FOREIGN KEY (department_id) REFERENCES department (id);

-- 初始化：为现有组织创建根部门，并把已有用户挂到根部门。
```

说明：

- 一个用户 MVP 只归属一个主部门；多部门兼职后续用关联表扩展。
- 根部门 `parent_id = NULL`，每个组织恰好一个根部门。
- `deleted_at` 用于软删除；`status` 仍用于启用/停用。
- 删除部门采用 `RESTRICT`，由服务层给出可操作错误。

## 6. API 设计

统一前缀 `/api/admin/v1`，沿用现有 Bearer JWT 与 ProblemDetail 错误格式。

### 部门

```http
GET    /departments/tree
POST   /departments
PUT    /departments/{id}
DELETE /departments/{id}
```

`GET /departments/tree` 返回：

```json
[
  {
    "id": "d-1",
    "name": "总部",
    "parentId": null,
    "status": "ACTIVE",
    "memberCount": 12,
    "children": [
      { "id": "d-2", "name": "研发部", "parentId": "d-1", "status": "ACTIVE", "memberCount": 5, "children": [] }
    ]
  }
]
```

`POST /departments` 请求：

```json
{ "name": "研发部", "parentId": "d-1", "code": "RD", "sortOrder": 100, "status": "ACTIVE" }
```

删除失败返回明确错误码/消息：

```text
DEPARTMENT_HAS_CHILDREN
DEPARTMENT_HAS_MEMBERS
DEPARTMENT_IS_ROOT
```

### 部门成员

```http
GET    /departments/{id}/users?query=&status=&includeDescendants=false&page=0&size=20
POST   /departments/{id}/users          { "userIds": ["u-1","u-2"] }
DELETE /departments/{id}/users/{userId}  // 将用户移回根部门
```

### 用户

```http
POST   /users                 // 现有创建，新增 departmentId
PUT    /users/{id}            // 显示名、departmentId、status、roleCodes
DELETE /users/{id}            // 软删除
PATCH  /users/{id}/status     // 保留现有
PUT    /users/{id}/roles      // 保留现有
```

`PUT /users/{id}` 请求：

```json
{ "displayName": "张三", "departmentId": "d-2", "status": "ACTIVE", "roleCodes": ["USER"] }
```

### 错误与并发

- 所有写操作校验 `org_id` 归属，越权返回 403/404。
- 部门改名/移动使用 `updatedAt` 做乐观锁；冲突返回 409，提示刷新后重试。
- 删除用户幂等：重复删除返回成功或 404，由前端按已删除处理。

## 7. 关键状态与反馈

| 场景 | 反馈 |
|---|---|
| 部门创建成功 | Toast“部门已创建”，树自动展开并选中新部门 |
| 部门保存失败 | 弹窗内错误文案，不关闭弹窗 |
| 删除有成员部门 | 阻止，提示“请先移动该部门下的 N 名成员” |
| 用户创建成功 | Toast，当前部门表格刷新 |
| 用户删除失败（最后一个管理员） | 阻止，指出原因 |
| 加载失败 | 面板错误态 + 重试按钮 |
| 无权限 | 403 页面/提示，不展示写按钮 |

## 8. 验收标准（P0）

1. 可创建一级、二级、三级部门；刷新页面后层级保持。
2. 可编辑部门名称、上级、编码、排序、状态；非法上级被拒绝。
3. 有子部门或有成员的部门不可删除；空部门可删除。
4. 可将已有用户添加到当前部门；重复添加被拒绝。
5. 可修改用户显示名、部门、状态、角色。
6. 可删除用户；删除后默认列表不可见，历史数据保留。
7. 不能删除自己或最后一个管理员。
8. 部门树人数、成员表格在每次写操作后自动刷新。
9. 所有危险操作均有二次确认。
10. 越权访问其他组织部门/用户返回 403/404。

## 9. 埋点与审计

记录以下管理操作：

```text
department.create / department.update / department.delete
user.create / user.update / user.assign_department / user.delete
```

字段：操作人、组织、对象 id、变更前后摘要、结果、时间。日志中不记录密码。

## 10. 发布与后续

MVP 先交付组织管理与人员维护闭环，随后可扩展：

- 部门负责人、部门成员多选
- 批量导入/导出
- 组织架构图视图
- 审批流与数据权限
- 用户恢复与账号合并
