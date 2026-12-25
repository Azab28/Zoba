#Requires -RunAsAdministrator
# Installs the Zoba service and adds Zoba to the Windows sign-in screen.
# The usual password and PIN sign-in stay as they are. To undo everything: uninstall.ps1
$ErrorActionPreference = 'Stop'
$target = Join-Path $env:ProgramFiles 'Zoba'
$startMenu = Join-Path $env:ProgramData 'Microsoft\Windows\Start Menu\Programs\Zoba PC.lnk'
$clsid = '{FDBBD106-9417-481A-BB45-92E84580FD81}'
$classKey = "HKLM:\SOFTWARE\Classes\CLSID\$clsid"
$providerKey = "HKLM:\SOFTWARE\Microsoft\Windows\CurrentVersion\Authentication\Credential Providers\$clsid"

if (-not [Environment]::Is64BitProcess) { throw 'Run this in 64-bit PowerShell.' }

# From here until the last step the sign-in screen does not know about Zoba, so a failure on the
# way leaves it exactly as Windows made it.
if (Test-Path -LiteralPath $providerKey) { Remove-Item -LiteralPath $providerKey -Recurse }

Get-Process ZobaSettings -ErrorAction SilentlyContinue | Stop-Process
if (Get-Service ZobaPc -ErrorAction SilentlyContinue) {
    Stop-Service ZobaPc
    (Get-Service ZobaPc).WaitForStatus('Stopped', '00:00:30')
}

Write-Host 'Checking the sign-in part on this computer...'
& "$PSScriptRoot\ProviderHarness.exe" "$PSScriptRoot\ZobaProvider.dll"
if ($LASTEXITCODE -ne 0) { throw 'The sign-in part failed its own check here. Nothing was added to the sign-in screen.' }

if (Test-Path $target) { Remove-Item $target -Recurse -Force }
New-Item $target -ItemType Directory | Out-Null
Copy-Item "$PSScriptRoot\app\*" $target -Recurse
Copy-Item "$PSScriptRoot\ZobaProvider.dll", "$PSScriptRoot\uninstall.ps1" $target

if (-not (Get-Service ZobaPc -ErrorAction SilentlyContinue)) {
    New-Service ZobaPc -BinaryPathName "`"$target\ZobaService.exe`"" -DisplayName 'Zoba PC' `
        -Description 'Unlocks this computer when a paired phone asks for it.' -StartupType Automatic | Out-Null
}
# Start again after a crash: twice quickly, then once a minute.
& sc.exe failure ZobaPc reset= 86400 actions= restart/2000/restart/2000/restart/60000 | Out-Null
if (-not [Diagnostics.EventLog]::SourceExists('ZobaPc')) { New-EventLog -LogName Application -Source ZobaPc }
Start-Service ZobaPc
(Get-Service ZobaPc).WaitForStatus('Running', '00:00:30')

# Phones on the same network may reach the service, on this one port. Every network profile, because
# Windows often marks a home network as public.
Get-NetFirewallRule -Group 'Zoba' -ErrorAction SilentlyContinue | Remove-NetFirewallRule
foreach ($protocol in 'TCP', 'UDP') {
    New-NetFirewallRule -DisplayName "Zoba PC ($protocol)" -Group 'Zoba' -Direction Inbound -Action Allow -Profile Any `
        -Program "$target\ZobaService.exe" -Protocol $protocol -LocalPort 47820 -RemoteAddress LocalSubnet | Out-Null
}

$shortcut = (New-Object -ComObject WScript.Shell).CreateShortcut($startMenu)
$shortcut.TargetPath = "$target\ZobaSettings.exe"
$shortcut.Save()
# Looks for a newer version when somebody signs in, at most once a day.
Set-ItemProperty 'HKLM:\SOFTWARE\Microsoft\Windows\CurrentVersion\Run' 'Zoba PC' "`"$target\ZobaSettings.exe`" --updates"

New-Item "$classKey\InprocServer32" -Force | Out-Null
Set-Item -LiteralPath $classKey 'Zoba'
Set-Item -LiteralPath "$classKey\InprocServer32" "$target\ZobaProvider.dll"
Set-ItemProperty -LiteralPath "$classKey\InprocServer32" ThreadingModel 'Apartment'
New-Item $providerKey -Force | Out-Null
Set-Item -LiteralPath $providerKey 'Zoba'

Write-Host "`nInstalled in $target." -ForegroundColor Green
Write-Host 'Next: open "Zoba PC" from the Start menu, save the Windows password, and pair a phone.'
