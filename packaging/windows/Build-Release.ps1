param(
    [Parameter(Mandatory)][string]$SourceDirectory,
    [Parameter(Mandatory)][string]$OutputDirectory
)

$ErrorActionPreference = 'Stop'
$source = (Resolve-Path -LiteralPath $SourceDirectory).Path
if (Test-Path -LiteralPath $OutputDirectory) {
    throw 'Choose a new output directory so an existing release is preserved.'
}
if (-not $env:JAVA_HOME) { throw 'Set JAVA_HOME to JDK 25.' }
$jdk = Join-Path $env:JAVA_HOME 'bin'
$javac = Join-Path $jdk 'javac.exe'
$jar = Join-Path $jdk 'jar.exe'
if (!(Test-Path -LiteralPath $javac) -or !(Test-Path -LiteralPath $jar)) {
    throw 'A JDK with javac and jar is required.'
}
$compiler = Join-Path $env:WINDIR 'Microsoft.NET\Framework64\v4.0.30319\csc.exe'
if (!(Test-Path -LiteralPath $compiler)) {
    $compiler = Join-Path $env:WINDIR 'Microsoft.NET\Framework\v4.0.30319\csc.exe'
}
if (!(Test-Path -LiteralPath $compiler)) { throw 'The .NET Framework C# compiler is required.' }

$output = (New-Item -ItemType Directory -Path $OutputDirectory).FullName
$classes = Join-Path $output 'classes'
$package = Join-Path $output 'LIBRIX'
$app = Join-Path $package 'app'
$packaging = Join-Path $package 'packaging'
New-Item -ItemType Directory -Path $classes,$app,$packaging | Out-Null

$javaSources = @(Get-ChildItem -LiteralPath (Join-Path $source 'src') -Recurse -Filter '*.java' -File | ForEach-Object FullName)
& $javac -encoding UTF-8 -Xlint:all -d $classes @javaSources
if ($LASTEXITCODE -ne 0) { throw 'Java compilation failed.' }
& $jar --create --file (Join-Path $app 'LIBRIX.jar') --main-class library.ui.LibrixApp -C $classes .
if ($LASTEXITCODE -ne 0) { throw 'JAR creation failed.' }
$exe = Join-Path $package 'LIBRIX.exe'
$icon = Join-Path $source 'assets\librix.ico'
& $compiler /nologo /target:winexe /optimize+ "/out:$exe" "/win32icon:$icon" /reference:System.Windows.Forms.dll (Join-Path $PSScriptRoot 'Launcher.cs')
if ($LASTEXITCODE -ne 0) { throw 'Windows launcher compilation failed.' }

foreach ($file in 'Launcher.cs','Build-Release.ps1','README.md') {
    Copy-Item -LiteralPath (Join-Path $PSScriptRoot $file) -Destination $packaging
}
Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'Start-Here.txt') -Destination $package
Copy-Item -LiteralPath (Join-Path $source 'LICENSE') -Destination $package
$archive = Join-Path $output 'LIBRIX-1.3-Windows-JDK25.zip'
Compress-Archive -LiteralPath $package -DestinationPath $archive
Get-FileHash -LiteralPath $archive -Algorithm SHA256
