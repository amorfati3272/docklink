param([string]$Command='', [string]$PortableCommand='', [string]$GuiSessionPath)
$env:DOCK_DIR=$PSScriptRoot
if ($Command.TrimStart('-') -eq 'portable') { $env:DOCK_PORTABLE='1'; $Command=$PortableCommand }
if (!$Command) { try { $Host.UI.RawUI.WindowTitle = 'Dock - Looking for devices' } catch {} }
if ($Command.TrimStart('-') -in @('paths','doctor','cleanup','uninstall')) { & (Join-Path $PSScriptRoot 'core\Maintenance.ps1') -Action $Command.TrimStart('-'); return }
if ($Command.TrimStart('-') -eq 'version') { Get-Content -LiteralPath (Join-Path $PSScriptRoot 'VERSION'); return }
if ($Command.TrimStart('-') -eq 'gui') {
    $windowScript = Join-Path $PSScriptRoot 'gui\DockGui.ps1'
    if (!(Test-Path -LiteralPath $windowScript -PathType Leaf)) { throw 'Extract the Full Dock folder to open Dock GUI.' }
    $windowsPowerShell = Join-Path $env:SystemRoot 'System32\WindowsPowerShell\v1.0\powershell.exe'
    Start-Process -FilePath $windowsPowerShell -ArgumentList ('-NoLogo -NoProfile -ExecutionPolicy Bypass -STA -File "{0}"' -f $windowScript) -WindowStyle Hidden -ErrorAction Stop
    return
}
if ($Command) { Write-Error 'Unknown Dock command.'; exit 1 }

$script:dockGuiRequest = $null
if ($GuiSessionPath) {
    . (Join-Path $PSScriptRoot 'gui\SessionRequest.ps1')
    try {
        $script:dockGuiRequest = Read-DockGuiSessionRequest $GuiSessionPath
        $script:dockGuiOwner = [Diagnostics.Process]::GetProcessById($script:dockGuiRequest.OwnerPid)
        $script:dockGuiSignalPath = (Resolve-Path -LiteralPath $GuiSessionPath).ProviderPath
    } catch { Write-Error $_.Exception.Message; exit 1 }
    if (Test-DockGuiStopRequested) { exit 0 }
    Remove-Item Env:DOCK_RESET_ONLY -ErrorAction SilentlyContinue
}
. (Join-Path $PSScriptRoot 'core\Paths.ps1')
$identity=[Security.Principal.WindowsIdentity]::GetCurrent().User.Value
$script:sessionMutexName="Local\DockSession-$identity"
$terminalMutex = New-Object Threading.Mutex($false,$script:sessionMutexName)
$terminalLocked = $false
try { $terminalLocked = $terminalMutex.WaitOne(0) } catch [Threading.AbandonedMutexException] { $terminalLocked = $true }
if (!$terminalLocked) { $terminalMutex.Dispose(); Write-Host 'A Dock session is active. Stop it before launching another.'; exit 1 }
try {
# Dock entry point. Assemble local source in the original order, in one PowerShell scope.
$env:DOCK_DIR = $PSScriptRoot
Initialize-DockRecovery
. (Join-Path $PSScriptRoot 'build\Assemble.ps1')
try {
    $dockSource = Get-DockSource -Root $PSScriptRoot
    $null = [scriptblock]::Create($dockSource) # parse before touching Android or Windows settings
} catch {
    Write-Error ("Dock source could not be loaded: " + $_.Exception.Message)
    exit 1
}
while ($true) {
    try {
        Invoke-Expression $dockSource
        break
    } catch {
        if ($_.Exception.Message -eq 'DOCK_RESCAN_REQUEST') { continue }
        Write-Host ('Dock failed: ' + $_.Exception.Message) -ForegroundColor Red
        Write-Host $_.ScriptStackTrace
        try { Add-Content -LiteralPath (Get-DockDataPath 'logs' 'dock-crash.log') -Value ("$(Get-Date -Format o) $($_.Exception.Message)`n$($_.ScriptStackTrace)") } catch {}
        exit 1
    }
}

} finally { if ($script:dockUiProbe) { try { if (!$script:dockUiProbe.HasExited) {$script:dockUiProbe.Kill()}; $script:dockUiProbe.Dispose() } catch {} }; $terminalMutex.ReleaseMutex(); $terminalMutex.Dispose() }
