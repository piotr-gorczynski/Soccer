# Builds a local DEV-only bundle. Does not upload, publish, or change the normal release version.
[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)]
    [ValidateRange(1, 2100000000)]
    [int]$VersionCode,
    [Parameter(Mandatory = $true)]
    [ValidatePattern('^[0-9]+\.[0-9]+$')]
    [string]$BaseVersion
)
$ErrorActionPreference = 'Stop'
$repoRoot = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
$mobileRoot = Join-Path $repoRoot 'mobile'
$outputRoot = Join-Path $mobileRoot "build/age-signals-internal-test/$VersionCode"
$normalGradle = Get-Content -Raw (Join-Path $mobileRoot 'app/build.gradle')
$normalCode = [regex]::Match($normalGradle, 'versionCode\s*=\s*(\d+)')
$normalName = [regex]::Match($normalGradle, "versionName\s*=\s*'([^']+)'")
if (-not $normalCode.Success -or -not $normalName.Success) {
    throw 'Cannot verify the normal release version. Refusing to build.'
}
if ($VersionCode -lt [int]$normalCode.Groups[1].Value) {
    throw 'Internal-test versionCode must not be below the prepared release code. Also recheck the live Play catalog.'
}
if ($VersionCode -eq [int]$normalCode.Groups[1].Value) {
    Write-Warning 'This reserves the prepared release code for DEV. If uploaded, bump both production flavours before publication.'
}
if ($BaseVersion -ne $normalName.Groups[1].Value) {
    throw 'BaseVersion must match the normal release configuration.'
}
$config = Get-Content -Raw (Join-Path $repoRoot 'secrets/google-services.dev.json') | ConvertFrom-Json
if ($config.project_info.project_id -ne 'soccer-dev-1744877837') {
    throw 'Expected Firebase DEV project. Refusing to build.'
}
if (-not ($config.client | Where-Object {
    $_.client_info.android_client_info.package_name -eq 'piotr_gorczynski.soccer2'
})) { throw 'Global package is missing from Firebase DEV configuration.' }
New-Item -ItemType Directory -Force $outputRoot | Out-Null
$overlay = Join-Path $outputRoot 'AndroidManifest.xml'
@'
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
          xmlns:tools="http://schemas.android.com/tools">
    <application android:label="Gridline Soccer DEV ONLY" tools:replace="android:label">
        <meta-data android:name="soccer.internal_test_dev_only" android:value="true" />
    </application>
</manifest>
'@ | Set-Content -Encoding utf8 $overlay
$init = Join-Path $outputRoot 'dev-only.init.gradle'
@'
// Invocation-scoped overlay: never modifies the repository's normal version configuration.
gradle.beforeProject { p ->
    p.plugins.withId('com.android.application') {
        p.extensions.getByName('androidComponents').finalizeDsl { android ->
            def tasks = gradle.startParameter.taskNames
            if (tasks != [':app:bundle_devGlobalRelease'] || p.findProperty('env') != 'dev') {
                throw new GradleException('DEV ONLY: only :app:bundle_devGlobalRelease -Penv=dev is allowed')
            }
            android.defaultConfig.versionCode = p.findProperty('ageInternalCode').toInteger()
            android.defaultConfig.versionName = p.findProperty('ageInternalName')
            android.sourceSets.maybeCreate('_devGlobal').manifest.srcFile(p.findProperty('ageInternalManifest'))
        }
        // Local preparation must not upload Crashlytics mapping files or symbols.
        p.tasks.configureEach { t ->
            if (t.name.startsWith('uploadCrashlytics')) t.enabled = false
        }
    }
}
'@ | Set-Content -Encoding utf8 $init
$versionName = "$BaseVersion-DEV-AGE-TEST"
$commit = (& git -C $repoRoot rev-parse HEAD).Trim()
Push-Location $mobileRoot
try {
    & ./gradlew.bat ':app:bundle_devGlobalRelease' '-Penv=dev' `
        "-PageInternalCode=$VersionCode" "-PageInternalName=$versionName" `
        "-PageInternalManifest=$overlay" '--init-script' $init '--console=plain'
    if ($LASTEXITCODE -ne 0) { throw 'Gradle bundle build failed.' }
} finally { Pop-Location }
$sourceBundle = Join-Path $mobileRoot 'app/build/outputs/bundle/_devGlobalRelease/app-_dev-global-release.aab'
if (-not (Test-Path -LiteralPath $sourceBundle)) { throw 'Expected Global DEV bundle not found.' }
$bundle = Join-Path $outputRoot "GLOBAL-DEV-ONLY-$versionName-code$VersionCode.aab"
Copy-Item -LiteralPath $sourceBundle -Destination $bundle
$metadata = [ordered]@{
    purpose = 'INTERNAL TESTING ONLY - NEVER PROMOTE TO PRODUCTION'
    packageName = 'piotr_gorczynski.soccer2'
    firebaseProject = 'soccer-dev-1744877837'
    variant = '_devGlobalRelease'
    versionName = $versionName
    versionCode = $VersionCode
    baseCommit = $commit
    includesUncommittedChanges = [bool](& git -C $repoRoot status --porcelain)
    sha256 = (Get-FileHash -LiteralPath $bundle -Algorithm SHA256).Hash
    preparedAtUtc = [DateTime]::UtcNow.ToString('o')
    uploaded = $false
    releaseAudienceRestriction = 'INTERNAL_TESTING (inherited from _dev manifest)'
    limitation = 'Historical code 73 predates the audience restriction and must NEVER be promoted. Recheck new merged manifests before upload.'
}
$metadata | ConvertTo-Json | Set-Content -Encoding utf8 (Join-Path $outputRoot 'artifact.json')
Write-Output ($metadata | ConvertTo-Json)
Write-Output "Bundle: $bundle"
