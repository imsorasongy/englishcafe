param($src,$dst,[int]$w)
Add-Type -AssemblyName System.Drawing
$i=[System.Drawing.Image]::FromFile($src); $h=[int]($i.Height*$w/$i.Width)
$b=New-Object System.Drawing.Bitmap $w,$h; $g=[System.Drawing.Graphics]::FromImage($b)
$g.InterpolationMode='HighQualityBicubic'; $g.DrawImage($i,0,0,$w,$h)
if($dst -like '*.jpg'){ $b.Save($dst,[System.Drawing.Imaging.ImageFormat]::Jpeg) } else { $b.Save($dst,[System.Drawing.Imaging.ImageFormat]::Png) }
$g.Dispose();$b.Dispose();$i.Dispose()
