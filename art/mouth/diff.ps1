param($base,$dir)
Add-Type -ReferencedAssemblies System.Drawing -TypeDefinition @"
using System;using System.Drawing;using System.Drawing.Imaging;using System.Runtime.InteropServices;
public static class DF{
 static byte[] L(string f,out int w,out int h){var b=new Bitmap(f);w=b.Width;h=b.Height;var d=b.LockBits(new Rectangle(0,0,w,h),ImageLockMode.ReadOnly,PixelFormat.Format32bppArgb);var p=new byte[d.Stride*h];Marshal.Copy(d.Scan0,p,0,p.Length);b.UnlockBits(d);b.Dispose();return p;}
 public static string Run(string a,string c){int w,h,w2,h2;var p=L(a,out w,out h);var q=L(c,out w2,out h2);if(w!=w2||h!=h2)return "크기 다름 "+w2+"x"+h2;
  int x0=w,y0=h,x1=0,y1=0;long n=0;
  for(int y=0;y<h;y++)for(int x=0;x<w;x++){int i=(y*w+x)*4;int dd=Math.Abs(p[i]-q[i])+Math.Abs(p[i+1]-q[i+1])+Math.Abs(p[i+2]-q[i+2]);if(dd>60){n++;if(x<x0)x0=x;if(y<y0)y0=y;if(x>x1)x1=x;if(y>y1)y1=y;}}
  return "바뀐 점 "+n+" 범위 x"+x0+"-"+x1+" y"+y0+"-"+y1;}}
"@
Get-ChildItem $dir -Filter *.png | ForEach-Object { $_.Name + ": " + [DF]::Run($base,$_.FullName) }
