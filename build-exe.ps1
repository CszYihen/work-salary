$ErrorActionPreference = 'Stop'

$projectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $projectRoot

$mvn = 'mvn'
$javafxVersion = '21.0.2'
$appName = 'SalaryPulse'
$mainClass = 'com.salary.app.SalaryPulseApp'
$iconPath = Join-Path $projectRoot 'src\main\resources\app-icon.ico'

Write-Host 'Building application...'
& $mvn -q clean package

if (-not (Test-Path 'target')) {
    throw 'target folder not found after build.'
}

$jpackageArgs = @(
    '--type', 'exe',
    '--name', $appName,
    '--input', (Join-Path $projectRoot 'target'),
    '--dest', (Join-Path $projectRoot 'dist'),
    '--main-jar', 'salary-pulse-1.0.0.jar',
    '--main-class', $mainClass,
    '--java-options', '-Dfile.encoding=UTF-8'
)

if (Test-Path $iconPath) {
    $jpackageArgs += @('--icon', $iconPath)
}

Write-Host 'Packaging exe...'
& jpackage @jpackageArgs

Write-Host 'Done. Check the dist folder.'
