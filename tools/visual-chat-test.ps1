Add-Type -AssemblyName System.Windows.Forms
Add-Type @"
using System;
using System.Runtime.InteropServices;
public class W3 {
    [DllImport("user32.dll")] public static extern bool SetForegroundWindow(IntPtr h);
    [DllImport("user32.dll")] public static extern bool ShowWindow(IntPtr h, int c);
    [DllImport("user32.dll")] public static extern IntPtr GetForegroundWindow();
}
"@
$p = Get-Process | Where-Object { $_.MainWindowTitle -like '*Minecraft*' } | Sort-Object StartTime -Descending | Select-Object -First 1
[W3]::ShowWindow($p.MainWindowHandle, 5) | Out-Null
[W3]::SetForegroundWindow($p.MainWindowHandle) | Out-Null
Start-Sleep -Milliseconds 600
$fg = [W3]::GetForegroundWindow()
Write-Output ("focus_ok=" + ($fg -eq $p.MainWindowHandle))
[System.Windows.Forms.SendKeys]::SendWait("t")
Start-Sleep -Milliseconds 800
[System.Windows.Forms.SendKeys]::SendWait("{F2}")
Start-Sleep -Seconds 2
