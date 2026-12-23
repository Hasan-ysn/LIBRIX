param([string]$DataDirectory = (Join-Path $PSScriptRoot 'data'))
$ErrorActionPreference = 'Stop'
$jdk = if ($env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME 'bin\javac.exe'))) { Join-Path $env:JAVA_HOME 'bin' } else { Join-Path $env:USERPROFILE '.jdks\openjdk-25.0.2\bin' }
$javac = Join-Path $jdk 'javac.exe'
$java = Join-Path $jdk 'java.exe'
if (!(Test-Path -LiteralPath $javac)) { throw 'Set JAVA_HOME to a JDK 25 installation.' }
$classes = Join-Path $PSScriptRoot 'out\app'
$sources = @(Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'src') -Recurse -Filter '*.java' -File | ForEach-Object FullName)
& $javac -encoding UTF-8 -Xlint:all -d $classes @sources
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& $java -cp $classes library.ui.LibrixApp $DataDirectory
exit $LASTEXITCODE
