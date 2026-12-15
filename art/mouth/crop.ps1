param($src,$dst,[int]$x,[int]$y,[int]$w,[int]$h)
Add-Type -AssemblyName System.Drawing
$i=[System.Drawing.Image]::FromFile($src)
$s=New-Object System.Drawing.Bitmap 768,768; $g=[System.Drawing.Graphics]::FromImage($s); $g.InterpolationMode='HighQualityBicubic'; $g.DrawImage($i,0,0,768,768)
$c=$s.Clone((New-Object System.Drawing.Rectangle $x,$y,$w,$h),$s.PixelFormat); $c.Save($dst,[System.Drawing.Imaging.ImageFormat]::Png)
$c.Dispose();$g.Dispose();$s.Dispose();$i.Dispose()
