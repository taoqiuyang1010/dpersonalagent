# Log in to the Java API and export the three values the enterprise overlay reads.
# The access token lives only in this process and its child deepersonal process.
param(
  [string]$Server = 'http://localhost:8080',
  [string]$Login = 'admin',
  [string]$Password = $env:DEEPERSONAL_ENTERPRISE_PASSWORD
)

$ErrorActionPreference = 'Stop'
if (-not $Password) {
  throw 'Set DEEPERSONAL_ENTERPRISE_PASSWORD or pass -Password.'
}

$tokenResponse = Invoke-RestMethod -Method Post `
  -Uri "$Server/api/v1/auth/login" `
  -ContentType 'application/json' `
  -Body (@{ login = $Login; password = $Password } | ConvertTo-Json)

$headers = @{ Authorization = "Bearer $($tokenResponse.accessToken)" }
$modelsResponse = Invoke-WebRequest -Uri "$Server/api/v1/client/models" -Headers $headers -UseBasicParsing
$parsedModels = $modelsResponse.Content | ConvertFrom-Json
# Windows PowerShell 5.1 wraps a JSON array in a value/Count object.
$models = if ($parsedModels.PSObject.Properties.Name -contains 'value') {
  @($parsedModels.value)
} else {
  @($parsedModels)
}
if ($models.Count -eq 0) {
  throw 'No model is visible to this user. Check model state and access rules.'
}

$env:DEEPERSONAL_ENTERPRISE_SERVER_URL = $Server
$env:DEEPERSONAL_ENTERPRISE_LOGIN = $Login
$env:DEEPERSONAL_ENTERPRISE_PASSWORD = $Password
$env:DEEPERSONAL_ENTERPRISE_BASE_URL = "$Server/v1"
$env:DEEPERSONAL_ENTERPRISE_TOKEN = $tokenResponse.accessToken
$env:DEEPERSONAL_ENTERPRISE_MODEL_ID = $models[0].id

$modelConfigs = @()
foreach ($model in $models) {
  $modelConfigs += [pscustomobject]@{
    id = $model.id
    name = $model.displayName
    contextWindow = $model.contextWindow
    maxTokens = $model.maxOutputTokens
    input = @('text')
  }
}
$modelJson = ConvertTo-Json -InputObject $modelConfigs -Depth 6 -Compress
if (-not $modelJson.TrimStart().StartsWith('[')) { $modelJson = "[$modelJson]" }
$env:DEEPERSONAL_ENTERPRISE_MODELS = $modelJson

Write-Host "Enterprise client configured:"
Write-Host "  server: $Server"
Write-Host "  models: $($models.Count) visible; default $($models[0].displayName)"
Write-Host '  auth:   enterprise-auth logs in and refreshes the token'
