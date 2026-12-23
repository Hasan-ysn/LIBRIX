using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Text.RegularExpressions;
using System.Windows.Forms;

internal static class Launcher
{
    [STAThread]
    public static int Main()
    {
        try
        {
            string directory = AppDomain.CurrentDomain.BaseDirectory;
            string jar = Path.Combine(directory, "app", "LIBRIX.jar");
            if (!File.Exists(jar))
                throw new InvalidOperationException("Extract the complete LIBRIX ZIP before running this launcher.");

            string javaw = FindJavaw();
            if (javaw == null)
                throw new InvalidOperationException("Install JDK 25 or newer and set JAVA_HOME to the JDK installation, or add its bin directory to PATH.");

            string localData = Environment.GetEnvironmentVariable("LOCALAPPDATA");
            if (String.IsNullOrWhiteSpace(localData))
                localData = Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData);
            if (String.IsNullOrWhiteSpace(localData))
                throw new InvalidOperationException("The Windows local application data directory could not be determined.");

            string data = Path.Combine(localData, "LIBRIX");
            var start = new ProcessStartInfo(javaw, "-jar \"" + jar + "\" \"" + data + "\"");
            start.WorkingDirectory = directory;
            start.UseShellExecute = false;
            start.CreateNoWindow = true;
            using (Process app = Process.Start(start))
            {
                if (app == null)
                    throw new InvalidOperationException("The Java application could not be started.");
            }
            return 0;
        }
        catch (Exception error)
        {
            MessageBox.Show(error.Message, "LIBRIX", MessageBoxButtons.OK, MessageBoxIcon.Error);
            return 1;
        }
    }

    private static string FindJavaw()
    {
        var candidates = new List<string>();
        string home = Environment.GetEnvironmentVariable("JAVA_HOME");
        if (!String.IsNullOrWhiteSpace(home))
            candidates.Add(Path.Combine(home.Trim().Trim('"'), "bin"));
        string path = Environment.GetEnvironmentVariable("PATH") ?? String.Empty;
        candidates.AddRange(path.Split(Path.PathSeparator));

        var visited = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
        foreach (string candidate in candidates)
        {
            string bin = candidate.Trim().Trim('"');
            if (String.IsNullOrWhiteSpace(bin) || !Path.IsPathRooted(bin) || !visited.Add(bin))
                continue;
            string java = Path.Combine(bin, "java.exe");
            string javaw = Path.Combine(bin, "javaw.exe");
            if (File.Exists(java) && File.Exists(javaw) && IsSupportedJava(java))
                return javaw;
        }
        return null;
    }

    private static bool IsSupportedJava(string java)
    {
        try
        {
            var start = new ProcessStartInfo(java, "-version");
            start.UseShellExecute = false;
            start.CreateNoWindow = true;
            start.RedirectStandardError = true;
            using (Process check = Process.Start(start))
            {
                string version = check.StandardError.ReadToEnd();
                check.WaitForExit();
                Match match = Regex.Match(version, "version\\s+\"(\\d+)");
                int major;
                return check.ExitCode == 0 && match.Success && Int32.TryParse(match.Groups[1].Value, out major) && major >= 25;
            }
        }
        catch (System.ComponentModel.Win32Exception)
        {
            return false;
        }
    }
}
