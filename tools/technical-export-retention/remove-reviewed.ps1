param(
    [Parameter(Mandatory=$true)][string]$PlanFile,
    [switch]$Apply
)
$ErrorActionPreference = 'Stop'
$workspace = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
$planPath = (Resolve-Path -LiteralPath $PlanFile).Path
$plan = Get-Content -LiteralPath $planPath -Raw | ConvertFrom-Json
if ([IO.Path]::GetFullPath($plan.workspace) -ne $workspace) { throw 'Workspace mismatch.' }
$policy = Get-Content -LiteralPath (Join-Path $PSScriptRoot 'policy.json') -Raw | ConvertFrom-Json
if ($policy.technicalExportDays -lt 1 -or $policy.technicalExportDays -gt 30) { throw 'Invalid retention limit.' }
$tracked = @(& git -C $workspace ls-files)
if ($LASTEXITCODE -ne 0) { throw 'Cannot check tracked files.' }
$targets = @()
foreach ($entry in $plan.entries) {
    if ($entry.category -ne 'technical' -or $entry.action -ne 'delete_candidate') { throw 'Non-technical entry rejected.' }
    $target = [IO.Path]::GetFullPath((Join-Path $workspace $entry.path))
    $allowed = $false
    foreach ($scope in $policy.scopes) {
        $prefix = [IO.Path]::GetFullPath((Join-Path $workspace $scope)).TrimEnd('\','/') + [IO.Path]::DirectorySeparatorChar
        if ($target.StartsWith($prefix, [StringComparison]::OrdinalIgnoreCase)) { $allowed = $true }
    }
    if (-not $allowed) { throw 'Unsafe target rejected.' }
    $relative = [IO.Path]::GetRelativePath($workspace, $target).Replace([IO.Path]::DirectorySeparatorChar, [char]'/')
    if ($tracked -contains $relative) { throw 'Tracked target rejected.' }
    foreach ($part in $relative.Split('/')) {
        if ($policy.excludedDirectories -contains $part) { throw 'Excluded directory rejected.' }
    }
    $name = [IO.Path]::GetFileName($target)
    $known = $policy.technicalPaths -contains $relative
    foreach ($pattern in $policy.technicalPatterns) { if ($name -match $pattern) { $known = $true } }
    if (-not $known) { throw 'Target not classified as technical by current policy.' }
    $cursor = $target
    while ($cursor -and $cursor -ne $workspace) {
        if (Test-Path -LiteralPath $cursor) {
            if ((Get-Item -LiteralPath $cursor -Force).Attributes -band [IO.FileAttributes]::ReparsePoint) { throw 'Link/reparse target rejected.' }
        }
        $cursor = [IO.Path]::GetDirectoryName($cursor)
    }
    if (-not (Test-Path -LiteralPath $target -PathType Leaf)) { continue }
    $item = Get-Item -LiteralPath $target
    $estimated = @($item.CreationTimeUtc, $item.LastWriteTimeUtc) | Sort-Object | Select-Object -First 1
    if ($estimated.AddDays([int]$policy.technicalExportDays) -gt [DateTime]::UtcNow) { throw 'Target is not expired.' }
    if ($item.Length -ne $entry.bytes -or (Get-FileHash -LiteralPath $target -Algorithm SHA256).Hash -ne $entry.sha256) { throw 'File changed; regenerate and review the plan.' }
    $targets += $target
}
# Validate the entire plan before the first removal. Files only; never recurse.
foreach ($target in ($targets | Select-Object -Unique)) {
    if ($Apply) { Remove-Item -LiteralPath $target; Write-Output "Removed: $target" }
    else { Write-Output "WOULD REMOVE: $target" }
}
if (-not $Apply) { Write-Output 'Preview only. No files removed. Review the plan before using -Apply.' }
