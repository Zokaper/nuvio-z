# Asks for the Apple ID that signs the lab's iPhone apps. The password goes to Apple and to Windows Credential Manager, nowhere else.
$lab = Join-Path $env:LOCALAPPDATA 'nuvio-lab'
$env:LAB_CODE_FILE = Join-Path $lab 'apple-code.txt'
Remove-Item $env:LAB_CODE_FILE -ErrorAction SilentlyContinue
Write-Host "Nuvio Z lab: sign in with the Apple ID for the test iPhone`n"
$email = Read-Host 'Apple ID (e-mail)'
$secret = Read-Host 'Password' -AsSecureString
$plain = [Runtime.InteropServices.Marshal]::PtrToStringBSTR([Runtime.InteropServices.Marshal]::SecureStringToBSTR($secret))
# Ctrl+V here can type one hidden character instead of pasting, and another keyboard language types other letters. Stop before Apple counts it.
if ($plain.Length -lt 8 -or $plain -match '[^\x20-\x7E]' -or $plain -ne $plain.Trim()) {
    Write-Host "`nNot sent to Apple: got $($plain.Length) characters, and it is too short, has a space at an end, or has characters that are not on an English keyboard."
    Write-Host 'Paste with a right-click, not Ctrl+V, and check the keyboard language. Then run this again.'
    $plain = $null; Read-Host 'Press Enter to close'; exit 1
}
if ((Read-Host "The password has $($plain.Length) characters. Right? Send it to Apple? (y/n)") -ne 'y') { $plain = $null; exit 1 }
$info = New-Object Diagnostics.ProcessStartInfo (Join-Path $lab 'lab_iphone.exe'), 'signin'
$info.UseShellExecute = $false; $info.RedirectStandardInput = $true; $info.RedirectStandardOutput = $true
$p = [Diagnostics.Process]::Start($info)
$bytes = [Text.Encoding]::UTF8.GetBytes("$email`n$plain`n"); $p.StandardInput.BaseStream.Write($bytes, 0, $bytes.Length); $p.StandardInput.BaseStream.Flush(); $p.StandardInput.Close(); $plain = $null
Write-Host "`nAsking Apple..."
while ($null -ne ($line = $p.StandardOutput.ReadLine())) {
    if ($line -like 'APPLE ASKS*') { Set-Content -Path $env:LAB_CODE_FILE -Value (Read-Host 'Code from Apple (6 digits)') -Encoding ascii } else { Write-Host $line; Set-Content -Path (Join-Path $lab 'signin-result.txt') -Value $line }
}
Read-Host "`nDone, you can close this window"
