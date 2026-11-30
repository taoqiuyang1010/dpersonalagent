!include "LogicLib.nsh"

Var deepersonalFinalDirectory
Var deepersonalNewDirectory
Var deepersonalOldDirectory
Var deepersonalOldMoved
Var deepersonalNewMoved
Var deepersonalDirectoryError
Var deepersonalDirectorySource
Var deepersonalDirectoryDestination
Var deepersonalRestoreError
Var deepersonalDirectoryLogDirectory
Var deepersonalRecoveryStopped

; MoveFileEx preserves the destination and exposes the Windows error before rollback changes it.
; Open files inside a directory can make its rename return access denied (5).
!macro deepersonalDirectoryOperation SOURCE DESTINATION RESULT PHASE
  Push $0
  Push $1
  Push $2
  StrCpy $0 0
  ${Do}
    ${If} "${DESTINATION}" == ""
      System::Call 'kernel32::RemoveDirectoryW(w "${SOURCE}") i.r1 ?e'
    ${Else}
      System::Call 'kernel32::MoveFileExW(w "${SOURCE}", w "${DESTINATION}", i 0) i.r1 ?e'
    ${EndIf}
    Pop ${RESULT}
    ${If} "${DESTINATION}" == ""
      ${If} ${RESULT} == 2
      ${OrIf} ${RESULT} == 3
        StrCpy $1 1
      ${EndIf}
    ${EndIf}
    ${If} $1 != 0
      StrCpy ${RESULT} 0
      ${ExitDo}
    ${EndIf}
    ClearErrors
    FileOpen $2 "$PLUGINSDIR\directory-operations.log" a
    ${IfNot} ${Errors}
      FileSeek $2 0 END
      FileWrite $2 "${PHASE}: Windows error: ${RESULT}$\r$\n"
      FileClose $2
    ${EndIf}
    ${If} ${RESULT} != 5
    ${AndIf} ${RESULT} != 32
    ${AndIf} ${RESULT} != 33
      ${ExitDo}
    ${EndIf}
    IntOp $0 $0 + 1
    ${If} $0 >= 10
      ${ExitDo}
    ${EndIf}
    IntOp $1 $0 * 250
    Sleep $1
  ${Loop}
  Pop $2
  Pop $1
  Pop $0
!macroend

!macro deepersonalReportDirectoryFailure
  ${If} $deepersonalRestoreError != 0
    StrCpy $deepersonalRecoveryStopped "1"
  ${EndIf}
  !ifmacrodef customInstallerDirectoryFailed
    !insertmacro customInstallerDirectoryFailed
  !else
    DetailPrint "Directory operation failed ($deepersonalDirectoryError): $deepersonalDirectorySource -> $deepersonalDirectoryDestination; restore error: $deepersonalRestoreError"
  !endif
!macroend

!macro deepersonalExtractPayload FILE
  !ifmacrodef customInstallerExtract
    !insertmacro customInstallerExtract "${FILE}"
  !else
    nsExec::ExecToStack '"$PLUGINSDIR\deepersonal-7za.exe" x -y -bd -bb0 "-o$INSTDIR" "${FILE}"'
    Pop $R0
    Pop $R1
  !endif
  ${If} $R0 != 0
    DetailPrint $R1
    Call deepersonalRollbackDirectories
    !ifmacrodef customInstallerExtractFailed
      !insertmacro customInstallerExtractFailed "${FILE}"
    !else
      MessageBox MB_OK|MB_ICONEXCLAMATION "$(decompressionFailed)" /SD IDOK
    !endif
    SetErrorLevel 2
    Quit
  ${EndIf}
!macroend

!macro deepersonalStageApplication
  !ifdef DEEPERSONAL_INSTALLER_LOG_DIR
    ; electron-builder defines the cache name after including our function bodies, before this section expands.
    StrCpy $deepersonalDirectoryLogDirectory "${DEEPERSONAL_INSTALLER_LOG_DIR}"
  !endif
  StrCpy $deepersonalFinalDirectory $INSTDIR
  System::Call 'ole32::CoCreateGuid(g .r0) i .r1'
  ${If} $1 != 0
    SetErrorLevel 2
    Quit
  ${EndIf}
  StrCpy $deepersonalNewDirectory "$INSTDIR.new-$0"
  StrCpy $deepersonalOldDirectory "$INSTDIR.old-$0"
  StrCpy $deepersonalOldMoved ""
  StrCpy $deepersonalNewMoved ""
  StrCpy $deepersonalDirectoryError 0
  StrCpy $deepersonalRestoreError 0
  StrCpy $deepersonalRecoveryStopped ""
  ClearErrors
  CreateDirectory $deepersonalNewDirectory
  ${If} ${Errors}
    SetErrorLevel 2
    Quit
  ${EndIf}
  File /oname=$PLUGINSDIR\deepersonal-7za.exe "${DEEPERSONAL_SEVENZIP_PATH}"
  StrCpy $INSTDIR $deepersonalNewDirectory
  SetOutPath $INSTDIR
  !insertmacro installApplicationFiles
  !ifdef DEEPERSONAL_SEVENZIP_LICENSE_DIR
    File /oname=7zip-installer-LICENSE.txt "${DEEPERSONAL_SEVENZIP_LICENSE_DIR}\LICENSE.txt"
    File /oname=7zip-installer-COPYING.txt "${DEEPERSONAL_SEVENZIP_LICENSE_DIR}\COPYING"
  !endif
  !ifdef UNINSTALLER_ICON
    File /oname=uninstallerIcon.ico "${UNINSTALLER_ICON}"
  !endif
  StrCpy $INSTDIR $deepersonalFinalDirectory
  SetOutPath $PLUGINSDIR
