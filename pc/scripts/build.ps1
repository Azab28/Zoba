# Builds and tests everything, gathers what a computer needs into out\ZobaPC, and packs that into the two installers.
# Changes nothing outside this folder. Run it as an ordinary user.
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot
$finished = Join-Path $root 'out\ZobaPC'
# Everything is gathered here first, so a step that fails leaves the last good package as it was.
$package = "$finished.new"

function Invoke-Tool([string] $Step, [scriptblock] $Command) {
    Write-Host "`n== $Step" -ForegroundColor Cyan
    & $Command
    if ($LASTEXITCODE -ne 0) { throw "$Step failed (exit code $LASTEXITCODE)." }
}

$vswhere = Join-Path ${env:ProgramFiles(x86)} 'Microsoft Visual Studio\Installer\vswhere.exe'
$msbuild = & $vswhere -latest -products * -requires Microsoft.VisualStudio.Component.VC.Tools.x86.x64 -find 'MSBuild\**\Bin\MSBuild.exe' | Select-Object -First 1
if (-not $msbuild) { throw 'Visual Studio Build Tools with C++ were not found.' }

if (Test-Path $package) { Remove-Item $package -Recurse -Force }

Push-Location $root
try {
    Invoke-Tool 'C# tests' { dotnet test Zoba.slnx -c Release -v quiet --nologo }
    # All go in one folder and share one copy of .NET, so nothing has to be installed first. The window
    # goes last: the others come with a WindowsBase.dll that is only a stub and must not replace its own.
    foreach ($project in 'src\Zoba.Service', 'src\Zoba.Cli', 'src\Zoba.Settings') {
        Invoke-Tool "Publish $project" { dotnet publish $project -c Release --self-contained true -o "$package\app" -v quiet --nologo }
    }
    foreach ($project in 'provider\ZobaProvider.vcxproj', 'provider\harness\ProviderHarness.vcxproj') {
        Invoke-Tool "Build $project" { & $msbuild $project /p:Configuration=Release /p:Platform=x64 /v:minimal /nologo }
    }
    Copy-Item 'out\provider\ZobaProvider.dll', 'out\provider\ProviderHarness.exe', 'scripts\install.ps1', 'scripts\uninstall.ps1' $package
    Invoke-Tool 'Lock-screen harness' { & "$package\ProviderHarness.exe" "$package\ZobaProvider.dll" }

    if (Test-Path $finished) { Remove-Item $finished -Recurse -Force }
    Move-Item $package $finished
    Invoke-Tool 'Installers' { dotnet build installer\setup -c Release -v quiet --nologo }
}
finally { Pop-Location }

Write-Host "`nReady in $root\out: the msi, the exe, and the folder ZobaPC with install.ps1." -ForegroundColor Green
