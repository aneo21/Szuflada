# Builds the Google Play feature graphic (1024 x 500) from the Play icon. Run from the repository root:
#   powershell -ExecutionPolicy Bypass -File tools\make-feature-graphic.ps1

param(
    [string]$Icon = 'docs\store\play-icon-512.png',
    [string]$Output = 'docs\store\feature-graphic-1024x500.png',
    [string]$Title = 'Szuflada',
    [string]$Tagline = "Muzyka i audiobooki
z telefonu i OneDrive"
)

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing

$w = 1024; $h = 500
$bmp = New-Object System.Drawing.Bitmap $w, $h
$g = [System.Drawing.Graphics]::FromImage($bmp)
$g.SmoothingMode = 'AntiAlias'
$g.InterpolationMode = 'HighQualityBicubic'
$g.TextRenderingHint = 'AntiAliasGridFit'

# Background: the icon's dark navy with a soft violet glow behind the icon.
$g.Clear([System.Drawing.ColorTranslator]::FromHtml('#0D0E2A'))
$glow = New-Object System.Drawing.Drawing2D.GraphicsPath
$glow.AddEllipse(-60, -90, 620, 680)
$glowBrush = New-Object System.Drawing.Drawing2D.PathGradientBrush $glow
$glowBrush.CenterColor = [System.Drawing.Color]::FromArgb(90, 124, 58, 237)
$glowBrush.SurroundColors = @([System.Drawing.Color]::FromArgb(0, 13, 14, 42))
$g.FillPath($glowBrush, $glow)

# Icon on the left.
$iconImage = [System.Drawing.Image]::FromFile((Resolve-Path $Icon))
$size = 400
# Clip to the icon's own rounded tile, so its square edges do not show against the glow.
$iy = [int](($h - $size) / 2); $r = 96
$clip = New-Object System.Drawing.Drawing2D.GraphicsPath
$clip.AddArc(50, $iy, $r, $r, 180, 90); $clip.AddArc(50 + $size - $r, $iy, $r, $r, 270, 90)
$clip.AddArc(50 + $size - $r, $iy + $size - $r, $r, $r, 0, 90); $clip.AddArc(50, $iy + $size - $r, $r, $r, 90, 90)
$clip.CloseFigure()
$g.SetClip($clip)
$g.DrawImage($iconImage, 50, $iy, $size, $size)
$g.ResetClip()

# Title with the icon's neon gradient, tagline below.
$titleFont = New-Object System.Drawing.Font 'Segoe UI Semibold', 84, ([System.Drawing.FontStyle]::Regular), ([System.Drawing.GraphicsUnit]::Pixel)
$tagFont = New-Object System.Drawing.Font 'Segoe UI', 30, ([System.Drawing.FontStyle]::Regular), ([System.Drawing.GraphicsUnit]::Pixel)
$x = 480
$titleWidth = $g.MeasureString($Title, $titleFont).Width
$titleRect = New-Object System.Drawing.RectangleF $x, 150, $titleWidth, 110
$blend = New-Object System.Drawing.Drawing2D.ColorBlend 3
$blend.Colors = @(
    [System.Drawing.ColorTranslator]::FromHtml('#4FC3F7'),
    [System.Drawing.ColorTranslator]::FromHtml('#C86BFA'),
    [System.Drawing.ColorTranslator]::FromHtml('#FFB74D'))
$blend.Positions = @(0.0, 0.55, 1.0)
$titleBrush = New-Object System.Drawing.Drawing2D.LinearGradientBrush $titleRect, ([System.Drawing.Color]::White), ([System.Drawing.Color]::White), 0.0
$titleBrush.InterpolationColors = $blend
$g.DrawString($Title, $titleFont, $titleBrush, $titleRect)

$tagBrush = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(225, 230, 232, 255))
$tagRect = New-Object System.Drawing.RectangleF ($x + 4), 270, 520, 90
$g.DrawString($Tagline, $tagFont, $tagBrush, $tagRect)

$g.Dispose(); $iconImage.Dispose()
$bmp.Save((Join-Path (Get-Location) $Output), [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()
Write-Host "Saved $Output"
