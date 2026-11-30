; Compile against the production directory transaction using a private payload and target.
Unicode true
RequestExecutionLevel user
SilentInstall silent
Name "Desktop directory replacement smoke"
OutFile "${OUTPUT_FILE}"
LoadLanguageFile "${NSISDIR}\Contrib\Language files\English.nlf"
LangString decompressionFailed ${LANG_ENGLISH} "Payload extraction failed"

!macro installApplicationFiles
  !insertmacro deepersonalExtractPayload "${PAYLOAD_FILE}"
!macroend
!ifdef SOURCE_DLL
  LoadLanguageFile "${NSISDIR}\Contrib\Language files\SimpChinese.nlf"
  !include "..\..\installer\strings.nsh"
  !define DEEPERSONAL_INSTALLER_LOG_DIR "${REPORT_DIR}"
  !include "..\..\scripts\installer.nsh"
!else
  !include "..\..\scripts\installer-directories.nsh"
!endif

Section
  InitPluginsDir
  FileOpen $0 "${TARGET_DIR}.plugin-dir.tmp" w
  FileWriteUTF16LE /BOM $0 "$PLUGINSDIR"
  FileClose $0
  Rename "${TARGET_DIR}.plugin-dir.tmp" "${TARGET_DIR}.plugin-dir"
  !ifdef SOURCE_DLL
    File "/oname=$PLUGINSDIR\window-frame.dll" "${SOURCE_DLL}"
  !endif
  StrCpy $INSTDIR "${TARGET_DIR}"
  !insertmacro deepersonalStageApplication
  !ifdef RESTORE_CONFLICT
    Rename $deepersonalFinalDirectory $deepersonalOldDirectory
    StrCpy $deepersonalOldMoved "1"
    CreateDirectory $deepersonalFinalDirectory
    FileOpen $0 "$deepersonalFinalDirectory\unrelated.txt" w
    FileWrite $0 "unrelated file"
    FileClose $0
    StrCpy $deepersonalDirectorySource $deepersonalNewDirectory
    StrCpy $deepersonalDirectoryDestination $deepersonalFinalDirectory
    !insertmacro deepersonalDirectoryOperation "$deepersonalDirectorySource" "$deepersonalDirectoryDestination" $deepersonalDirectoryError "promote"
    Call deepersonalRollbackDirectories
    !insertmacro deepersonalReportDirectoryFailure
    Rename $deepersonalFinalDirectory "${TARGET_DIR}.conflict"
    Call deepersonalCleanupDirectories
    SetErrorLevel 2
    Quit
  !endif
  !ifdef CANCELLED
    SetErrorLevel 2
    Call deepersonalCleanupDirectories
    Quit
  !endif
  !ifdef MISSING_STAGE
    ; A missing source makes the second rename fail after the old directory moved.
    RMDir /r "\\?\$deepersonalNewDirectory"
  !endif
  !ifdef LOCKED_STAGE
    System::Call 'kernel32::CreateFileW(w "$deepersonalNewDirectory\asset.txt", i 0x80000000, i 1, p 0, i 3, i 0, p 0) p.r9'
  !endif
  Call deepersonalPromoteDirectories
  IfErrors failed
  !insertmacro deepersonalFinishDirectories
  SetErrorLevel 0
  Quit
  failed:
  !ifdef LOCKED_STAGE
    System::Call 'kernel32::CloseHandle(p r9)'
    Call deepersonalCleanupDirectories
  !endif
  SetErrorLevel 2
  Quit
SectionEnd
