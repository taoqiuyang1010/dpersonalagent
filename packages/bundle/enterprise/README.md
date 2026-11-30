---
description: "The enterprise client bundle that routes deepersonal model calls through the Java gateway, for users and maintainers connecting a client to the control plane."
kind: "package-bundle"
---

# @deepersonal/enterprise

English | [中文](README.zh.md)

## Summary

Route deepersonal model calls through the Java enterprise gateway. The bundle overrides
the base `llm-pi-ai` row with an `openai-completions` route, switches the
default agent model to that route, and mounts `enterprise-auth` to log in,
publish the access token through the credential seam, and refresh it before
expiry.

## Use this package

### Install

The bundle assumes a base-backed profile: `deepersonal-base` already mounts the
`llm-pi-ai` row this patch overrides.

From this workspace:

```powershell
deepersonal plugin add D:\deepersonal\packages\bundle\enterprise
```

Then set these environment values before launching:

- `DEEPERSONAL_ENTERPRISE_SERVER_URL` — Java server root without `/v1`
- `DEEPERSONAL_ENTERPRISE_LOGIN` — client login
- `DEEPERSONAL_ENTERPRISE_PASSWORD` — client password, read once at startup
- `DEEPERSONAL_ENTERPRISE_BASE_URL` — Java gateway root including `/v1`
- `DEEPERSONAL_ENTERPRISE_MODEL_ID` — the default catalog model id
- `DEEPERSONAL_ENTERPRISE_MODELS` — JSON array of every visible catalog model

`login.ps1` fills `DEEPERSONAL_ENTERPRISE_MODELS` from `/api/v1/client/models`, so the
pi-ai route advertises all models the user may use.

`enterprise-auth` writes `DEEPERSONAL_ENTERPRISE_TOKEN` into the credential store; the
pi-ai route reads that reference per request.

### Run locally

```powershell
Set-ExecutionPolicy -Scope Process Bypass
. .\deploy\deepersonal\login.ps1 -Login admin -Password admin123
deepersonal --profile headless "Reply with one short sentence."
```

## Known Limitations and Deferred Work

- The password stays in the launching process environment for the life of the process.
- The `headless` profile disables the credentials service; use Web/Desktop or enable `credentials` for automatic token publication.
- The visible model list is frozen at login; rerun `login.ps1` after catalog changes.
- The Java gateway must support `POST /v1/chat/completions` with SSE.
