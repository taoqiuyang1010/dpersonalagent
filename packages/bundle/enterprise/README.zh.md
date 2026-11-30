---
description: "企业客户端组合包：把 deepersonal 模型调用接到 Java 网关，面向连接控制面的用户与维护者。"
kind: "package-bundle"
---

# @deepersonal/enterprise

[English](README.md) | 中文

## 概述

把 deepersonal 的模型调用接到 Java 企业网关。组合包覆盖基础层 `llm-pi-ai` 配置，增加一条
`openai-completions` 路由，把默认 Agent 模型切到该路由，并挂载 `enterprise-auth`：
它负责登录、把访问令牌写入凭据服务，并在过期前刷新。

## 使用本包

### 安装

本组合包假设使用基于 `deepersonal-base` 的 profile：基础层已经挂载了本 patch 要覆盖的
`llm-pi-ai` 行。

在当前工作区执行：

```powershell
deepersonal plugin add D:\deepersonal\packages\bundle\enterprise
```

启动前设置这些环境变量：

- `DEEPERSONAL_ENTERPRISE_SERVER_URL`：Java 服务端根地址，不含 `/v1`
- `DEEPERSONAL_ENTERPRISE_LOGIN`：客户端登录名
- `DEEPERSONAL_ENTERPRISE_PASSWORD`：客户端密码，启动时读取一次
- `DEEPERSONAL_ENTERPRISE_BASE_URL`：Java 网关根地址，包含 `/v1`
- `DEEPERSONAL_ENTERPRISE_MODEL_ID`：默认模型目录 ID
- `DEEPERSONAL_ENTERPRISE_MODELS`：全部可见模型的 JSON 数组

`login.ps1` 从 `/api/v1/client/models` 生成 `DEEPERSONAL_ENTERPRISE_MODELS`，因此 pi-ai 路由
会广告该用户可用的全部模型。

`enterprise-auth` 会把 `DEEPERSONAL_ENTERPRISE_TOKEN` 写入凭据存储；pi-ai 路由在每次请求时
读取该引用。

### 本地运行

```powershell
Set-ExecutionPolicy -Scope Process Bypass
. .\deploy\deepersonal\login.ps1 -Login admin -Password admin123
deepersonal --profile headless "Reply with one short sentence."
```

## 已知限制与后续工作

- 密码会留在启动进程的环境变量中，直到进程结束。
- `headless` profile 会关闭凭据服务；自动写入令牌需要 Web/Desktop，或在该 profile 中启用 `credentials`。
- 可见模型列表在登录时冻结；目录变化后需重跑 `login.ps1`。
- Java 网关必须支持带 SSE 的 `POST /v1/chat/completions`。
