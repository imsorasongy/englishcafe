param($f)
Add-Type -AssemblyName System.Drawing
$b=New-Object System.Drawing.Bitmap $f
"$f $($b.PixelFormat) 모서리A=$($b.GetPixel(5,5).A)"
$semi=0;$n=0
for($y=0;$y -lt $b.Height;$y+=4){for($x=0;$x -lt $b.Width;$x+=4){$a=$b.GetPixel($x,$y).A;if($a -gt 0 -and $a -lt 255){$semi++};$n++}}
"반투명 픽셀 비율: $([math]::Round($semi*100/$n,2))%"
