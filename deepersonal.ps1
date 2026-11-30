# Launch the isolated Deepersonal development build.
# The installed DeepSeek Harness may have exported DEEPERSONAL_* variables into this
# shell; remove them before starting so no path or profile can leak across.
param(
  [Parameter(ValueFromRemainingArguments = $true)]
  [string[]]$Arguments
)

$ErrorActionPreference = 'Stop'

$legacyVariables = Get-ChildItem Env: | Where-Object {
  $_.Name -like 'DEEPERSONAL_*' -or $_.Name -like 'DEEPSEEK_*'
}
foreach ($variable in $legacyVariables) {
  Remove-Item "Env:$($variable.Name)" -ErrorAction SilentlyContinue
}

if (-not $env:DEEPERSONAL_HOME) {
  $env:DEEPERSONAL_HOME = 'D:\deepersonal-home'
}
if (-not $env:DEEPERSONAL_AGENTS_HOME) {
  $env:DEEPERSONAL_AGENTS_HOME = Join-Path $env:DEEPERSONAL_HOME 'agents'
}

$home = [System.IO.Path]::GetFullPath($env:DEEPERSONAL_HOME)
$legacyHome = [System.IO.Path]::GetFullPath((Join-Path $HOME '.deepersonal'))
if ($home.Equals($legacyHome, [System.StringComparison]::OrdinalIgnoreCase)) {
  throw "DEEPERSONAL_HOME must not point at the DeepSeek Harness home: $home"
}

$repo = Split-Path -Parent $MyInvocation.MyCommand.Path
Push-Location $repo
try {
  & node --import tsx/esm apps/cli/src/bin.ts @Arguments
  exit $LASTEXITCODE
} finally {
  Pop-Location
}
