# ACT-3 E: compose a "frame / reference" panel for one family.
#
# Left  = the frame captured in game (docs/visual/shots/it3/<family>_..._2_aerial.png)
# Right = the reference photo for that family (References/<Family>/<file>)
#
# System.Drawing is used because the machine has no ImageMagick and no Pillow; it ships with
# Windows PowerShell, so the panel is reproducible without installing anything.

param(
    [Parameter(Mandatory = $true)][string]$Frame,
    [string]$Reference = "",
    [Parameter(Mandatory = $true)][string]$Out,
    [Parameter(Mandatory = $true)][string]$Title,
    [string]$RightLabel = "reference"
)

Add-Type -AssemblyName System.Drawing

function Load-Scaled([string]$path, [int]$height) {
    $img = [System.Drawing.Image]::FromFile($path)
    $w = [int][math]::Round($img.Width * ($height / [double]$img.Height))
    $bmp = New-Object System.Drawing.Bitmap($w, $height)
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $g.DrawImage($img, 0, 0, $w, $height)
    $g.Dispose()
    $img.Dispose()
    return $bmp
}

$h = 420
$left = Load-Scaled $Frame $h
$right = $null
if ($Reference -ne "") { $right = Load-Scaled $Reference $h }

$gap = 10
$pad = 10
$titleH = 30
$totalW = $left.Width + $pad * 2 + $(if ($right) { $right.Width + $gap } else { 0 })
$totalH = $h + $pad * 2 + $titleH

$canvas = New-Object System.Drawing.Bitmap($totalW, $totalH)
$g = [System.Drawing.Graphics]::FromImage($canvas)
$g.Clear([System.Drawing.Color]::FromArgb(24, 24, 28))
$font = New-Object System.Drawing.Font("Consolas", 12, [System.Drawing.FontStyle]::Bold)
$small = New-Object System.Drawing.Font("Consolas", 9)
$white = [System.Drawing.Brushes]::White
$grey = [System.Drawing.Brushes]::LightGray

$g.DrawString($Title, $font, $white, $pad, 6)
$g.DrawImage($left, $pad, $titleH + $pad)
$g.DrawString("in game", $small, $grey, $pad + 4, $titleH + $pad + 4)
if ($right) {
    $rx = $pad + $left.Width + $gap
    $g.DrawImage($right, $rx, $titleH + $pad)
    $g.DrawString($RightLabel, $small, $grey, $rx + 4, $titleH + $pad + 4)
}
$g.Dispose()

$canvas.Save($Out, [System.Drawing.Imaging.ImageFormat]::Png)
$canvas.Dispose()
$left.Dispose()
if ($right) { $right.Dispose() }
Write-Output ("panel " + $Out)
