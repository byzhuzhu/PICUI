; PICUI Windows 客户端安装脚本（NSIS 3.10 / MUI2）
; 特点：安装前检测已安装版本 → 提示 → 自动静默卸载 → 安装新版

Unicode true
!include "MUI2.nsh"
!include "LogicLib.nsh"
!include "FileFunc.nsh"

!define APP_NAME "PICUI"
!define APP_DISPLAY "PICUI 图床"
!define APP_VERSION "0.6.9"
!define APP_PUBLISHER "PICUI"
!define APP_EXE "PICUI.exe"
!define APP_URL "https://picui.cn"
!define UNINST_KEY "Software\Microsoft\Windows\CurrentVersion\Uninstall\PICUI"

; 2026-11-25：安装/卸载程序自身使用新品牌图标
Icon "..\..\packaging\PICUI.ico"
UninstallIcon "..\..\packaging\PICUI.ico"

Name "${APP_DISPLAY}"
OutFile "PICUI-Setup-${APP_VERSION}.exe"
InstallDir "$LOCALAPPDATA\PICUI"
InstallDirRegKey HKCU "Software\PICUI" "InstallDir"
RequestExecutionLevel user
SetCompressor /SOLID lzma
BrandingText "PICUI 图床 · picui.cn"

VIProductVersion "0.6.9.0"
VIAddVersionKey "ProductName" "${APP_DISPLAY}"
VIAddVersionKey "CompanyName" "${APP_PUBLISHER}"
VIAddVersionKey "FileDescription" "PICUI Windows 客户端安装程序"
VIAddVersionKey "FileVersion" "${APP_VERSION}"
VIAddVersionKey "ProductVersion" "${APP_VERSION}"
VIAddVersionKey "LegalCopyright" "© PICUI"

!define MUI_ICON "..\PICUI.ico"
!define MUI_UNICON "..\PICUI.ico"
!define MUI_HEADERIMAGE
!define MUI_HEADERIMAGE_BITMAP "header.bmp"
!define MUI_HEADERIMAGE_RIGHT
!define MUI_WELCOMEFINISHPAGE_BITMAP "welcome.bmp"
!define MUI_ABORTWARNING
!define MUI_FINISHPAGE_RUN "$INSTDIR\${APP_EXE}"
!define MUI_FINISHPAGE_RUN_TEXT "立即启动 PICUI"
!define MUI_FINISHPAGE_LINK "访问官网 picui.cn"
!define MUI_FINISHPAGE_LINK_LOCATION "${APP_URL}"

!insertmacro MUI_PAGE_WELCOME
!insertmacro MUI_PAGE_DIRECTORY
!insertmacro MUI_PAGE_INSTFILES
!insertmacro MUI_PAGE_FINISH

!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES

!insertmacro MUI_LANGUAGE "SimpChinese"

; ---------------------------------------------------------------------------
; 安装
; ---------------------------------------------------------------------------
Function .onInit
  ; 高 DPI 友好
  System::Call 'user32::SetProcessDPIAware()'

  ; 扫描已安装的 PICUI（HKCU 与 HKLM 都查，兼容旧 MSI 版）
  StrCpy $R0 ""
  StrCpy $R1 ""
  StrCpy $R2 0
  Call FindOldHKCU
  ${If} $R0 == ""
    StrCpy $R2 0
    Call FindOldHKLM
  ${EndIf}

  ${If} $R0 != ""
    MessageBox MB_YESNO|MB_ICONQUESTION \
      "检测到已安装：$R0$\r$\n版本：$R1$\r$\n$\r$\n继续安装会自动卸载旧版本，是否继续？" \
      IDYES +2
    Abort
  ${EndIf}
FunctionEnd

Function FindOldHKCU
  ${Do}
    EnumRegKey $R3 HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall" $R2
    ${If} $R3 == ""
      ${ExitDo}
    ${EndIf}
    ReadRegStr $R4 HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\$R3" "DisplayName"
    ${If} $R4 == "${APP_DISPLAY}"
    ${OrIf} $R4 == "PICUI"
      ReadRegStr $R0 HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\$R3" "DisplayName"
      ReadRegStr $R1 HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\$R3" "DisplayVersion"
      ReadRegStr $R5 HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\$R3" "UninstallString"
      StrCpy $R6 "HKCU"
      StrCpy $R7 "$R3"
      ${ExitDo}
    ${EndIf}
    IntOp $R2 $R2 + 1
  ${Loop}
FunctionEnd

