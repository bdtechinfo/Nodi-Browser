using System;
using System.IO;
using System.Drawing;
using System.Diagnostics;
using System.Threading;
using System.Windows.Forms;
using System.Reflection;
class Check {
 [STAThread] static void Main(string[] args){
  Application.EnableVisualStyles();
  string dir=Path.GetFullPath(args[0]);
  Directory.CreateDirectory(dir);
  var test=new Download{Url=Shared.Parse("https://example.org/sample.mp4"),FileName=Path.Combine(dir,"sample.mp4"),Record=Path.Combine(dir,"test.dat"),Total=100,Validator="\"demo\""};
  test.Save();
  if(args.Length>1){
   var local=new Download{FileName=Path.Combine(dir,Guid.NewGuid().ToString("N")+".mp4")};
   local.Receive((System.Net.HttpWebRequest)System.Net.WebRequest.Create(args[1]));
   if(local.Done!=1048576)throw new Exception("Download size");
   var resume=new Download{FileName=local.FileName+".retry",Total=1048576,Validator="\"demo\""};
   File.WriteAllBytes(resume.Partial,new byte[1024]);
   resume.Receive((System.Net.HttpWebRequest)System.Net.WebRequest.Create(args[1]));
   if(resume.Done!=1048576||File.ReadAllBytes(resume.FileName)[1048575]!=0)throw new Exception("Resume");
   Console.WriteLine("Local transfer and validated resume OK");
  }
  var recovered=Download.Load(test.Record);
  if(recovered.Total!=100||recovered.Validator!=test.Validator||recovered.Status!="Paused")throw new Exception("Recovery");
  if(File.ReadAllText(test.Record).Contains("example.org"))throw new Exception("Plaintext");
  using(var window=(Form)Activator.CreateInstance(typeof(Nodi),true)){
   var add=typeof(Nodi).GetMethod("Attach",BindingFlags.NonPublic|BindingFlags.Instance);
   foreach(string name in new[]{"River.mp4","Workshop.webm","Travel.mp4"}){
    var item=new Download{Url=test.Url,FileName=name,Status=name=="River.mp4"?"Completed":"Paused",Total=104857600,Done=name=="River.mp4"?104857600:44040192};
    add.Invoke(window,new object[]{item});
   }
   window.StartPosition=FormStartPosition.Manual;
   window.Location=new Point(-3000,-3000);
   window.Show();
   window.WindowState=FormWindowState.Normal;
   window.Size=new Size(940,520);
   Application.DoEvents();
   window.PerformLayout();
   typeof(Nodi).GetMethod("RefreshQueue",BindingFlags.NonPublic|BindingFlags.Instance).Invoke(window,null);
   using(var bitmap=new Bitmap(window.Width,window.Height)){
    window.DrawToBitmap(bitmap,new Rectangle(0,0,bitmap.Width,bitmap.Height));
    bitmap.Save(Path.Combine(dir,"desktop.png"));
   }
   var p=Process.GetCurrentProcess();
   var before=p.TotalProcessorTime;
   var clock=Stopwatch.StartNew();
   while(clock.ElapsedMilliseconds<10000){
    Application.DoEvents();
    Thread.Sleep(50);
   }
   p.Refresh();
   Console.WriteLine("Idle sample {0} ms, CPU {1:F1} ms, RAM {2:F1} MiB, private {3:F1} MiB",clock.ElapsedMilliseconds,(p.TotalProcessorTime-before).TotalMilliseconds,p.WorkingSet64/1048576.0,p.PrivateMemorySize64/1048576.0);
  }
  Console.WriteLine("Queue recovery, encryption and render OK");
 }
}
