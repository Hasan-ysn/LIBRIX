# Build and verification

## Requirements

- JDK 25, including `javac` and `java`.
- PowerShell on Windows. A graphical desktop is needed for Swing smoke verification.
- No additional Java libraries or application server.

For a source run, open PowerShell in the repository root and set `JAVA_HOME` to the location of the installed JDK 25. Run `.\run.ps1`. Alternatively use direct JDK commands:

```powershell
$javac = Join-Path $env:JAVA_HOME 'bin\javac.exe'
$java = Join-Path $env:JAVA_HOME 'bin\java.exe'
$sources = @(Get-ChildItem src -Recurse -Filter '*.java' | ForEach-Object FullName)
$tests = @(Get-ChildItem tests -Filter '*.java' | ForEach-Object FullName)
& $javac -encoding UTF-8 -Xlint:all -d out\verify @sources @tests
if ($LASTEXITCODE -ne 0) { throw 'Compilation failed' }
& $java -cp out\verify library.ui.LibrixApp data-demo
```

The original console entry point is `library.Demo`. To compare the nine expected lines from the current source and the academic version, run each using its own build tree.

```powershell
$actual = @(& $java -cp out\verify library.Demo)
if ($LASTEXITCODE -ne 0) { throw 'Demo failed' }
$expected = @(Get-Content tests\expected-demo.txt)
if (($actual -join "`n") -cne ($expected -join "`n")) { throw 'Demo differs' }
```

## Regression and smoke tests

The standalone Java tests use isolated folders. Run from the current root after compilation, with the `$java` variable from the previous block. The file-backed tests require a filesystem that supports replacing files atomically.

```powershell
$data = Join-Path $PWD.Path ('out\checks-' + [guid]::NewGuid().ToString('N'))
$tmp = Join-Path $data 'tmp'
New-Item -ItemType Directory -Path $tmp -Force | Out-Null
foreach ($name in 'Phase1Checks','Phase2Checks') {
    & $java "-Djava.io.tmpdir=$tmp" -cp out\verify $name
    if ($LASTEXITCODE -ne 0) { throw "$name failed" }
}
foreach ($mode in 'write','read') {
    & $java "-Djava.io.tmpdir=$tmp" -cp out\verify StorageChecks $mode (Join-Path $data 'storage')
    if ($LASTEXITCODE -ne 0) { throw "StorageChecks $mode failed" }
}
foreach ($name in 'LoanChecks','DeadlineChecks','MaintenanceChecks','DesktopBackendChecks','DesktopFilesChecks','BatchBorrowChecks','RecommendationChecks','RatingChecks','library.PenaltyChecks','DesktopSmoke') {
    & $java "-Djava.io.tmpdir=$tmp" -cp out\verify $name (Join-Path $data $name)
    if ($LASTEXITCODE -ne 0) { throw "$name failed" }
}
```

`DesktopSmoke` opens and exercises the actual Swing application, writes genuine screenshots and verifies the resulting file state. Its temporary test account and sample records are isolated under `out/`.

### Verified V1.3 regression on Windows 11 with JDK 25.0.2

| Test suite | Passed assertions |
| --- | ---: |
| Phase 1 model | 44 |
| Phase 2 library behavior | 66 |
| XML storage (writer + reader) | 50 |
| Loan ownership/history | 51 |
| Deadlines | 42 |
| Maintenance | 32 |
| Desktop backend and local files | 53 |
| Batch borrowing | 26 |
| Recommendations | 22 |
| Ratings | 18 |
| Penalties | 20 |
| **Total** | **424** |

The exact nine-line console comparison and Windows Swing smoke passed separately. An initial batch test could not replace a file in the sandbox temporary directory. Setting `java.io.tmpdir` to the isolated writable workspace allowed the complete batch suite to pass without implementation changes.

V1.0 (stored in `versions/V1.0/`) compiled and passed 44 foundation and 66 backend assertions plus the nine-line demo. V1.1 and V1.2 compiled independently and each produced the matching console output. Their extended assertions were not rerun independently during this revision.

## Windows portable build

The original V1.3 portable archive contains the executable, application JAR, bundled Java runtime, runtime notices and start instructions. Extract the complete archive and open `LIBRIX.exe`. No separately installed Java runtime is needed for this package. Its local workspace defaults to `%LOCALAPPDATA%\LIBRIX`.

The existing archive was reviewed for embedded application data and unsafe archive paths, and successfully started from a different working directory with isolated local app data and Java excluded from PATH. The launched window came from the bundled `javaw.exe`. All 62 application class entries match the independently compiled V1.3 source byte for byte. The Windows launcher is unsigned. The original release's native launcher and supplementary `PortableLauncher` sources were not present in the saved project source snapshots, so the exact release binary is not reproducibly buildable from the staged root alone. Its launch does not establish compatibility with other Windows versions.

The historical runtime-bundled archive is preserved privately. Its verified SHA-256 digest is:

```text
C2AE674EAD3CAF7344041F9FB3AEB1C4C98956A8B4258D856D798A1AE1ECC5F3
```

## Lightweight Windows executable

The source-controlled [Windows packaging scripts](../packaging/windows/README.md) compile a small GUI launcher and the V1.3 application JAR. The resulting ZIP requires an installed JDK 25 or newer. It includes the launcher source, build script, MIT license and start instructions without bundling Java. The extracted package was successfully launched from a path containing spaces using both `JAVA_HOME` and `PATH` with isolated local account data. All 62 application classes match the earlier verified V1.3 build. The launcher is unsigned.

[Download the published lightweight Windows release v1.3.0](https://github.com/Hasan-ysn/LIBRIX/releases/tag/v1.3.0). The public asset matches the verified package.

SHA-256 of the verified lightweight release: `999564CDD70B29E98C6822D4CEE864C8691DE7E157ACD5E196DE3C943A6053BA`.
