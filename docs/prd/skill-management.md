# SKILL 管理功能说明书

## 1. 目标

把当前“文件系统里的 SKILL.md”升级为可管理的企业能力库：

- 用户可以浏览、搜索、启用、测试 SKILL
- 管理员可以创建、编辑、发布、停用、删除组织 SKILL
- 支持草稿、版本、可见范围和调用策略
- 创建的 SKILL 能被桌面端智能会话直接发现和加载
- 保持与当前 `SKILL.md` 格式兼容，可导入/导出

## 2. 角色与权限

| 角色 | 权限 |
|---|---|
| 普通用户 | 查看组织已发布 SKILL；创建/编辑/删除自己的个人 SKILL；启用/停用自己可用的 SKILL |
| 部门管理员 | 管理本部门可见 SKILL（第二阶段） |
| 组织管理员 | 管理全部组织 SKILL；发布、停用、删除、查看使用情况 |

规则：

- 组织 SKILL 只有管理员可以发布和删除
- 个人 SKILL 只有所有者可以编辑和删除
- 已发布 SKILL 不允许直接改内容，必须创建新版本
- 被会话引用的 SKILL 不允许物理删除，只能停用/归档

## 3. 页面结构

```text
SKILL 管理
├─ 统计卡
│  ├─ 全部 SKILL
│  ├─ 已发布
│  ├─ 草稿
│  └─ 本周调用次数
├─ 工具栏
│  ├─ 搜索名称/描述
│  ├─ 来源筛选：全部 / 组织 / 个人
│  ├─ 状态筛选：全部 / 已发布 / 草稿 / 已停用
│  └─ 导入 SKILL / 新建 SKILL
├─ SKILL 列表
│  └─ 点击行打开右侧详情抽屉
└─ 详情抽屉
   ├─ 概览
   ├─ 指令内容
   ├─ 资源文件
   ├─ 版本记录
   ├─ 使用情况
   └─ 权限与调用方式
```

## 4. SKILL 字段

| 字段 | 必填 | 说明 |
|---|---|---|
| 名称 | 是 | kebab-case，例如 `quality-review`，创建后不可修改 |
| 显示名 | 是 | 用户看到的中文名 |
| 描述 | 是 | 给模型路由用的简短描述，建议 80 字以内 |
| 使用场景 | 否 | 什么时候应该调用该 SKILL |
| 分类 | 否 | 例如 质量、运维、合同、办公 |
| 可见范围 | 是 | 个人 / 部门 / 组织 |
| 调用方式 | 是 | 模型可调用 / 用户可调用，至少选一个 |
| 指令内容 | 是 | SKILL.md 正文 |
| 资源文件 | 否 | 脚本、模板、参考文档，随 SKILL 一起打包 |
| 状态 | 是 | 草稿 / 已发布 / 已停用 |
| 版本 | 自动 | 每次发布递增 |

## 5. 核心流程

### 5.1 新建 SKILL

```text
新建 SKILL
→ 填写名称、显示名、描述、可见范围、调用策略
→ 编辑 SKILL.md 指令
→ 可选上传资源文件
→ 保存草稿
→ 测试
→ 发布
```

发布后：

```text
写入 SKILL 库
→ 生成 SKILL.md
→ 同步到桌面端 SKILL 目录或托管 skill provider
→ ctx.skills 自动发现
→ 新会话可加载
```

### 5.2 编辑与版本

- 已发布 SKILL 点击“编辑”时，自动创建新草稿版本
- 当前线上版本继续可用
- 发布新版本后，当前版本切换
- 历史版本可查看、对比、回滚
- 回滚本质是发布一个基于历史内容的新版本

### 5.3 导入 SKILL

支持：

- 上传 `.zip`，要求包含 `SKILL.md`
- 上传单个 `SKILL.md`
- 从文件夹拖入

导入时校验：

- 名称合法且不冲突
- frontmatter 必需字段
- 文件总大小限制
- 资源文件路径安全，不允许 `..`

### 5.4 启用/停用

- 停用后不再出现在模型和用户 SKILL 目录
- 已存在的会话不再加载该 SKILL
- 可重新启用

### 5.5 测试

详情抽屉提供“测试”：

```text
选择测试问题
→ 在临时会话中加载该 SKILL
→ 返回模型回答
→ 不写入正式会话
```

### 5.6 删除

- 草稿可直接删除
- 已发布 SKILL 只能先停用或归档
- 被引用过的 SKILL 保留版本和使用记录

## 6. 校验规则

- 名称：`^[a-z0-9]+(?:-[a-z0-9]+)*$`，组织内唯一
- 显示名：2–100 字
- 描述：1–500 字
- 指令正文：1–100,000 字
- 资源文件：单文件 ≤ 20 MB，总大小 ≤ 100 MB
- 至少一个调用方式为真
- 组织 SKILL 必须选择可见范围
- 已发布版本不可修改，只能新建版本

## 7. 数据模型建议

```sql
skill_definition (
  id, org_id, owner_id, department_id,
  name, display_name, description, when_to_use, category,
  visibility, status, model_invocable, user_invocable,
  current_version, created_at, updated_at
)

skill_version (
  id, skill_id, version, content, files_manifest,
  changelog, status, created_by, published_at
)

skill_assignment (
  id, skill_id, subject_type, subject_id
)

skill_usage_event (
  id, org_id, skill_id, user_id, session_id,
  action, created_at
)
```

资源文件建议存放：

```text
<DEEPERSONAL_HOME>/skill-library/<skill-id>/<version>/
```

通过托管 skill provider 暴露给 `ctx.skills`，不直接依赖用户目录。

## 8. API 建议

```http
GET    /api/admin/v1/skills
POST   /api/admin/v1/skills
GET    /api/admin/v1/skills/{id}
PUT    /api/admin/v1/skills/{id}
DELETE /api/admin/v1/skills/{id}
POST   /api/admin/v1/skills/{id}/publish
POST   /api/admin/v1/skills/{id}/disable
POST   /api/admin/v1/skills/{id}/duplicate
GET    /api/admin/v1/skills/{id}/versions
POST   /api/admin/v1/skills/{id}/rollback
POST   /api/admin/v1/skills/import
GET    /api/admin/v1/skills/{id}/export
POST   /api/admin/v1/skills/{id}/test
```

桌面端读取：

```http
GET /api/v1/skills
GET /api/v1/skills/{name}
```

## 9. 空状态与异常

- 无 SKILL：
  ```text
  还没有 SKILL。
  创建一个可复用的能力，或从文件导入。
  ```
- 搜索无结果：显示“没有匹配的 SKILL”
- 文件损坏：显示具体文件与原因
- 名称冲突：提示已存在同名 SKILL
- 发布失败：保留草稿并显示原因

## 10. 第一阶段范围

必须做：

- 列表、搜索、状态筛选
- 新建/编辑草稿
- 发布/停用
- 详情抽屉
- 个人/组织可见范围
- SKILL.md 导入导出
- 模型/用户调用开关

第二阶段：

- 部门级管理
- 版本 diff
- 使用趋势
- 测试沙箱
- SKILL 市场/模板

## 11. 待确认

1. SKILL 是放在**管理后台**，还是放在**桌面端侧栏的 SKILL管理**？
   当前桌面侧栏已有入口，建议以桌面端为主，管理后台做组织级治理。
2. 组织 SKILL 是否需要对部门/角色授权，还是所有员工可见？
3. 资源文件是否第一阶段就支持？
4. 发布后是否需要管理员审核，还是创建者可直接发布？
5. 是否保留从本地文件夹直接发现 SKILL 的能力？
