# Builds the launcher icons and the Google Play icon from the source logo.
#
# The source is a rounded dark tile on a white background. The tile is cut out (without its light
# rim and shadow) and drawn on its own background colour, so that Android's icon mask only ever
# shows the tile's inside. Run from the repository root:
#   powershell -ExecutionPolicy Bypass -File tools\make-icons.ps1 [-Preview]

param(
    [string]$Source = 'docs\ikona neon.png',
    # Tile bounds and corner radius in the source image, in pixels.
    [int]$Left = 72, [int]$Top = 77, [int]$Right = 1178, [int]$Bottom = 1179, [int]$Radius = 300,
    # How far inside the tile edge to cut, and how soft the cut is, in source pixels.
    [double]$Inset = 45, [double]$Feather = 30,
    [string]$Background = '#0D0E2A',
    # Share of the 108 dp adaptive icon canvas taken by the tile (72 dp is the visible area).
    [double]$TileDp = 72,
    [switch]$Preview
)

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
$code = @'
using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Drawing.Imaging;
using System.Runtime.InteropServices;

public static class SzufladaIcons {
    public static Bitmap CutTile(Bitmap src, int left, int top, int right, int bottom, int radius, double inset, double feather) {
        int w = right - left + 1, h = bottom - top + 1, side = Math.Max(w, h);
        var tile = new Bitmap(side, side, PixelFormat.Format32bppArgb);
        var sd = src.LockBits(new Rectangle(0, 0, src.Width, src.Height), ImageLockMode.ReadOnly, PixelFormat.Format32bppArgb);
        var td = tile.LockBits(new Rectangle(0, 0, side, side), ImageLockMode.WriteOnly, PixelFormat.Format32bppArgb);
        var s = new byte[sd.Stride * src.Height]; Marshal.Copy(sd.Scan0, s, 0, s.Length);
        var t = new byte[td.Stride * side];
        int ox = (side - w) / 2, oy = (side - h) / 2;
        double r = Math.Max(1, radius - inset * 0.5);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            double px = x + 0.5, py = y + 0.5;
            double cx = Math.Max(r + inset - px, px - (w - r - inset));
            double cy = Math.Max(r + inset - py, py - (h - r - inset));
            // Signed distance to the rounded rectangle: negative inside, positive outside.
            double dist = (cx <= 0 && cy <= 0)
                ? Math.Max(cx, cy) - r
                : Math.Sqrt(Math.Max(0, cx) * Math.Max(0, cx) + Math.Max(0, cy) * Math.Max(0, cy)) - r;
            double a = Math.Min(1, Math.Max(0, 0.5 - dist / feather));
            int si = (top + y) * sd.Stride + (left + x) * 4, ti = (oy + y) * td.Stride + (ox + x) * 4;
            t[ti] = s[si]; t[ti + 1] = s[si + 1]; t[ti + 2] = s[si + 2]; t[ti + 3] = (byte)(a * 255);
        }
        Marshal.Copy(t, 0, td.Scan0, t.Length);
        src.UnlockBits(sd); tile.UnlockBits(td);
        return tile;
    }

    public static Bitmap Compose(Bitmap tile, int size, double tileFraction, Color bg) {
        var bmp = new Bitmap(size, size, PixelFormat.Format32bppArgb);
        using (var g = Graphics.FromImage(bmp)) {
            g.Clear(bg);
            g.InterpolationMode = InterpolationMode.HighQualityBicubic;
            g.PixelOffsetMode = PixelOffsetMode.HighQuality;
            g.CompositingQuality = CompositingQuality.HighQuality;
            double side = size * tileFraction, o = (size - side) / 2;
            g.DrawImage(tile, new RectangleF((float)o, (float)o, (float)side, (float)side));
        }
        return bmp;
    }

    // White glyph for themed icons: opacity follows how much brighter a pixel is than the background.
    public static Bitmap Monochrome(Bitmap composed, Color bg) {
        int n = composed.Width;
        var m = new Bitmap(n, n, PixelFormat.Format32bppArgb);
        var cd = composed.LockBits(new Rectangle(0, 0, n, n), ImageLockMode.ReadOnly, PixelFormat.Format32bppArgb);
        var md = m.LockBits(new Rectangle(0, 0, n, n), ImageLockMode.WriteOnly, PixelFormat.Format32bppArgb);
        var c = new byte[cd.Stride * n]; Marshal.Copy(cd.Scan0, c, 0, c.Length);
        var o = new byte[md.Stride * n];
        double bgL = 0.2126 * bg.R + 0.7152 * bg.G + 0.0722 * bg.B;
        for (int i = 0; i < c.Length; i += 4) {
            double l = 0.2126 * c[i + 2] + 0.7152 * c[i + 1] + 0.0722 * c[i];
            double a = Math.Min(1, Math.Max(0, (l - bgL - 30) / 110));
            o[i] = 255; o[i + 1] = 255; o[i + 2] = 255; o[i + 3] = (byte)(a * 255);
        }
        Marshal.Copy(o, 0, md.Scan0, o.Length);
        composed.UnlockBits(cd); m.UnlockBits(md);
        return m;
    }
}
'@
if (-not ('SzufladaIcons' -as [type])) { Add-Type -TypeDefinition $code -ReferencedAssemblies System.Drawing }

$root = (Get-Location).Path
$bg = [System.Drawing.ColorTranslator]::FromHtml($Background)
$src = [System.Drawing.Bitmap]::FromFile((Resolve-Path $Source))
$tile = [SzufladaIcons]::CutTile($src, $Left, $Top, $Right, $Bottom, $Radius, $Inset, $Feather)
$fraction = $TileDp / 108.0
$png = [System.Drawing.Imaging.ImageFormat]::Png

if ($Preview) {
    $p = [SzufladaIcons]::Compose($tile, 432, $fraction, $bg)
    $out = Join-Path $env:TEMP 'szuflada-icon-preview.png'
    $p.Save($out, $png); $p.Dispose()
    Write-Output $out
} else {
    $res = Join-Path $root 'app\src\main\res'
    $densities = [ordered]@{ mdpi = 108; hdpi = 162; xhdpi = 216; xxhdpi = 324; xxxhdpi = 432 }
    foreach ($name in $densities.Keys) {
        $dir = Join-Path $res "mipmap-$name"
        New-Item -ItemType Directory -Force $dir | Out-Null
        $fg = [SzufladaIcons]::Compose($tile, $densities[$name], $fraction, $bg)
        $fg.Save((Join-Path $dir 'ic_launcher_foreground.png'), $png)
        $mono = [SzufladaIcons]::Monochrome($fg, $bg)
        $mono.Save((Join-Path $dir 'ic_launcher_monochrome.png'), $png)
        $fg.Dispose(); $mono.Dispose()
    }
    # Google Play: 512 x 512, full square; Play rounds the corners itself.
    $store = Join-Path $root 'docs\store'
    New-Item -ItemType Directory -Force $store | Out-Null
    $play = [SzufladaIcons]::Compose($tile, 512, 1.0, $bg)
    $play.Save((Join-Path $store 'play-icon-512.png'), $png); $play.Dispose()
    Write-Output 'Icons written.'
}
$tile.Dispose(); $src.Dispose()
