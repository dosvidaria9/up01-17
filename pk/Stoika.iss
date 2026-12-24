#define MyAppName "Начисление за стойку"
#define MyAppVersion "0.2.4_dev"
#define MyAppPublisher "Дата-центр Стойка"

[Setup]
AppId={{5B0A1A7B-17E0-4D2B-9B22-0C8D1EBD0217}
AppName={#MyAppName}
AppVersion={#MyAppVersion}
AppPublisher={#MyAppPublisher}
DefaultDirName={localappdata}\Programs\Stoika
DefaultGroupName={#MyAppName}
PrivilegesRequired=lowest
OutputDir=.
OutputBaseFilename=Setup
Compression=lzma
SolidCompression=yes
WizardStyle=modern
SetupIconFile=stoika_icon.ico

[Files]
Source: "Stoika.jar"; DestDir: "{app}"; Flags: ignoreversion
Source: "stoika_icon.ico"; DestDir: "{app}"; Flags: ignoreversion

[Icons]
Name: "{autoprograms}\{#MyAppName}"; Filename: "javaw.exe"; Parameters: "-jar ""{app}\Stoika.jar"""; WorkingDir: "{app}"; IconFilename: "{app}\stoika_icon.ico"
Name: "{autodesktop}\{#MyAppName}"; Filename: "javaw.exe"; Parameters: "-jar ""{app}\Stoika.jar"""; WorkingDir: "{app}"; IconFilename: "{app}\stoika_icon.ico"

[Run]
Filename: "javaw.exe"; Parameters: "-jar ""{app}\Stoika.jar"""; WorkingDir: "{app}"; Description: "Запустить программу"; Flags: postinstall nowait skipifsilent
