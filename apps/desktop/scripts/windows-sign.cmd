@echo off
setlocal DisableDelayedExpansion
set "signTool=%DEEPERSONAL_DESKTOP_WINDOWS_SIGNTOOL%"
set "certificateFile=%DEEPERSONAL_DESKTOP_WINDOWS_CER_FILE%"
set "tokenPin=%DEEPERSONAL_DESKTOP_WINDOWS_TOKEN_PIN%"
set "keyContainer=%DEEPERSONAL_DESKTOP_WINDOWS_KEY_CONTAINER%"
set "targetFile=%DEEPERSONAL_DESKTOP_WINDOWS_SIGN_TARGET%"
set "appendSignature="
if "%DEEPERSONAL_DESKTOP_WINDOWS_SIGN_APPEND%"=="1" set "appendSignature=/as"
set "DEEPERSONAL_DESKTOP_WINDOWS_SIGNTOOL="
set "DEEPERSONAL_DESKTOP_WINDOWS_CER_FILE="
set "DEEPERSONAL_DESKTOP_WINDOWS_TOKEN_PIN="
set "DEEPERSONAL_DESKTOP_WINDOWS_KEY_CONTAINER="
set "DEEPERSONAL_DESKTOP_WINDOWS_SIGN_TARGET="
set "DEEPERSONAL_DESKTOP_WINDOWS_SIGN_APPEND="
set "signTool=" & set "certificateFile=" & set "tokenPin=" & set "keyContainer=" & set "targetFile=" & set "appendSignature=" & "%signTool%" sign /v /fd sha256 /f "%certificateFile%" /kc "[{{%tokenPin%}}]=%keyContainer%" /csp "eToken Base Cryptographic Provider" %appendSignature% "%targetFile%"
exit /b %errorlevel%
