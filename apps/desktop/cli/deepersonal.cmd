@echo off
setlocal DisableDelayedExpansion
set "ELECTRON_RUN_AS_NODE=1"
"%~dp0..\..\..\..\Deepersonal.exe" --expose-internals "%~dp0..\..\..\app.asar\deepersonal\node_modules\@deepersonal\desktop-host\lib\cli.js" %*
exit /b %errorlevel%
