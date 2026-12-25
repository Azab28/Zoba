#Requires -RunAsAdministrator
# Takes Zoba off the sign-in screen first, then removes everything else it installed.
$ErrorActionPreference = 'Stop'
$target = Join-Path $env:ProgramFiles 'Zoba'
$startMenu = Join-Path $env:ProgramData 'Microsoft\Windows\Start Menu\Programs\Zoba PC.lnk'
$clsid = '{FDBBD106-9417-481A-BB45-92E84580FD81}'

if (-not [Environment]::Is64BitProcess) { throw 'Run this in 64-bit PowerShell.' }

foreach ($key in "HKLM:\SOFTWARE\Microsoft\Windows\CurrentVersion\Authentication\Credential Providers\$clsid",
                 "HKLM:\SOFTWARE\Classes\CLSID\$clsid") {
    if (Test-Path -LiteralPath $key) { Remove-Item -LiteralPath $key -Recurse }
}
Write-Host 'Zoba is off the sign-in screen.'

Get-Process ZobaSettings -ErrorAction SilentlyContinue | Stop-Process
Get-NetFirewallRule -Group 'Zoba' -ErrorAction SilentlyContinue | Remove-NetFirewallRule
if (Test-Path $startMenu) { Remove-Item $startMenu }
Remove-ItemProperty 'HKLM:\SOFTWARE\Microsoft\Windows\CurrentVersion\Run' 'Zoba PC' -ErrorAction SilentlyContinue

if (Get-Service ZobaPc -ErrorAction SilentlyContinue) {
    # Only the service may open the saved password and the paired phones, so it has to delete them itself.
    if ((Get-Service ZobaPc).Status -ne 'Running') { Start-Service ZobaPc -ErrorAction SilentlyContinue }
    if (Test-Path "$target\zoba.exe") {
        & "$target\zoba.exe" erase
        if ($LASTEXITCODE -ne 0) { Write-Warning 'The saved password and phones could not be deleted. They stay encrypted under HKLM\SOFTWARE\Zoba.' }
    }
    Stop-Service ZobaPc -ErrorAction SilentlyContinue
    & sc.exe delete ZobaPc | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'The service could not be removed.' }
}
if ([Diagnostics.EventLog]::SourceExists('ZobaPc')) { Remove-EventLog -Source ZobaPc }
# In Safe Mode the service cannot delete its part, and without -Recurse this would stop here to ask about it.
Remove-Item 'HKLM:\SOFTWARE\Zoba' -Recurse -ErrorAction SilentlyContinue
# The language and the look that somebody chose for the window.
Remove-Item 'HKCU:\Software\Zoba' -Recurse -ErrorAction SilentlyContinue

Set-Location $env:SystemRoot
if (Test-Path $target) { Remove-Item $target -Recurse -Force }
Write-Host 'Zoba is removed.' -ForegroundColor Green