Function FindOldHKLM
  ${Do}
    EnumRegKey $R3 HKLM "Software\Microsoft\Windows\CurrentVersion\Uninstall" $R2
    ${If} $R3 == ""
      ${ExitDo}
    ${EndIf}
    ReadRegStr $R4 HKLM "Software\Microsoft\Windows\CurrentVersion\Uninstall\$R3" "DisplayName"
    ${If} $R4 == "${APP_DISPLAY}"
    ${OrIf} $R4 == "PICUI"
      ReadRegStr $R0 HKLM "Software\Microsoft\Windows\CurrentVersion\Uninstall\$R3" "DisplayName"
      ReadRegStr $R1 HKLM "Software\Microsoft\Windows\CurrentVersion\Uninstall\$R3" "DisplayVersion"
      ReadRegStr $R5 HKLM "Software\Microsoft\Windows\CurrentVersion\Uninstall\$R3" "UninstallString"
      StrCpy $R6 "HKLM"
      StrCpy $R7 "$R3"
      ${ExitDo}
    ${EndIf}
    IntOp $R2 $R2 + 1
  ${Loop}
FunctionEnd

Section "PICUI 客户端" SecMain
  ; 先关掉正在运行的客户端，否则卸载/覆盖文件会失败
  nsExec::Exec 'taskkill /IM ${APP_EXE} /F'
  Pop $0
  Sleep 600

  ; 先静默卸载旧版本，等它完成再装，避免文件占用/目录冲突
  ${If} $R5 != ""
    DetailPrint "正在卸载旧版本…"
    ; UninstallString 以引号开头 = 旧版是本项目 NSIS 包装；否则按 MSI 处理
    StrCpy $R8 $R5 1
    StrCmp $R8 '"' 0 picui_old_msi
    ExecWait '$R5 /S _?=$INSTDIR' $0
    Sleep 1200
    Goto picui_old_done
  picui_old_msi:
    ExecWait '$R5 /qn /norestart' $0
  picui_old_done:
    DetailPrint "旧版本已卸载（退出码 $0）"
  ${EndIf}

  SetOutPath "$INSTDIR"
  File /r "..\..\build\compose\binaries\main\app\PICUI\*.*"

  CreateDirectory "$SMPROGRAMS\PICUI"
  CreateShortcut "$SMPROGRAMS\PICUI\PICUI 图床.lnk" "$INSTDIR\${APP_EXE}" "" "$INSTDIR\${APP_EXE}" 0
  CreateShortcut "$SMPROGRAMS\PICUI\卸载 PICUI.lnk" "$INSTDIR\uninstall.exe"
  CreateShortcut "$DESKTOP\PICUI 图床.lnk" "$INSTDIR\${APP_EXE}" "" "$INSTDIR\${APP_EXE}" 0

  WriteUninstaller "$INSTDIR\uninstall.exe"
  WriteRegStr HKCU "Software\PICUI" "InstallDir" "$INSTDIR"

  ; 卸载信息（应用和功能里显示）
  WriteRegStr HKCU "${UNINST_KEY}" "DisplayName" "${APP_DISPLAY}"
  WriteRegStr HKCU "${UNINST_KEY}" "DisplayVersion" "${APP_VERSION}"
  WriteRegStr HKCU "${UNINST_KEY}" "Publisher" "${APP_PUBLISHER}"
  WriteRegStr HKCU "${UNINST_KEY}" "DisplayIcon" "$INSTDIR\${APP_EXE}"
  WriteRegStr HKCU "${UNINST_KEY}" "UninstallString" '"$INSTDIR\uninstall.exe"'
  WriteRegStr HKCU "${UNINST_KEY}" "QuietUninstallString" '"$INSTDIR\uninstall.exe" /S'
  WriteRegStr HKCU "${UNINST_KEY}" "InstallLocation" "$INSTDIR"
  WriteRegStr HKCU "${UNINST_KEY}" "URLInfoAbout" "${APP_URL}"
  WriteRegDWORD HKCU "${UNINST_KEY}" "NoModify" 1
  WriteRegDWORD HKCU "${UNINST_KEY}" "NoRepair" 1

  ${GetSize} "$INSTDIR" "/S=0K" $0 $1 $2
  IntFmt $0 "0x%08X" $0
  WriteRegDWORD HKCU "${UNINST_KEY}" "EstimatedSize" "$0"

  ; picui:// 协议（浏览器一键授权回跳）
  WriteRegStr HKCU "Software\Classes\picui" "" "URL:picui Protocol"
  WriteRegStr HKCU "Software\Classes\picui" "URL Protocol" ""
  WriteRegStr HKCU "Software\Classes\picui\DefaultIcon" "" "$INSTDIR\${APP_EXE},0"
  WriteRegStr HKCU "Software\Classes\picui\shell\open\command" "" '"$INSTDIR\${APP_EXE}" "%1"'
SectionEnd

Section "Uninstall"
  Delete "$SMPROGRAMS\PICUI\PICUI 图床.lnk"
  Delete "$SMPROGRAMS\PICUI\卸载 PICUI.lnk"
  RMDir "$SMPROGRAMS\PICUI"
  Delete "$DESKTOP\PICUI 图床.lnk"

  DeleteRegKey HKCU "${UNINST_KEY}"
  DeleteRegKey HKCU "Software\PICUI"
  DeleteRegKey HKCU "Software\Classes\picui"

  RMDir /r "$INSTDIR"

  ; 保留用户的登录状态与设置（%APPDATA%\PICUI 不删）
SectionEnd
