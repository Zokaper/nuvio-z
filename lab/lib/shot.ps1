# Photographs one client's window even when it is behind others. The launcher starts the real process, so look at its children too.
param([string]$Root,[int]$Exe,[string]$Out)
Add-Type -AssemblyName System.Drawing
Add-Type 'using System;using System.Runtime.InteropServices;public class W{[DllImport("user32.dll")]public static extern bool SetProcessDpiAwarenessContext(IntPtr c);[DllImport("user32.dll")]public static extern bool PrintWindow(IntPtr h,IntPtr dc,uint f);[StructLayout(LayoutKind.Sequential)]public struct R{public int L,T,Rr,B;}[DllImport("user32.dll")]public static extern bool GetWindowRect(IntPtr h,out R r);}'
[void][W]::SetProcessDpiAwarenessContext([IntPtr](-4))
$ids=@($Exe)+@(Get-CimInstance Win32_Process -Filter "ParentProcessId=$Exe" | % ProcessId)
$p=Get-Process -Id $ids -ErrorAction SilentlyContinue | ? { $_.MainWindowHandle -ne 0 } | Select-Object -First 1
if(-not $p){"no window";exit 1}
$r=New-Object W+R;[void][W]::GetWindowRect($p.MainWindowHandle,[ref]$r)
$b=New-Object Drawing.Bitmap ($r.Rr-$r.L),($r.B-$r.T);$g=[Drawing.Graphics]::FromImage($b);$dc=$g.GetHdc();[void][W]::PrintWindow($p.MainWindowHandle,$dc,2);$g.ReleaseHdc($dc)
$s=New-Object Drawing.Bitmap $b,([int]($b.Width/2)),([int]($b.Height/2));$s.Save($Out)
