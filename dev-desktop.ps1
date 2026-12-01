# Launch the desktop development build without installing pnpm globally.
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $root

$node = $null
$pnpm = $null
$commandNode = Get-Command node.exe -ErrorAction SilentlyContinue
if ($commandNode) { $node = $commandNode.Source }

$commandPnpm = Get-Command pnpm.cmd -ErrorAction SilentlyContinue
if (-not $commandPnpm) { $commandPnpm = Get-Command pnpm.exe -ErrorAction SilentlyContinue }
if ($commandPnpm) { $pnpm = $commandPnpm.Source }

$runtimeRoot = Join-Path $env:USERPROFILE '.dsh\dsh-runtimes\dsh-primary-runtime\dependencies'
if (-not $node) {
  $candidate = Join-Path $runtimeRoot 'node\bin\node.exe'
  if (Test-Path $candidate) { $node = $candidate }
}
if (-not $pnpm) {
  $candidate = Join-Path $runtimeRoot 'pnpm\bin\pnpm.mjs'
  if (Test-Path $candidate) { $pnpm = $candidate }
}

if (-not $node) { throw 'Node.js was not found. Add node to PATH or install the Deepersonal runtime.' }
if (-not $pnpm) { throw 'pnpm was not found. Add pnpm to PATH or install the Deepersonal runtime.' }

# Nested package scripts call bare `pnpm` and `node`; expose both to child processes.
$nodeDir = Split-Path -Parent $node
$shimDir = Join-Path $root '.dev-bin'
New-Item -ItemType Directory -Force -Path $shimDir | Out-Null
if ($pnpm.EndsWith('.mjs')) {
  $pnpmShim = Join-Path $shimDir 'pnpm.cmd'
  Set-Content -Path $pnpmShim -Encoding ASCII -Value "@echo off`r`n`"$node`" `"$pnpm`" %*`r`n"
} else {
  $shimDir = Split-Path -Parent $pnpm
}
$env:Path = "$nodeDir;$shimDir;$env:Path"

# The packaged Electron dist is complete even when the package-local binary is absent.
$electronDist = Join-Path $root 'apps\desktop\.desktop-build\targets\win-x64\electron'
if (Test-Path (Join-Path $electronDist 'electron.exe')) {
  $env:ELECTRON_OVERRIDE_DIST_PATH = $electronDist
}

Write-Host "Using Node: $node"
Write-Host "Using pnpm: $pnpm"
if ($pnpm.EndsWith('.mjs')) {
  & $node $pnpm run dev:desktop:quick
} else {
  & $pnpm run dev:desktop:quick
}
exit $LASTEXITCODE
