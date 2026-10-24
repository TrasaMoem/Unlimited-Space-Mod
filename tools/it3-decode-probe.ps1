# ACT-3 E: can this machine decode the reference photos at all?
# The References/*.jpg files are actually RIFF/WEBP (measured: magic bytes 52 49 46 46), and GDI+
# answers "out of memory" for a codec it does not have. This probe tries the three decoders that
# exist on a stock Windows box and prints which one works, so the panel script can pick a path.
param([string]$Path = "C:\Users\trasa\OneDrive\Desktop\UnlimitedSpace project full\unlimitedSpaceFolder\References\Earthlike\earthlike1.jpg")

Add-Type -AssemblyName PresentationCore

try {
    $dec = [System.Windows.Media.Imaging.BitmapDecoder]::Create(
        [Uri]$Path,
        [System.Windows.Media.Imaging.BitmapCreateOptions]::PreservePixelFormat,
        [System.Windows.Media.Imaging.BitmapCacheOption]::OnLoad)
    Write-Output ("WIC OK frames=" + $dec.Frames.Count + " size=" + $dec.Frames[0].PixelWidth + "x" + $dec.Frames[0].PixelHeight)
} catch {
    Write-Output ("WIC FAIL: " + $_.Exception.Message)
}
