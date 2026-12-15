param($src,$res)
Add-Type -AssemblyName System.Drawing
$i=[System.Drawing.Image]::FromFile($src)
foreach($p in @(@('mdpi',48),@('hdpi',72),@('xhdpi',96),@('xxhdpi',144),@('xxxhdpi',192))){
 $d="$res\mipmap-"+$p[0]; New-Item -ItemType Directory -Force $d | Out-Null
 $n=$p[1]; $b=New-Object System.Drawing.Bitmap $n,$n; $g=[System.Drawing.Graphics]::FromImage($b)
 $g.InterpolationMode='HighQualityBicubic'; $g.SmoothingMode='HighQuality'; $g.PixelOffsetMode='HighQuality'
 $g.DrawImage($i,(New-Object System.Drawing.Rectangle 0,0,$n,$n),(New-Object System.Drawing.Rectangle 88,88,848,848),[System.Drawing.GraphicsUnit]::Pixel)
 $b.Save("$d\ic_launcher.png",[System.Drawing.Imaging.ImageFormat]::Png); $b.Save("$d\ic_launcher_round.png",[System.Drawing.Imaging.ImageFormat]::Png); $g.Dispose(); $b.Dispose() }
$i.Dispose()
