param($f)
Add-Type -AssemblyName System.Drawing
Add-Type -ReferencedAssemblies System.Drawing -TypeDefinition @"
using System;using System.Drawing;using System.Drawing.Imaging;using System.Runtime.InteropServices;
public static class FA{public static string Run(string f){
 var src=new Bitmap(f);var b=new Bitmap(src);src.Dispose();
 var d=b.LockBits(new Rectangle(0,0,b.Width,b.Height),ImageLockMode.ReadWrite,PixelFormat.Format32bppArgb);
 int n=d.Stride*b.Height;var p=new byte[n];Marshal.Copy(d.Scan0,p,0,n);int up=0,cut=0;
 for(int i=3;i<n;i+=4){byte a=p[i];if(a>=200&&a<255){p[i]=255;up++;}else if(a>0&&a<50){p[i]=0;cut++;}}
 Marshal.Copy(p,0,d.Scan0,n);b.UnlockBits(d);b.Save(f,ImageFormat.Png);b.Dispose();return f+" 불투명으로="+up+" 지움="+cut;}}
"@
[FA]::Run($f)
