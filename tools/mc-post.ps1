param(
    [string]$Text = "",
    [int]$WaitMs = 700,
    [switch]$Shot,
    [switch]$Debug,
    [switch]$HideHud,
    [int]$KeyVk = 0,
    [int]$KeyScan = 0,
    [int]$Key2Vk = 0,
    [int]$Key2Scan = 0,
    [int]$KeyHoldMs = 90,
    [switch]$HoldShot,
    [switch]$Raw
)

# ACT-3 visual harness, focus-free.
#
# WHY NOT keybd_event (the it2 harness): it needs the Minecraft window to own the foreground, and
# Windows refuses foreground stealing from a background process. Measured in this session:
# three consecutive FOCUS_FAILED, i.e. zero frames. This script posts the window messages
# directly instead, which GLFW processes regardless of which window is focused:
#
#   WM_KEYDOWN / WM_KEYUP  -> _glfwWindowProc -> _glfwInputKey -> Minecraft key mapping
#                             (GLFW derives the KEY from the SCANCODE in lParam bits 16..23,
#                              not from wParam, so the scancode is what must be correct)
#   WM_CHAR                -> _glfwWindowProc -> _glfwInputChar -> Screen.charTyped
#                             (this is how the command text is typed: no keyboard layout, no
#                              clipboard, no Ctrl+V)
#
# GLFW keeps its own key table, so a posted WM_KEYDOWN also makes glfwGetKey report "down"
# while the message is being processed - but nothing here depends on that.
#
# Usage:
#   powershell -File tools/mc-post.ps1 -Text "/time set noon"
#   powershell -File tools/mc-post.ps1 -Shot
#   powershell -File tools/mc-post.ps1 -Debug -Shot
#   powershell -File tools/mc-post.ps1 -KeyVk 0x20 -KeyScan 0x39     # raw key tap

Add-Type @"
using System;
using System.Runtime.InteropServices;
public class W {
    [DllImport("user32.dll", SetLastError=true)]
    public static extern bool PostMessage(IntPtr hWnd, uint Msg, IntPtr wParam, IntPtr lParam);
    [DllImport("user32.dll")] public static extern bool ShowWindow(IntPtr hWnd, int nCmdShow);
    [DllImport("user32.dll")] public static extern bool IsIconic(IntPtr hWnd);
    [DllImport("user32.dll")] public static extern bool IsWindowVisible(IntPtr hWnd);
    [DllImport("user32.dll")] public static extern bool GetWindowRect(IntPtr hWnd, out RECT lpRect);
    [StructLayout(LayoutKind.Sequential)] public struct RECT { public int Left, Top, Right, Bottom; }
}
"@

$WM_KEYDOWN = 0x0100
$WM_KEYUP   = 0x0101
$WM_CHAR    = 0x0102

$proc = Get-Process | Where-Object { $_.MainWindowTitle -like "*Minecraft*" } |
        Sort-Object StartTime -Descending | Select-Object -First 1
if (-not $proc) { Write-Output "NO_MINECRAFT_WINDOW"; exit 1 }
$h = $proc.MainWindowHandle
if ($h -eq [IntPtr]::Zero) { Write-Output "NO_HANDLE"; exit 1 }

# Restore without activating: SW_SHOWNOACTIVATE keeps the user's foreground app in front, but the
# window is mapped and GLFW keeps rendering. A minimised window would stop swapping buffers.
if ([W]::IsIconic($h)) { [W]::ShowWindow($h, 4) | Out-Null; Start-Sleep -Milliseconds 400 }
if (-not [W]::IsWindowVisible($h)) { [W]::ShowWindow($h, 4) | Out-Null; Start-Sleep -Milliseconds 400 }

$r = New-Object W+RECT
[W]::GetWindowRect($h, [ref]$r) | Out-Null

