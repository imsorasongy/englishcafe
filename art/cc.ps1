param($f,$out)
Add-Type -ReferencedAssemblies System.Drawing -TypeDefinition @"
using System;using System.Collections.Generic;using System.Drawing;using System.Drawing.Imaging;using System.Runtime.InteropServices;
public static class CC{public static string Run(string f,string prev){
 var src=new Bitmap(f);var b=new Bitmap(src);src.Dispose();int W=b.Width,H=b.Height;
 var d=b.LockBits(new Rectangle(0,0,W,H),ImageLockMode.ReadWrite,PixelFormat.Format32bppArgb);
 int n=d.Stride*H;var p=new byte[n];Marshal.Copy(d.Scan0,p,0,n);
 var lab=new int[W*H];int id=0;var sizes=new List<int>{0};var q=new Queue<int>();
 for(int s=0;s<W*H;s++){if(lab[s]!=0||p[s*4+3]==0)continue;id++;int c=0;lab[s]=id;q.Enqueue(s);
  while(q.Count>0){int k=q.Dequeue();c++;int x=k%W,y=k/W;
   for(int dy=-1;dy<=1;dy++)for(int dx=-1;dx<=1;dx++){int nx=x+dx,ny=y+dy;if(nx<0||ny<0||nx>=W||ny>=H)continue;int m=ny*W+nx;if(lab[m]==0&&p[m*4+3]>0){lab[m]=id;q.Enqueue(m);}}}
  sizes.Add(c);}
 int rm=0;for(int i=0;i<W*H;i++){if(lab[i]>0&&sizes[lab[i]]<3000){p[i*4+3]=0;rm++;}}
 Marshal.Copy(p,0,d.Scan0,n);b.UnlockBits(d);b.Save(f,ImageFormat.Png);
 var w=new Bitmap(W,H);var g=Graphics.FromImage(w);g.Clear(Color.FromArgb(247,238,227));g.DrawImage(b,0,0,W,H);w.Save(prev,ImageFormat.Png);g.Dispose();w.Dispose();b.Dispose();
 return "조각 "+id+"개, 지운 점 "+rm;}}
"@
[CC]::Run($f,$out)
