# Converts a certificate SHA-1 fingerprint (as shown by Play Console or keytool, e.g.
# "FD:5F:31:...:4E") to the base64 "signature hash" that Azure and MSAL use for Android redirects.
#   powershell -ExecutionPolicy Bypass -File tools\sha1-to-base64.ps1 FD:5F:31:03:...
param([Parameter(Mandatory = $true)][string]$Sha1)

$hex = $Sha1 -replace '[^0-9A-Fa-f]', ''
if ($hex.Length -ne 40) { throw "A SHA-1 fingerprint has 40 hex digits, got $($hex.Length)." }
$bytes = for ($i = 0; $i -lt 40; $i += 2) { [Convert]::ToByte($hex.Substring($i, 2), 16) }
[Convert]::ToBase64String([byte[]]$bytes)