function SendKey([int]$vk, [int]$scan, [int]$holdMs = 90) {
    $down = [IntPtr](1 -bor ($scan -shl 16))
    $up   = [IntPtr](1 -bor ($scan -shl 16) -bor 0xC0000000)
    [W]::PostMessage($h, $WM_KEYDOWN, [IntPtr]$vk, $down) | Out-Null
    Start-Sleep -Milliseconds $holdMs
    [W]::PostMessage($h, $WM_KEYUP, [IntPtr]$vk, $up) | Out-Null
    Start-Sleep -Milliseconds 90
}

function SendChar([int]$code) {
    # WM_CHAR wParam is the UTF-16 code unit; lParam reuses the last key's scancode, which GLFW
    # ignores for the char path.
    [W]::PostMessage($h, $WM_CHAR, [IntPtr]$code, [IntPtr]1) | Out-Null
    Start-Sleep -Milliseconds 12
}

# Scancodes (set 1) for the keys this harness needs.
$SC = @{ ESC = 0x01; ENTER = 0x1C; T = 0x14; F1 = 0x3B; F2 = 0x3C; F3 = 0x3D; V = 0x2F; SLASH = 0x35 }

if ($KeyVk -ne 0) {
    if ($HoldShot) {
        # hold the key down, press F2 while it is still held, then release it
        $hd = [IntPtr](1 -bor ($KeyScan -shl 16))
        $hu = [IntPtr](1 -bor ($KeyScan -shl 16) -bor 0xC0000000)
        [W]::PostMessage($h, $WM_KEYDOWN, [IntPtr]$KeyVk, $hd) | Out-Null
        Start-Sleep -Milliseconds 500
        SendKey 0x71 $SC.F2 70
        Start-Sleep -Milliseconds 1300
        [W]::PostMessage($h, $WM_KEYUP, [IntPtr]$KeyVk, $hu) | Out-Null
    } else {
        SendKey $KeyVk $KeyScan $KeyHoldMs
    }
}

if ($Key2Vk -ne 0) {
    # hold two keys down together for KeyHoldMs, then release both
    $d1 = [IntPtr](1 -bor ($KeyScan -shl 16))
    $d2 = [IntPtr](1 -bor ($Key2Scan -shl 16))
    $u1 = [IntPtr](1 -bor ($KeyScan -shl 16) -bor 0xC0000000)
    $u2 = [IntPtr](1 -bor ($Key2Scan -shl 16) -bor 0xC0000000)
    [W]::PostMessage($h, $WM_KEYDOWN, [IntPtr]$KeyVk, $d1) | Out-Null
    [W]::PostMessage($h, $WM_KEYDOWN, [IntPtr]$Key2Vk, $d2) | Out-Null
    Start-Sleep -Milliseconds $KeyHoldMs
    [W]::PostMessage($h, $WM_KEYUP, [IntPtr]$Key2Vk, $u2) | Out-Null
    [W]::PostMessage($h, $WM_KEYUP, [IntPtr]$KeyVk, $u1) | Out-Null
    Start-Sleep -Milliseconds 150
}

if ($Text -ne "") {
    SendKey 0x54 $SC.T 70                      # T: open chat
    Start-Sleep -Milliseconds 450
    foreach ($ch in $Text.ToCharArray()) { SendChar ([int][char]$ch) }
    Start-Sleep -Milliseconds 250
    SendKey 0x0D $SC.ENTER 70                  # Enter: submit
    Start-Sleep -Milliseconds $WaitMs
}

if ($Debug) {
    SendKey 0x72 $SC.F3 70                     # F3 debug overlay
    Start-Sleep -Milliseconds 900
}

if ($HideHud) {
    SendKey 0x70 $SC.F1 70                     # F1: hide HUD
    Start-Sleep -Milliseconds 400
}

if ($Shot) {
    Start-Sleep -Milliseconds 500
    SendKey 0x71 $SC.F2 70                     # F2: screenshot
    Start-Sleep -Milliseconds 1400
}

Write-Output ("OK pid=" + $proc.Id + " rect=" + $r.Left + "," + $r.Top + "," + $r.Right + "," + $r.Bottom + " title=" + $proc.MainWindowTitle)
