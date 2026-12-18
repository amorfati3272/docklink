[CmdletBinding()]
param([switch]$CheckOnly)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'build\Assemble.ps1')
$source = Get-DockSource -Root $PSScriptRoot
$null = [scriptblock]::Create($source)
Write-Host 'PowerShell syntax check passed (no device commands executed).' -ForegroundColor Green
if ($CheckOnly) { return }
$header = [System.IO.File]::ReadAllText((Join-Path $PSScriptRoot 'build\StandaloneHeader.txt')).Replace("`r`n", "`n")
$payload = ($header + $source).Replace("`n", "`r`n")
$null = [scriptblock]::Create($payload)
$output = Join-Path $PSScriptRoot 'dock-standalone.bat'
[System.IO.File]::WriteAllText($output, $payload, (New-Object System.Text.UTF8Encoding($false)))
Write-Host "Built $output" -ForegroundColor Green
