# Runs the checks in tests, which need neither a phone nor a network. Build COBIT first.
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$jdk = (Get-ChildItem tools\jdk -Directory | Select-Object -First 1).FullName
$classes = "out\cobit\classes;tools\platform\android-12\android.jar"
New-Item -ItemType Directory -Force out\tests | Out-Null
$sources = (Get-ChildItem tests -Filter *.java).FullName
& "$jdk\bin\javac.exe" -encoding UTF-8 -cp $classes -d out\tests $sources
if ($LASTEXITCODE -ne 0) { exit 1 }
foreach ($test in Get-ChildItem tests -Filter *.java) {
    & "$jdk\bin\java.exe" -cp "out\tests;$classes" "local.dashboard.$($test.BaseName)"
    if ($LASTEXITCODE -ne 0) { exit 1 }
}
