param(
    [string]$Adb = 'adb',
    [string]$Serial = 'emulator-5556',
    [string]$ReportDirectory = (Join-Path $PSScriptRoot '..\build\pc-tests')
)
$ErrorActionPreference = 'Stop'
if ($Serial -notmatch '^emulator-\d+$') { throw 'This script only installs and tests on an Android emulator.' }
$project = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '..')).Path
$boot = & $Adb -s $Serial shell getprop sys.boot_completed
if ($LASTEXITCODE -ne 0 -or ($boot -join '').Trim() -ne '1') { throw 'Start the Android emulator and wait for it to finish booting.' }
New-Item -ItemType Directory -Force -Path $ReportDirectory | Out-Null
foreach ($apk in @('app\build\outputs\apk\debug\app-debug.apk', 'app\build\outputs\apk\androidTest\debug\app-debug-androidTest.apk')) {
    & $Adb -s $Serial install -r (Join-Path $project $apk)
    if ($LASTEXITCODE -ne 0) { throw "Could not install $apk on $Serial." }
}
$counts = [ordered]@{}
foreach ($suite in @(
    @{Name='general'; Flag='portable'; Pattern='OK: (\d+) checks passed'},
    @{Name='preparation'; Flag='preparation_ui'; Pattern='OK: (\d+) preparation checks passed'},
    @{Name='appearance'; Flag='appearance_matrix'; Pattern='OK: (\d+) appearance checks passed'},
    @{Name='bootstrap'; Flag='bootstrap_ui'; Pattern='OK: (\d+) bootstrap UI checks passed'}
    @{Name='navigation'; Flag='navigation_motion'; Pattern='OK: (\d+) navigation checks passed'}
    @{Name='morphe_bridge'; Flag='morphe_bridge'; Pattern='OK: (\d+) Morphe bridge checks passed'}
    @{Name='app_workflow'; Flag='app_workflow'; Pattern='OK: (\d+) app workflow checks passed'}
    @{Name='setup_status'; Flag='setup_status'; Pattern='OK: (\d+) setup status checks passed'}
    @{Name='public_source'; Flag='public_source'; Pattern='OK: (\d+) public source checks passed'}
)) {
    # Keep the instrumented app's task in front before activity-launch checks.
    & $Adb -s $Serial shell am start -W -f 0x10008000 -n org.morpheflow.manager/.MainActivity | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'Could not open the Manager test task.' }
    $result = & $Adb -s $Serial shell am instrument -w -e $suite.Flag true org.morpheflow.manager.test/org.morpheflow.manager.IntegrationTestRunner
    $exitCode = $LASTEXITCODE
    $result | Set-Content -LiteralPath (Join-Path $ReportDirectory ($suite.Name+'.txt')) -Encoding utf8
    $joined = $result -join "`n"
    $success = [regex]::Match($joined, $suite.Pattern)
    $failure = [regex]::IsMatch($joined, '(?m)^(FAIL\b|INSTRUMENTATION_FAILED|INSTRUMENTATION_RESULT:.*Process crashed)')
    if ($exitCode -ne 0 -or $failure -or -not $success.Success) {
        throw ($suite.Name+" suite failed. See "+$ReportDirectory)
    }
    $counts[$suite.Name] = [int]$success.Groups[1].Value
}
$counts | ConvertTo-Json | Set-Content -LiteralPath (Join-Path $ReportDirectory 'counts.json') -Encoding utf8
Write-Output ($counts | ConvertTo-Json)
