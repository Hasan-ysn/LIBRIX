# Lightweight Windows release

This launcher runs the V1.3 library application from its compiled JAR using a locally installed Java runtime. It searches `JAVA_HOME/bin` and the directories on `PATH` for Java 25 or newer. Application data is stored in `%LOCALAPPDATA%\LIBRIX`. The launcher uses the Windows .NET Framework and is compiled as a GUI executable.

## Build the release

Use Windows, PowerShell, JDK 25, and the standard .NET Framework C# compiler (`csc.exe`). Set `JAVA_HOME` to the JDK installation. Run the build script with an explicit checkout path and a new output directory:

```powershell
.\Build-Release.ps1 -SourceDirectory 'C:\path\to\LIBRIX' -OutputDirectory 'C:\path\to\release-build'
```

The script compiles the Java source with lint diagnostics, creates the runnable JAR with `library.ui.LibrixApp` as the entry point, compiles `Launcher.cs` using the project's icon, and creates the ZIP containing the launcher, JAR, license, packaging source and start instructions. It prints the SHA-256 digest. The ZIP excludes a Java runtime, personal project files and application data.
