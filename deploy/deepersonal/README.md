# Enterprise deepersonal client overlay

This directory connects a deepersonal process to the Java gateway through the existing
`llm-pi-ai` adapter, using its `openai-completions` protocol. No custom client
wire adapter is required for the first integration.

## Prerequisites

- The Java server is running with a reachable model and an API key.
- The model is visible to the selected user through `GET /api/v1/client/models`.
- The installed deepersonal CLI is available.

## Run

```powershell
# In the repository root, with the Java server on :8080
Set-ExecutionPolicy -Scope Process Bypass
. .\deploy\deepersonal\login.ps1 -Login admin -Password admin123
deepersonal --profile headless `
  --patch .\deploy\deepersonal\enterprise.overlay.yml `
  "Use the enterprise model to reply with one short sentence."
```

Dot-source the script (`. .\login.ps1`) so its environment variables stay in
the current shell. The execution-policy line applies only to the current
process.

`login.ps1` sets:

- `DEEPERSONAL_ENTERPRISE_SERVER_URL=http://localhost:8080`
- `DEEPERSONAL_ENTERPRISE_LOGIN` and `DEEPERSONAL_ENTERPRISE_PASSWORD`
- `DEEPERSONAL_ENTERPRISE_BASE_URL=http://localhost:8080/v1`
- `DEEPERSONAL_ENTERPRISE_TOKEN=<15-minute access token>` (fallback; `enterprise-auth` replaces it)
- `DEEPERSONAL_ENTERPRISE_MODEL_ID=<default catalog model id>`
- `DEEPERSONAL_ENTERPRISE_MODELS=<JSON array of every visible model>`

The bundle mounts `enterprise-auth`, which logs in with the exported credentials,
writes the access token through the credential seam, and refreshes it before
expiry. The token never enters the overlay file.

## Limits

- The password stays in the launching process environment.
- The `headless` profile disables the credentials service; use Web/Desktop or
  enable `credentials` in a test overlay.
- The visible model list is frozen at login; rerun `login.ps1` after catalog changes.
- The overlay is a local `--patch` file, not an installed bundle.
