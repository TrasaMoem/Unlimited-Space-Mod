# PROG RUN 5: build the it5 "frame / reference" panels for every family that has a reference photo.
#
# Left  = the frame captured in game (docs/visual/shots/it4/<family>_..._2_aerial.png)
# Right = the reference photo for that family (References/<Family>/<file>)
#
# MEASURED, two things this script exists because of:
#  1. every file in References/* is a RIFF/WEBP with a .jpg extension (magic bytes 52 49 46 46),
#     and GDI+ answers "out of memory" for a codec it does not have - so the reference is first
#     decoded with WIC (PresentationCore) and re-encoded as PNG, which GDI+ can read.
#  2. relative paths made every FromFile() fail: the PowerShell tool's working directory is NOT the
#     project directory, so every path here is absolute.
#
# System.Drawing is used for the composition because the machine has no ImageMagick and no Pillow.

param([string]$Root = "C:\Users\trasa\OneDrive\Desktop\UnlimitedSpace project full\unlimitedSpaceFolder")

$ErrorActionPreference = "Stop"
Add-Type -AssemblyName PresentationCore
Add-Type -AssemblyName System.Drawing

$it5 = Join-Path $Root "docs\visual\shots\it5"
$refDir = Join-Path $it5 "ref"
New-Item -ItemType Directory -Force -Path $refDir | Out-Null

function Convert-ToPng([string]$inPath, [string]$outPath) {
    $dec = [System.Windows.Media.Imaging.BitmapDecoder]::Create(
        [Uri]$inPath,
        [System.Windows.Media.Imaging.BitmapCreateOptions]::PreservePixelFormat,
        [System.Windows.Media.Imaging.BitmapCacheOption]::OnLoad)
    $frame = $dec.Frames[0]
    $conv = New-Object System.Windows.Media.Imaging.FormatConvertedBitmap(
        $frame, [System.Windows.Media.PixelFormats]::Pbgra32, $null, 0)
    $enc = New-Object System.Windows.Media.Imaging.PngBitmapEncoder
    $enc.Frames.Add([System.Windows.Media.Imaging.BitmapFrame]::Create($conv))
    $fs = [System.IO.File]::Create($outPath)
    $enc.Save($fs)
    $fs.Close()
    Write-Output ("ref  " + (Split-Path $inPath -Leaf) + " -> " + (Split-Path $outPath -Leaf))
}

$jobs = @(
    @{ f = "FOREST";   frame = "FOREST_system_0013_planet_01_2_aerial.png";   ref = "Earthlike\earthlike4.jpg";  title = "FOREST  system_0013_planet_01  (19234)" },
    @{ f = "ICE";      frame = "ICE_system_0000_planet_03_2_aerial.png";      ref = "Iced\ice1.jpg";             title = "ICE  system_0000_planet_03  (19234)" },
    @{ f = "DESERT";   frame = "DESERT_system_0005_planet_01_2_aerial.png";   ref = "Desert\dunes1.jpg";         title = "DESERT  system_0005_planet_01  (19234)" },
    @{ f = "ROCKY";    frame = "ROCKY_system_0002_planet_01_2_aerial.png";    ref = "Rocky\rock1.jpg";           title = "ROCKY  system_0002_planet_01  (19234)" },
    @{ f = "OCEANIC";  frame = "OCEANIC_system_0001_planet_01_3_ocean.png";  ref = "Oceanic\Oceanic1.jpg";      title = "OCEANIC  system_0001_planet_01  (19234)  water camera" },
    @{ f = "VOLCANIC"; frame = "VOLCANIC_system_0000_planet_00_2_aerial.png"; ref = "Volcanic\volcanic1.jpg";     title = "VOLCANIC  system_0000_planet_00  (19234)" },
    @{ f = "VOLCANIC_LAVA"; frame = "LAVASITE_system_0000_planet_00_2_aerial.png"; ref = "Volcanic\volcanic2.jpg"; title = "VOLCANIC  lava site  (19234)" }
)

foreach ($j in $jobs) {
    $refIn = Join-Path $Root ("References\" + $j.ref)
    $refPng = Join-Path $refDir ((Split-Path $j.ref -Leaf) + ".png")
    Convert-ToPng $refIn $refPng
    & (Join-Path $Root "tools\it5-panel.ps1") `
        -Frame (Join-Path $it5 $j.frame) `
        -Reference $refPng `
        -Out (Join-Path $it5 ("PANEL_" + $j.f + ".png")) `
        -Title $j.title `
        -RightLabel ("References/" + ($j.ref -split "\\")[0])
}

# BARREN has no reference folder at all, so it gets no panel - the report says so instead of
# inventing a Mars photo.
Write-Output "BARREN: no References folder -> no panel (recorded in the report)"
