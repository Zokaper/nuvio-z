# Asks for the Apple ID that signs the lab's iPhone apps. The password goes to Apple and to Windows Credential Manager, nowhere else.
$lab = Join-Path $env:LOCALAPPDATA 'nuvio-lab'
$env:LAB_CODE_FILE = Join-Path $lab 'apple-code.txt'
Remove-Item $env:LAB_CODE_FILE -ErrorAction SilentlyContinue
Write-Host "Nuvio Z lab: sign in with the Apple ID for the test iPhone`n"
$email = Read-Host 'Apple ID (e-mail)'
$secret = Read-Host 'Password' -AsSecureString
$plain = [Runtime.InteropServices.Marshal]::PtrToStringBSTR([Runtime.InteropServices.Marshal]::SecureStringToBSTR($secret))
$info = New-Object Diagnostics.ProcessStartInfo (Join-Path $lab 'lab_iphone.exe'), 'signin'
$info.UseShellExecute = $false; $info.RedirectStandardInput = $true; $info.RedirectStandardOutput = $true
$p = [Diagnostics.Process]::Start($info)
$bytes = [Text.Encoding]::UTF8.GetBytes("$email`n$plain`n"); $p.StandardInput.BaseStream.Write($bytes, 0, $bytes.Length); $p.StandardInput.BaseStream.Flush(); $p.StandardInput.Close(); $plain = $null
Write-Host "`nAsking Apple..."
while ($null -ne ($line = $p.StandardOutput.ReadLine())) {
    if ($line -like 'APPLE ASKS*') { Set-Content -Path $env:LAB_CODE_FILE -Value (Read-Host 'Code from Apple (6 digits)') -Encoding ascii } else { Write-Host $line; Set-Content -Path (Join-Path $lab 'signin-result.txt') -Value $line }
}
Read-Host "`nDone, you can close this window"
