# Uses existing gcloud accounts; does not change the active account or grant roles.
$ErrorActionPreference = 'Stop'
$sdkRoot = Join-Path ${env:ProgramFiles(x86)} 'Google/Cloud SDK/google-cloud-sdk'
if (-not (Test-Path -LiteralPath $sdkRoot)) {
    $gcloudCommand = Get-Command gcloud.cmd -ErrorAction Stop
    $sdkRoot = Split-Path (Split-Path $gcloudCommand.Source -Parent) -Parent
}
$pythonExecutable = Join-Path $sdkRoot 'platform/bundledpython/python.exe'
$previousSdkRoot = $env:SOCCER_ANALYTICS_CLOUD_SDK
try {
    $env:SOCCER_ANALYTICS_CLOUD_SDK = $sdkRoot
    & $pythonExecutable (Join-Path $PSScriptRoot 'analytics-cli.py') @args
    $analyticsExitCode = $LASTEXITCODE
} finally {
    $env:SOCCER_ANALYTICS_CLOUD_SDK = $previousSdkRoot
}
exit $analyticsExitCode
