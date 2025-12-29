; -------------------------------
; ERROR CHECKING
; -------------------------------
!ifndef PRODUCT_NAME
  !error "PRODUCT_NAME not defined!"
!endif
!ifndef MAIN_EXE
  !error "MAIN_EXE not defined!"
!endif
!ifndef SERVICE_EXE
  !error "SERVICE_EXE not defined!"
!endif
!ifndef CLIENT_FOLDER
  !error "CLIENT_FOLDER not defined!"
!endif
!ifndef APP_ICON
  !error "APP_ICON not defined!"
!endif
!ifndef OUTPUT_FILENAME
  !error "OUTPUT_FILENAME not defined!"
!endif
!ifndef PRODUCT_VERSION
  !error "PRODUCT_VERSION not defined!"
!endif
!ifndef COMPANY_NAME
  !error "COMPANY_NAME not defined!"
!endif

; -------------------------------
; DERIVED SETTINGS
; -------------------------------
!define INSTALL_DIR "$PROGRAMFILES32\${PRODUCT_NAME}"

; -------------------------------
; BASIC SETTINGS
; -------------------------------
Unicode true              ; Support Unicode paths
!include "MUI2.nsh"       ; Modern UI
!include "FileFunc.nsh"   ; For file size calculation
!insertmacro GetSize      ; Insert GetSize macro
RequestExecutionLevel admin ; Request admin privileges
Name "${PRODUCT_NAME}"
OutFile "${OUTPUT_FILENAME}"  ; Use only the filename
InstallDir "${INSTALL_DIR}"

Var CreateDesktopShortcut  ; Desktop shortcut selection marker
Var DesktopShortcutCheckbox ; Checkbox control handle
Var InstallSize            ; Variable to store installation size in KB

; Set installer icon (use same as application)
!define MUI_ICON "${APP_ICON}"

; -------------------------------
; Add the function of running after installation
; -------------------------------
!define MUI_FINISHPAGE_RUN "$INSTDIR\${MAIN_EXE}"
!define MUI_FINISHPAGE_RUN_TEXT "Run ${PRODUCT_NAME} now"

; -------------------------------
; INTERFACE SETTINGS
; -------------------------------
!define MUI_ABORTWARNING ; Show warning on exit

!insertmacro MUI_PAGE_WELCOME
!insertmacro MUI_PAGE_DIRECTORY

; -------------------------------
; Add the desktop shortcut selection page (page definition corrected)
; -------------------------------
Page custom DesktopShortcutPage DesktopShortcutPageLeave

; -------------------------------
; Standard installation page
; -------------------------------
!insertmacro MUI_PAGE_INSTFILES
!insertmacro MUI_PAGE_FINISH

!insertmacro MUI_LANGUAGE "English"

; Include necessary libraries
!include "nsDialogs.nsh"

; -------------------------------
; Implementation of the desktop shortcut selection page
; -------------------------------
Function DesktopShortcutPage
  !insertmacro MUI_HEADER_TEXT "Shortcut Options" "Choose where to create shortcuts"
  nsDialogs::Create 1018
  Pop $0
  
  ; Create a checkbox
  ${NSD_CreateCheckbox} 0 0 100% 24u "Create a shortcut on the Desktop"
  Pop $DesktopShortcutCheckbox
  ${NSD_SetState} $DesktopShortcutCheckbox 1
  SetCtlColors $DesktopShortcutCheckbox "" transparent
  
  nsDialogs::Show
FunctionEnd

Function DesktopShortcutPageLeave
  ; Save user selection
  ${NSD_GetState} $DesktopShortcutCheckbox $CreateDesktopShortcut
FunctionEnd

; -------------------------------
; INSTALLATION LOGIC
; -------------------------------
Function .onInit
  ; Initialize default values
  StrCpy $CreateDesktopShortcut 1
  
  DetailPrint "Initializing installation..."
  
  ; Check if already installed
  ReadRegStr $R0 HKLM "Software\Microsoft\Windows\CurrentVersion\Uninstall\${PRODUCT_NAME}" "UninstallString"
  StrCmp $R0 "" done
  
  ; Check if uninstaller still exists
  IfFileExists "$R0" ask_uninstall
  
  ; Handle missing uninstaller (user manually deleted files)
  DetailPrint "Registry entry found but uninstaller missing"
  DetailPrint "Cleaning residual registry entries..."
  DeleteRegKey HKLM "Software\Microsoft\Windows\CurrentVersion\Uninstall\${PRODUCT_NAME}"
  DeleteRegValue HKCU "Software\Microsoft\Windows\CurrentVersion\Run" "${SERVICE_EXE}"
  DetailPrint "Registry cleanup complete. Proceeding with new install."
  goto done
  
ask_uninstall:
  DetailPrint "Existing installation detected"
  MessageBox MB_YESNO|MB_ICONQUESTION "${PRODUCT_NAME} is already installed. Do you want to uninstall the existing version?" IDYES uninstall
  Abort ; Exit installation if user selects No
  
uninstall:
  DetailPrint "Uninstalling previous version..."
  ; Execute uninstaller
  ExecWait '"$R0" _?=$INSTDIR'
  IfErrors 0 done ; If uninstall successful continue
  MessageBox MB_OK|MB_ICONSTOP "Uninstallation failed. Please uninstall the existing version manually."
  Abort
  
done:
  DetailPrint "Installation check completed"
FunctionEnd

