#Requires -RunAsAdministrator
# Installs Zoba with each installer, sees whether it works, and whether it leaves nothing behind.
# For a computer that nobody needs, such as Windows Sandbox or the one that GitHub lends for a push.
param([string] $From = (Join-Path (Split-Path $PSScriptRoot) 'out'))
$ErrorActionPreference = 'Stop'
$target = Join-Path $env:ProgramFiles 'Zoba'
$clsid = '{FDBBD106-9417-481A-BB45-92E84580FD81}'

# Every place where Zoba puts something, and whether something is there now.
function Get-Place {
    [ordered]@{
        'program folder'      = Test-Path $target
        'service'             = [bool](Get-Service ZobaPc -ErrorAction SilentlyContinue)
        'sign-in screen'      = Test-Path -LiteralPath "HKLM:\SOFTWARE\Microsoft\Windows\CurrentVersion\Authentication\Credential Providers\$clsid"
        'class'               = Test-Path -LiteralPath "HKLM:\SOFTWARE\Classes\CLSID\$clsid"
        'firewall'            = @(Get-NetFirewallRule -Group 'Zoba' -ErrorAction SilentlyContinue).Count -eq 2
        'Start menu'          = Test-Path "$env:ProgramData\Microsoft\Windows\Start Menu\Programs\Zoba PC.lnk"
        'search for updates'  = $null -ne (Get-ItemProperty 'HKLM:\SOFTWARE\Microsoft\Windows\CurrentVersion\Run').'Zoba PC'
        'saved settings'      = Test-Path 'HKLM:\SOFTWARE\Zoba'
    }
}

function Invoke-Installer([string] $Step, [string] $Program, [string] $Arguments) {
    Write-Host "== $Step" -ForegroundColor Cyan
    $run = Start-Process $Program $Arguments -Wait -PassThru
    if ($run.ExitCode -ne 0) { throw "$Step failed (exit code $($run.ExitCode))." }
}

if ((Get-Place).Values -contains $true) { throw 'Zoba is on this computer already, and this test would remove it.' }

$exe = (Get-Item "$From\ZobaPC-Setup-*.exe").FullName
$msi = (Get-Item "$From\ZobaPC-*.msi").FullName
foreach ($way in @(
        @{ Name = 'exe'; Program = $exe; Install = '/quiet /norestart'; Remove = '/uninstall /quiet /norestart' }
        @{ Name = 'msi'; Program = 'msiexec.exe'; Install = "/i `"$msi`" /qn /norestart"; Remove = "/x `"$msi`" /qn /norestart" })) {
    Invoke-Installer "Install the $($way.Name)" $way.Program $way.Install
    & "$target\zoba.exe" status
    if ($LASTEXITCODE -ne 0) { throw 'The service does not answer.' }
    $phone = New-Object Net.Sockets.TcpClient
    $phone.Connect('127.0.0.1', 47820)
    $phone.Close()
    $window = Start-Process "$target\ZobaSettings.exe" -PassThru
    if ($window.WaitForExit(5000)) { throw "The window closed by itself (exit code $($window.ExitCode))." }
    $window.Kill()
    $window.WaitForExit()
    $missing = (Get-Place).GetEnumerator() | Where-Object { -not $_.Value } | ForEach-Object Key
    if ($missing) { throw "Not installed: $($missing -join ', ')." }

    Invoke-Installer "Remove the $($way.Name)" $way.Program $way.Remove
    $left = (Get-Place).GetEnumerator() | Where-Object Value | ForEach-Object Key
    if ($left) { throw "Left behind: $($left -join ', ')." }
}
Write-Host "`nBoth installers work, and leave nothing behind." -ForegroundColor Green