!macroend

Function .onGUIEnd
  Call deepersonalCleanupDirectories
FunctionEnd

Function deepersonalCleanupDirectories
  ${If} $deepersonalRecoveryStopped == "1"
    Return
  ${EndIf}
  ${If} $deepersonalFinalDirectory != ""
    Call deepersonalRollbackDirectories
  ${EndIf}
FunctionEnd

; Only directories created or renamed by this installer are removed during rollback.
Function deepersonalRollbackDirectories
  SetOutPath $PLUGINSDIR
  ${If} $deepersonalNewMoved == "1"
    RMDir /r "\\?\$deepersonalFinalDirectory"
    StrCpy $deepersonalNewMoved ""
  ${EndIf}
  ${If} $deepersonalOldMoved == "1"
    !insertmacro deepersonalDirectoryOperation "$deepersonalOldDirectory" "$deepersonalFinalDirectory" $deepersonalRestoreError "restore"
    ${If} $deepersonalRestoreError != 0
      ; Leave the complete backup in place if another process prevents restoration.
      DetailPrint $deepersonalOldDirectory
      RMDir /r "\\?\$deepersonalNewDirectory"
      Return
    ${EndIf}
    StrCpy $deepersonalOldMoved ""
  ${EndIf}
  ${If} $deepersonalNewDirectory != ""
    RMDir /r "\\?\$deepersonalNewDirectory"
  ${EndIf}
  StrCpy $INSTDIR $deepersonalFinalDirectory
FunctionEnd

Function deepersonalPromoteDirectories
  !ifmacrodef InstallerPublishStage
    !insertmacro InstallerPublishStage 2
  !endif
  ; SetOutPath opens a directory handle; release it before either rename.
  SetOutPath $PLUGINSDIR
  ClearErrors
  ${If} ${FileExists} "$deepersonalFinalDirectory\*.*"
    StrCpy $deepersonalDirectorySource $deepersonalFinalDirectory
    StrCpy $deepersonalDirectoryDestination $deepersonalOldDirectory
    !insertmacro deepersonalDirectoryOperation "$deepersonalDirectorySource" "$deepersonalDirectoryDestination" $deepersonalDirectoryError "backup"
    ${If} $deepersonalDirectoryError != 0
      Call deepersonalRollbackDirectories
      !insertmacro deepersonalReportDirectoryFailure
      SetErrors
      Return
    ${EndIf}
    StrCpy $deepersonalOldMoved "1"
  ${Else}
    ; NSIS can create the destination before the install section starts.
    StrCpy $deepersonalDirectorySource $deepersonalFinalDirectory
    StrCpy $deepersonalDirectoryDestination ""
    !insertmacro deepersonalDirectoryOperation "$deepersonalDirectorySource" "" $deepersonalDirectoryError "remove-empty"
    ${If} $deepersonalDirectoryError != 0
      Call deepersonalRollbackDirectories
      !insertmacro deepersonalReportDirectoryFailure
      SetErrors
      Return
    ${EndIf}
  ${EndIf}
  ClearErrors
  StrCpy $deepersonalDirectorySource $deepersonalNewDirectory
  StrCpy $deepersonalDirectoryDestination $deepersonalFinalDirectory
  !insertmacro deepersonalDirectoryOperation "$deepersonalDirectorySource" "$deepersonalDirectoryDestination" $deepersonalDirectoryError "promote"
  ${If} $deepersonalDirectoryError != 0
    Call deepersonalRollbackDirectories
    !insertmacro deepersonalReportDirectoryFailure
    SetErrors
    Return
  ${EndIf}
  StrCpy $deepersonalNewMoved "1"
  SetOutPath $deepersonalFinalDirectory
  !ifmacrodef InstallerPublishStage
    !insertmacro InstallerPublishStage 3
  !endif
  ClearErrors
FunctionEnd

!macro deepersonalFinishDirectories
  StrCpy $deepersonalNewMoved ""
  ${If} $deepersonalOldMoved == "1"
    RMDir /r "\\?\$deepersonalOldDirectory"
    StrCpy $deepersonalOldMoved ""
  ${EndIf}
!macroend
