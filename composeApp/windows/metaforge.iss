; The Windows installer. "gradlew :composeApp:setup" builds it and passes in
;   Version   the version of the app
;   Program   the folder with the finished program
; The names below can be set from outside as well, for an installer that can be tried out
; next to a real MetaForge without touching it.

#ifndef Name
  #define Name "MetaForge"
#endif
#ifndef Id
  #define Id "com.example.metaforge.windows"
#endif
; Everything the app keeps on the computer.
#ifndef Data
  #define Data "{localappdata}\MetaForge"
#endif
#ifndef Desktop
  #define Desktop "{autodesktop}"
#endif

[Setup]
AppId={#Id}
AppName={#Name}
AppVersion={#Version}
AppVerName={#Name} {#Version}
AppPublisher=Protoflicker
UninstallDisplayName={#Name}
UninstallDisplayIcon={app}\MetaForge.exe
VersionInfoVersion={#Version}
OutputBaseFilename={#Name}-Setup-{#Version}

; For the person who is signed in, so Windows asks for no password.
PrivilegesRequired=lowest
DefaultDirName={autopf}\{#Name}
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
MinVersion=10.0

; The folder, the desktop icon, done. An update skips the folder.
DisableProgramGroupPage=yes
DisableReadyPage=yes
; Only MetaForge itself can be using these files, and it saves a draft after every step.
CloseApplications=force
RestartApplications=no

Compression=lzma2/ultra64
SolidCompression=yes
LZMAUseSeparateProcess=yes
LZMANumBlockThreads=1

SetupIconFile=metaforge.ico
WizardStyle=modern dark includetitlebar hidebevels
WizardBackColor=#071A2C
WizardImageFile=side-*.png
WizardSmallImageFile=icon-*.png

[Messages]
WizardSelectDir=Folder
SelectDirLabel3=[name] goes into this folder.
SelectDirBrowseLabel=Click Browse to choose another one.
WizardSelectTasks=Start menu and desktop
SelectTasksDesc=How do you want to open [name]?
SelectTasksLabel2=[name] will be in the Start menu.
FinishedHeadingLabel=[name] is installed
FinishedLabel=You can find it in the Start menu.
ClickFinish=

[Tasks]
Name: desktopicon; Description: "Put an icon on the desktop too"

[InstallDelete]
; The parts have other names in every version.
Type: filesandordirs; Name: "{app}\app"; Check: Update
Type: filesandordirs; Name: "{app}\runtime"; Check: Update

[Files]
Source: "{#Program}\*"; DestDir: "{app}"; Excludes: "*.lib,.jpackage.xml,skiko-*.sha256"; Flags: ignoreversion recursesubdirs sortfilesbyextension

[Icons]
Name: "{autoprograms}\{#Name}"; Filename: "{app}\MetaForge.exe"
Name: "{#Desktop}\{#Name}"; Filename: "{app}\MetaForge.exe"; Tasks: desktopicon

[Run]
Filename: "{app}\MetaForge.exe"; Description: "Open {#Name}"; Flags: nowait postinstall skipifsilent

[Code]
{ This is the last page before it starts. }
procedure CurPageChanged(Page: Integer);
begin
  if Page = wpSelectTasks then WizardForm.NextButton.Caption := SetupMessage(msgButtonInstall);
end;

{ The chosen folder holds a MetaForge already. In any other folder "app" could be somebody else's. }
function Update: Boolean;
begin
  Result := FileExists(ExpandConstant('{app}\MetaForge.exe'));
end;

{ Windows lets nobody write to a program that is running. }
function Running: Boolean;
var
  Exe: String;
begin
  Exe := ExpandConstant('{app}\MetaForge.exe');
  Result := False;
  if not FileExists(Exe) then Exit;
  try
    TFileStream.Create(Exe, fmOpenReadWrite).Free;
  except
    Result := True;
  end;
end;

function InitializeUninstall: Boolean;
begin
  while Running do
    if SuppressibleMsgBox('{#Name} is open. Close it and try again.', mbError, MB_RETRYCANCEL, IDCANCEL) = IDCANCEL then begin
      Result := False;
      Exit;
    end;
  Result := True;
end;

{ The pictures go with the program. The draft, the notes and the settings are the user's. }
procedure CurUninstallStepChanged(Step: TUninstallStep);
var
  Data: String;
begin
  Data := ExpandConstant('{#Data}');
  if (Step <> usPostUninstall) or not DirExists(Data) then Exit;
  DelTree(Data + '\pictures', True, True, True);
  DelTree(Data + '\sqlite-*', False, True, False);
  DelTree(Data + '\lock', False, True, False);
  if UninstallSilent then Exit;
  if MsgBox('Delete your last draft and your settings as well?', mbConfirmation, MB_YESNO or MB_DEFBUTTON2) = IDYES then
    DelTree(Data, True, True, True);
end;
