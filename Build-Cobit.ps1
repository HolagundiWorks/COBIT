# Builds COBIT.apk, the Contractor Billing Tool, with the Android SDK tools and a JDK in `tools`. No Gradle.
# -Trial makes a copy with an app id and data of its own, to try changes beside the real one.
param([switch]$Trial)
$ErrorActionPreference = 'Stop'
$project = $PSScriptRoot
$tools = Join-Path $project 'tools'
$jdk = (Get-ChildItem -LiteralPath (Join-Path $tools 'jdk') -Directory | Select-Object -First 1).FullName
$buildTools = Join-Path $tools 'build-tools\android-14'
$androidJar = Join-Path $tools 'platform\android-12\android.jar'
$out = Join-Path $project 'out'
$env:JAVA_HOME = $jdk
New-Item -ItemType Directory -Force $out | Out-Null

function Invoke-BuildTool($program, [string[]]$arguments) {
    & $program @arguments
    if ($LASTEXITCODE -ne 0) { throw "$program failed ($LASTEXITCODE)" }
}

# Material Components and the AndroidX libraries they need, in tools\libs. Each is unpacked and compiled once.
$libraries = Join-Path $out 'libs'
New-Item -ItemType Directory -Force $libraries | Out-Null
$jar = Join-Path $jdk 'bin\jar.exe'
$aapt = Join-Path $buildTools 'aapt2.exe'
$jars = @(); $resourceSets = @(); $packages = @()
foreach ($library in Get-ChildItem -LiteralPath (Join-Path $tools 'libs') -File | Sort-Object Name) {
    # In a folder shared with ARLU; its voice libraries are not for COBIT.
    if ($library.Name -match "^(jna|vosk)-") { continue }
    # Since Kotlin 1.8 the jdk7 and jdk8 jars are part of the standard library itself.
    if ($library.Name -match '^kotlin-stdlib-jdk') { continue }
    if ($library.Extension -eq '.jar') { $jars += $library.FullName; continue }
    $unpacked = Join-Path $libraries $library.BaseName
    $compiledSet = "$unpacked.zip"
    if (-not (Test-Path -LiteralPath (Join-Path $unpacked 'AndroidManifest.xml'))) {
        New-Item -ItemType Directory -Force $unpacked | Out-Null
        Push-Location $unpacked
        try { Invoke-BuildTool $jar @('xf', $library.FullName) } finally { Pop-Location }
        # Resources for Android versions newer than the platform we build with cannot be linked, and the phone runs 12.
        Get-ChildItem -Path (Join-Path $unpacked 'res') -Directory -ErrorAction SilentlyContinue |
            Where-Object { $_.Name -match '-v(\d+)$' -and [int]$Matches[1] -gt 31 } | Remove-Item -Recurse -Force
    }
    $classesJar = Join-Path $unpacked 'classes.jar'
    if (Test-Path -LiteralPath $classesJar) { $jars += $classesJar }
    $packages += ([xml](Get-Content -LiteralPath (Join-Path $unpacked 'AndroidManifest.xml') -Raw)).manifest.package
    $resources = Join-Path $unpacked 'res'
    if ((Test-Path -LiteralPath $resources) -and (Get-ChildItem -LiteralPath $resources -Recurse -File)) {
        if (-not (Test-Path -LiteralPath $compiledSet)) { Invoke-BuildTool $aapt @('compile','--dir',$resources,'-o',$compiledSet) }
        $resourceSets += @('-R', $compiledSet)
    }
}

$work = Join-Path $out $(if ($Trial) { 'trial' } else { 'cobit' })
$classes = Join-Path $work 'classes'; $dex = Join-Path $work 'dex'; $generated = Join-Path $work 'generated'
# Started afresh, so that a class whose source is gone does not linger.
foreach ($folder in $classes, $dex, $generated) {
    if (Test-Path -LiteralPath $folder) { Remove-Item -LiteralPath $folder -Recurse -Force }
    New-Item -ItemType Directory -Force $folder | Out-Null
}
$manifest = Join-Path $project 'AndroidManifest.xml'
if ($Trial) {
    $text = [IO.File]::ReadAllText($manifest).Replace('package="local.cobit"', 'package="local.cobittrial"').Replace('local.cobit.bills', 'local.cobittrial.bills').Replace('label="COBIT"', 'label="COBIT trial"')
    $manifest = Join-Path $work 'AndroidManifest.xml'
    [IO.File]::WriteAllText($manifest, $text)
}
$unsigned = Join-Path $work 'unsigned.apk'
$compiled = Join-Path $work 'resources.zip'
Invoke-BuildTool $aapt @('compile','--dir',(Join-Path $project 'res'),'-o',$compiled)
Invoke-BuildTool $aapt (@('link','--auto-add-overlay','-I',$androidJar,'--manifest',$manifest,
    '--java',$generated,'--extra-packages',($packages -join ':')) + $resourceSets + @('-R',$compiled,'-o',$unsigned))

$files = @(Get-ChildItem -LiteralPath (Join-Path $project 'src'), $generated -Recurse -Filter '*.java' | ForEach-Object FullName)
Invoke-BuildTool (Join-Path $jdk 'bin\javac.exe') (@('-encoding','UTF-8','-source','8','-target','8','-Xlint:-options',
    '-classpath',((@($androidJar) + $jars) -join ';'),'-d',$classes) + $files)
# Jarred so that the thousands of class names do not overflow the command line.
$appJar = Join-Path $work 'app-classes.jar'
Invoke-BuildTool $jar @('cf',$appJar,'-C',$classes,'.')
Invoke-BuildTool (Join-Path $buildTools 'd8.bat') (@('--lib',$androidJar,'--min-api','26','--release','--output',$dex,$appJar) + $jars)
Invoke-BuildTool $jar @('uf',$unsigned,'-C',$dex,'.')
# Not through aapt2, which writes folders inside an assets folder with backslashes on Windows.
Invoke-BuildTool $jar @('uf',$unsigned,'-C',$project,'assets')
$aligned = Join-Path $work 'aligned.apk'
Invoke-BuildTool (Join-Path $buildTools 'zipalign.exe') @('-f','4',$unsigned,$aligned)
# Made on the first build and never committed. ARLU recognises COBIT by it, so for ARLU's backups both need the same one.
$key = Join-Path $project 'signing.jks'
if (-not (Test-Path -LiteralPath $key)) {
    Invoke-BuildTool (Join-Path $jdk 'bin\keytool.exe') @('-genkeypair','-keystore',$key,'-alias','dashboard','-keyalg','RSA','-keysize','2048','-validity','10000','-storepass','android','-keypass','android','-dname','CN=COBIT')
}
$apk = if ($Trial) { Join-Path $out 'CobitTrial.apk' } else { Join-Path $project 'COBIT.apk' }
Invoke-BuildTool (Join-Path $buildTools 'apksigner.bat') @('sign','--ks',$key,'--ks-key-alias','dashboard','--ks-pass','pass:android','--key-pass','pass:android','--out',$apk,$aligned)
Invoke-BuildTool (Join-Path $buildTools 'apksigner.bat') @('verify','--verbose',$apk)
Get-Item -LiteralPath $apk | Select-Object FullName,Length
