---
description: "The enterprise client bundle that routes dsh model calls through the Java gateway, for users and maintainers connecting a client to the control plane."
kind: "package-bundle"
---

# @deepseek-ai/dsh-enterprise

English | [中文](README.zh.md)

## Summary

Route dsh model calls through the Java enterprise gateway. The bundle overrides
the base `llm-pi-ai` row with an `openai-completions` route, switches the
default agent model to that route, and mounts `enterprise-auth` to log in,
publish the access token through the credential seam, and refresh it before
expiry.

## Use this package

### Install

The bundle assumes a base-backed profile: `dsh-base` already mounts the
`llm-pi-ai` row this patch overrides.

From this workspace:

```powershell
dsh plugin add D:\deepseek-harness\packages\bundle\enterprise
```

Then set these environment values before launching:

- `DSH_ENTERPRISE_SERVER_URL` — Java server root without `/v1`
- `DSH_ENTERPRISE_LOGIN` — client login
- `DSH_ENTERPRISE_PASSWORD` — client password, read once at startup
- `DSH_ENTERPRISE_BASE_URL` — Java gateway root including `/v1`
- `DSH_ENTERPRISE_MODEL_ID` — the default catalog model id
- `DSH_ENTERPRISE_MODELS` — JSON array of every visible catalog model

`login.ps1` fills `DSH_ENTERPRISE_MODELS` from `/api/v1/client/models`, so the
pi-ai route advertises all models the user may use.

`enterprise-auth` writes `DSH_ENTERPRISE_TOKEN` into the credential store; the
pi-ai route reads that reference per request.

### Run locally

```powershell
Set-ExecutionPolicy -Scope Process Bypass
. .\deploy\dsh\login.ps1 -Login admin -Password admin123
dsh --profile headless "Reply with one short sentence."
```

## Known Limitations and Deferred Work

- The password stays in the launching process environment for the life of the process.
- The `headless` profile disables the credentials service; use Web/Desktop or enable `credentials` for automatic token publication.
- The visible model list is frozen at login; rerun `login.ps1` after catalog changes.
- The Java gateway must support `POST /v1/chat/completions` with SSE.