Section "Main" SEC01
  DetailPrint "Stopping running processes..."
  ; Stop running processes if possible
  nsExec::ExecToLog 'taskkill /IM "${MAIN_EXE}" /F'
  nsExec::ExecToLog 'taskkill /IM "${SERVICE_EXE}" /F'
  
  SetOutPath "$INSTDIR"
  
  ; Copy application files
  DetailPrint "Copying application files from: ${CLIENT_FOLDER}"
  File /r "${CLIENT_FOLDER}\*.*"
  
  ; -------------------------------
  ; Calculate installation size
  ; -------------------------------
  DetailPrint "Calculating installation size..."
  ${GetSize} "$INSTDIR" "/S=0K" $0 $1 $2
  StrCpy $InstallSize $0
  DetailPrint "Installation size: $InstallSize KB"
  
  ; -------------------------------
  ; Create desktop shortcuts according to user selections
  ; -------------------------------
  ${If} $CreateDesktopShortcut == 1
    DetailPrint "Creating desktop shortcut..."
    CreateShortcut "$DESKTOP\${PRODUCT_NAME}.lnk" "$INSTDIR\${MAIN_EXE}" "" "$INSTDIR\${APP_ICON}"
  ${Else}
    DetailPrint "Skipping desktop shortcut creation as per user choice"
  ${EndIf}
  
  ; Create uninstaller
  DetailPrint "Creating uninstaller..."
  WriteUninstaller "$INSTDIR\uninstall.exe"
  
  ; Create Start Menu shortcuts
  DetailPrint "Creating Start Menu shortcuts..."
  CreateDirectory "$SMPROGRAMS\${PRODUCT_NAME}"
  CreateShortcut "$SMPROGRAMS\${PRODUCT_NAME}\${PRODUCT_NAME}.lnk" "$INSTDIR\${MAIN_EXE}" "" "$INSTDIR\${APP_ICON}"
  CreateShortcut "$SMPROGRAMS\${PRODUCT_NAME}\Uninstall.lnk" "$INSTDIR\uninstall.exe"
  
  ; Register uninstaller and installation size
  DetailPrint "Creating registry entries..."
  WriteRegStr HKLM "Software\Microsoft\Windows\CurrentVersion\Uninstall\${PRODUCT_NAME}" \
      "DisplayName" "${PRODUCT_NAME}"
  WriteRegStr HKLM "Software\Microsoft\Windows\CurrentVersion\Uninstall\${PRODUCT_NAME}" \
      "DisplayVersion" "${PRODUCT_VERSION}"
  WriteRegStr HKLM "Software\Microsoft\Windows\CurrentVersion\Uninstall\${PRODUCT_NAME}" \
      "Publisher" "${COMPANY_NAME}"
  WriteRegStr HKLM "Software\Microsoft\Windows\CurrentVersion\Uninstall\${PRODUCT_NAME}" \
      "UninstallString" "$INSTDIR\uninstall.exe"
  WriteRegStr HKLM "Software\Microsoft\Windows\CurrentVersion\Uninstall\${PRODUCT_NAME}" \
      "DisplayIcon" "$INSTDIR\${APP_ICON}"
  WriteRegDWORD HKLM "Software\Microsoft\Windows\CurrentVersion\Uninstall\${PRODUCT_NAME}" \
      "NoModify" 1
  WriteRegDWORD HKLM "Software\Microsoft\Windows\CurrentVersion\Uninstall\${PRODUCT_NAME}" \
      "NoRepair" 1
  WriteRegStr HKLM "Software\Microsoft\Windows\CurrentVersion\Uninstall\${PRODUCT_NAME}" \
      "InstallLocation" "$INSTDIR"
  WriteRegDWORD HKLM "Software\Microsoft\Windows\CurrentVersion\Uninstall\${PRODUCT_NAME}" \
      "EstimatedSize" $InstallSize  ; Store installation size in KB for Windows
  
  ; Register auto-start
  DetailPrint "Registering auto-start service..."
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Run" "${SERVICE_EXE}" "$INSTDIR\${SERVICE_EXE}"
  
  DetailPrint "${PRODUCT_NAME} ${PRODUCT_VERSION} installed successfully"
SectionEnd

; -------------------------------
; UNINSTALLATION LOGIC
; -------------------------------
Section "Uninstall"
  DetailPrint "Starting uninstallation..."
  
  ; Stop running processes
  DetailPrint "Stopping running processes..."
  nsExec::ExecToLog 'taskkill /IM "${MAIN_EXE}" /F'
  nsExec::ExecToLog 'taskkill /IM "${SERVICE_EXE}" /IM "crosstool.exe" /F'
  
  ; Remove desktop shortcut
  DetailPrint "Removing desktop shortcut..."
  Delete "$DESKTOP\${PRODUCT_NAME}.lnk"
  
  ; Remove Start Menu shortcuts
  DetailPrint "Removing Start Menu shortcuts..."
  Delete "$SMPROGRAMS\${PRODUCT_NAME}\${PRODUCT_NAME}.lnk"
  Delete "$SMPROGRAMS\${PRODUCT_NAME}\Uninstall.lnk"
  RMDir "$SMPROGRAMS\${PRODUCT_NAME}"
  
  ; Remove auto-start entry
  DetailPrint "Removing auto-start entry..."
  DeleteRegValue HKCU "Software\Microsoft\Windows\CurrentVersion\Run" "${SERVICE_EXE}"
  
  ; Remove uninstall registry entry
  DetailPrint "Removing registry entries..."
  DeleteRegKey HKLM "Software\Microsoft\Windows\CurrentVersion\Uninstall\${PRODUCT_NAME}"
  
  ; Remove installation directory
  DetailPrint "Deleting installation files..."
  RMDir /r "$INSTDIR"

  ; Remove log files from LocalAppData
  DetailPrint "Removing log files..."
  RMDir /r "$LOCALAPPDATA\CrossShare\Log"
  
  DetailPrint "Uninstallation completed"
SectionEnd