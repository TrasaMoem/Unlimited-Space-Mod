param(
    [string]$Chat = "",
    [switch]$Shot,
    [switch]$HideHud,
    [switch]$Debug,
    [int]$Key = 0,
    [int]$WaitMs = 700
)

# ACT-Q visual harness: focus the dev client, run ONE chat command, optionally press F2.
#
# WHY RAW VK CODES: the host has a Russian keyboard layout, so SendKeys characters do not map to
# the physical keys Minecraft binds (SendKeys("t") does not open chat, SendKeys("/") lands in the
# hotbar as a digit). keybd_event with explicit VK codes is layout independent.
#
# Chat text is pasted from the clipboard (Ctrl+V), so no character mapping is involved at all.
#
# Usage:
#   powershell -File tools/visual-shot.ps1 -Chat "/time set noon"
#   powershell -File tools/visual-shot.ps1 -Chat "/tp @s 0 120 0 0 0" -Shot

Add-Type @"
using System;
using System.Runtime.InteropServices;
public class Key {
    [DllImport("user32.dll")] public static extern void keybd_event(byte bVk, byte bScan, uint dwFlags, UIntPtr dwExtraInfo);
    [DllImport("user32.dll")] public static extern bool SetForegroundWindow(IntPtr hWnd);
    [DllImport("user32.dll")] public static extern bool ShowWindow(IntPtr hWnd, int nCmdShow);
    [DllImport("user32.dll")] public static extern bool IsIconic(IntPtr hWnd);
    [DllImport("user32.dll")] public static extern IntPtr GetForegroundWindow();
}
"@

function Tap([int]$vk, [int]$ms = 60) {
    [Key]::keybd_event([byte]$vk, 0, 0, [UIntPtr]::Zero)
    Start-Sleep -Milliseconds $ms
    [Key]::keybd_event([byte]$vk, 0, 2, [UIntPtr]::Zero)
    Start-Sleep -Milliseconds 120
}

$proc = Get-Process | Where-Object { $_.MainWindowTitle -like "*Minecraft*" } |
        Sort-Object StartTime -Descending | Select-Object -First 1
if (-not $proc) { Write-Output "NO_MINECRAFT_WINDOW"; exit 1 }

$h = $proc.MainWindowHandle
if ([Key]::IsIconic($h)) { [Key]::ShowWindow($h, 9) | Out-Null }
[Key]::ShowWindow($h, 5) | Out-Null
[Key]::SetForegroundWindow($h) | Out-Null
Start-Sleep -Milliseconds 500

$focus = ([Key]::GetForegroundWindow() -eq $h)
if (-not $focus) { Write-Output "FOCUS_FAILED"; exit 2 }

if ($Key -ne 0) {
    Tap $Key 100
    Start-Sleep -Milliseconds 250
}

if ($Chat -ne "") {
    Set-Clipboard -Value $Chat
    Tap 0x54          # T - open chat (physical key, layout independent)
    Start-Sleep -Milliseconds 350
    [Key]::keybd_event(0x11, 0, 0, [UIntPtr]::Zero)   # Ctrl down
    Start-Sleep -Milliseconds 60
    Tap 0x56          # V
    [Key]::keybd_event(0x11, 0, 2, [UIntPtr]::Zero)   # Ctrl up
    Start-Sleep -Milliseconds 350
    Tap 0x0D          # Enter
    Start-Sleep -Milliseconds $WaitMs
}

if ($Debug) {
    Tap 0x72          # F3 - debug overlay (targeted block / biome / coordinates)
    Start-Sleep -Milliseconds 900
}

if ($HideHud) {
    Tap 0x70          # F1
    Start-Sleep -Milliseconds 400
}

if ($Shot) {
    Start-Sleep -Milliseconds 400
    Tap 0x71          # F2
    Start-Sleep -Milliseconds 1000
}

Write-Output ("OK pid=" + $proc.Id + " focus=" + $focus + " title=" + $proc.MainWindowTitle)
