$ErrorActionPreference='Stop'
$f='src\test\java\com\modscreating\unlimitedspace\core\worldgen\DiagHMeasurement.java'
$lines=[System.Collections.ArrayList](Get-Content $f)
$keep=@()
foreach($l in $lines){
  if($l -match '[\x00-\x08\x0B\x0C\x0E-\x1F]'){ continue }
  $keep+=$l
}
# drop duplicate import lines
$seen=@{}
$out=@()
foreach($l in $keep){
  if($l -match '^import '){
    if($seen.ContainsKey($l)){ continue }
    $seen[$l]=$true
  }
  $out+=$l
}
$out | Set-Content $f -Encoding UTF8
Write-Output ("lines=" + $out.Count)
