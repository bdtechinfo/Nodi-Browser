using System;
using System.IO;
#if !UNINSTALLER_ONLY
using System.IO.Compression;
#endif
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Windows.Forms;
using System.Diagnostics;
using System.Reflection;
using System.Security.Principal;
using System.Text;
using System.Threading.Tasks;
using Microsoft.Win32;

#if UNINSTALLER_ONLY
[assembly: AssemblyTitle("NodiDM Uninstaller")]
[assembly: AssemblyDescription("Uninstall NodiDM Download Manager")]
#else
[assembly: AssemblyTitle("NodiDM Setup Wizard")]
[assembly: AssemblyDescription("NodiDM Download Manager Setup Installer for Windows")]
#endif
[assembly: AssemblyCompany("jABER-IT · Nodi Browser")]
[assembly: AssemblyProduct("NodiDM")]
[assembly: AssemblyCopyright("Apache License 2.0")]

static class SetupProgram {
 [STAThread]
 static int Main(string[] args){
  Application.EnableVisualStyles();
  Application.SetCompatibleTextRenderingDefault(false);

#if UNINSTALLER_ONLY
  bool uninstall=true;
#else
  bool uninstall=false;
#endif
  bool silent=false;
#if !UNINSTALLER_ONLY
  bool includeMedia=true;
#endif
  string customDir=null;
  for(int i=0;i<args.Length;i++){
   string a=args[i];
   if(String.Equals(a,"--uninstall",StringComparison.OrdinalIgnoreCase)||String.Equals(a,"/uninstall",StringComparison.OrdinalIgnoreCase))uninstall=true;
   else if(String.Equals(a,"--silent",StringComparison.OrdinalIgnoreCase)||String.Equals(a,"/S",StringComparison.OrdinalIgnoreCase))silent=true;
#if !UNINSTALLER_ONLY
   else if(String.Equals(a,"--no-media",StringComparison.OrdinalIgnoreCase))includeMedia=false;
#endif
   else if(a.StartsWith("--dir=",StringComparison.OrdinalIgnoreCase))customDir=a.Substring(6).Trim('"');
  }

  if(uninstall){
   if(silent)return SetupEngine.RunUninstallSilent(customDir);
   Application.Run(new UninstallForm(customDir));
   return 0;
  }

#if !UNINSTALLER_ONLY
  if(silent){
   string dir=!String.IsNullOrWhiteSpace(customDir)?Path.GetFullPath(customDir):SetupEngine.DefaultInstallDir();
   string err=SetupEngine.ValidateInstallDir(dir);
   if(err!=null){Console.Error.WriteLine(err);return 2;}
   SetupEngine.StopRunningInstances();
   SetupEngine.InstallAll(dir,includeMedia,true,false,(pct,msg)=>{});
   return 0;
  }

  Application.Run(new SetupWizardForm(customDir));
#endif
  return 0;
 }
}

static class SetupEngine {
 public const string UninstallRegKey=@"Software\Microsoft\Windows\CurrentVersion\Uninstall\NodiDM";
 public const string RunRegKey=@"Software\Microsoft\Windows\CurrentVersion\Run";
 public const string FirefoxHostRegKey=@"Software\Mozilla\NativeMessagingHosts\io.nodi.dm";
 public const string FirewallRuleName="NodiDM Browser Bridge (127.0.0.1:17891)";

 static readonly string[] KnownRootFiles=new[]{
  "NodiDM.exe","NodiDM-Host.exe","Uninstall-NodiDM.exe",
  "io.nodi.dm.json","io.nodi.dm.Chrome.json","io.nodi.dm.Edge.json",
  "Connect.html","Privacy.html","README.md","NodiDM.exe.previous","NodiDM-Host.exe.previous"
 };
 static readonly string[] KnownBinFiles=new[]{
  "ffmpeg.exe","yt-dlp.exe"
 };

 public static bool IsAdmin(){
  try{
   using(var id=WindowsIdentity.GetCurrent()){
    return new WindowsPrincipal(id).IsInRole(WindowsBuiltInRole.Administrator);
   }
  }catch{return false;}
 }

 public static string DefaultInstallDir(){
  string pf=Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles);
  if(IsAdmin()&&!String.IsNullOrEmpty(pf))return Path.Combine(pf,"NodiDM");
  return Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"Programs","NodiDM");
 }

 public static string ValidateInstallDir(string rawDir){
  if(String.IsNullOrWhiteSpace(rawDir))return "Please select a valid installation folder.";
  string full;
  try{full=Path.GetFullPath(rawDir.Trim()).TrimEnd('\\','/');}
  catch{return "The selected folder path is not valid.";}
  if(full.Length<4||!Path.IsPathRooted(full))return "Please select an absolute folder path (for example C:\\Program Files\\NodiDM).";
  string root=(Path.GetPathRoot(full)??"").TrimEnd('\\','/');
  if(String.Equals(full,root,StringComparison.OrdinalIgnoreCase))
   return "Cannot install directly into a drive root. Choose a subfolder such as "+root+"\\NodiDM.";

  Environment.SpecialFolder[] protectedFolders=new[]{
   Environment.SpecialFolder.Windows,
   Environment.SpecialFolder.System,
   Environment.SpecialFolder.SystemX86,
   Environment.SpecialFolder.ProgramFiles,
   Environment.SpecialFolder.ProgramFilesX86,
   Environment.SpecialFolder.UserProfile,
   Environment.SpecialFolder.DesktopDirectory,
   Environment.SpecialFolder.CommonDesktopDirectory
  };
  foreach(var sf in protectedFolders){
   string p=(Environment.GetFolderPath(sf)??"").TrimEnd('\\','/');
   if(!String.IsNullOrEmpty(p)&&String.Equals(full,p,StringComparison.OrdinalIgnoreCase))
    return "Please install inside a dedicated subfolder (for example "+Path.Combine(p,"NodiDM")+").";
  }
  return null;
 }

 public static bool IsAppRunning(){
  int selfId=Process.GetCurrentProcess().Id;
  int sessId=Process.GetCurrentProcess().SessionId;
  foreach(string name in new[]{"NodiDM","NodiDM-Host"}){
   try{
    foreach(var p in Process.GetProcessesByName(name)){
     using(p){
      if(p.Id!=selfId&&!p.HasExited&&p.SessionId==sessId)return true;
     }
    }
   }catch{}
  }
  return false;
 }

 public static void StopRunningInstances(){
  int selfId=Process.GetCurrentProcess().Id;
  foreach(string procName in new[]{"NodiDM","NodiDM-Host"}){
   try{
    foreach(var p in Process.GetProcessesByName(procName)){
     using(p){
      if(p.Id==selfId)continue;
      try{
       if(p.CloseMainWindow())p.WaitForExit(1500);
       if(!p.HasExited){p.Kill();p.WaitForExit(2000);}
      }catch{}
     }
    }
   }catch{}
  }
 }

 static void GrantUpdaterWriteAccess(string installDir){
  if(!IsAdmin())return;
  try{
   var psi=new ProcessStartInfo("icacls.exe","\""+installDir.TrimEnd('\\')+"\" /grant *S-1-5-32-545:(OI)(CI)M /T /Q"){
    UseShellExecute=false,CreateNoWindow=true
   };
   using(var p=Process.Start(psi)){if(p!=null)p.WaitForExit(4000);}
  }catch{}
 }

 static void ConfigureFirewallRule(string exePath,bool add){
  if(!IsAdmin())return;
  try{
   var del=new ProcessStartInfo("netsh.exe","advfirewall firewall delete rule name=\""+FirewallRuleName+"\""){
    UseShellExecute=false,CreateNoWindow=true
   };
   using(var p=Process.Start(del)){if(p!=null)p.WaitForExit(3000);}
   if(add){
    string args="advfirewall firewall add rule name=\""+FirewallRuleName+"\" dir=in action=allow program=\""+exePath+"\" enable=yes profile=any localip=127.0.0.1 localport=17891 protocol=TCP";
    using(var p2=Process.Start(new ProcessStartInfo("netsh.exe",args){UseShellExecute=false,CreateNoWindow=true})){
     if(p2!=null)p2.WaitForExit(3000);
    }
   }
  }catch{}
 }

 public static void OpenInDesktopShell(string targetPath,string workingDir){
  try{
   if(IsAdmin()){
    Process.Start(new ProcessStartInfo("explorer.exe","\""+targetPath+"\""){UseShellExecute=false});
   }else{
    var psi=new ProcessStartInfo(targetPath){UseShellExecute=true};
    if(!String.IsNullOrEmpty(workingDir))psi.WorkingDirectory=workingDir;
    Process.Start(psi);
   }
  }catch{
   try{Process.Start(new ProcessStartInfo(targetPath){UseShellExecute=true});}catch{}
  }
 }

 public static void CreateShortcut(string lnkPath,string targetPath,string workDir,string desc,string arguments){
  try{
   string dir=Path.GetDirectoryName(lnkPath);
   if(!String.IsNullOrEmpty(dir))Directory.CreateDirectory(dir);
   Type shellType=Type.GetTypeFromProgID("WScript.Shell");
   if(shellType==null)return;
   object shell=Activator.CreateInstance(shellType);
   object sc=shellType.InvokeMember("CreateShortcut",BindingFlags.InvokeMethod,null,shell,new object[]{lnkPath});
   Type scType=sc.GetType();
   scType.InvokeMember("TargetPath",BindingFlags.SetProperty,null,sc,new object[]{targetPath});
   scType.InvokeMember("WorkingDirectory",BindingFlags.SetProperty,null,sc,new object[]{workDir});
   scType.InvokeMember("IconLocation",BindingFlags.SetProperty,null,sc,new object[]{targetPath+",0"});
   scType.InvokeMember("Description",BindingFlags.SetProperty,null,sc,new object[]{desc});
   if(!String.IsNullOrEmpty(arguments))
    scType.InvokeMember("Arguments",BindingFlags.SetProperty,null,sc,new object[]{arguments});
   scType.InvokeMember("Save",BindingFlags.InvokeMethod,null,sc,null);
  }catch{}
 }

 static void WriteFirefoxManifestAndRegistry(string installDir){
  try{
   string hostExe=Path.Combine(installDir,"NodiDM-Host.exe");
   string manifestPath=Path.Combine(installDir,"io.nodi.dm.json");
   string escapedHost=hostExe.Replace("\\","\\\\").Replace("\"","\\\"");
   string json="{\n"
    +"  \"name\": \"io.nodi.dm\",\n"
    +"  \"description\": \"NodiDM Windows\",\n"
    +"  \"path\": \""+escapedHost+"\",\n"
    +"  \"type\": \"stdio\",\n"
    +"  \"allowed_extensions\": [\n"
    +"    \"nodidm@bdtechinfo.github.io\",\n"
    +"    \"nodidm-addon@bdtechinfo.github.io\"\n"
    +"  ]\n"
    +"}\n";
   File.WriteAllText(manifestPath,json,new UTF8Encoding(false));
   using(var hkcu=Registry.CurrentUser.CreateSubKey(FirefoxHostRegKey)){
    if(hkcu!=null)hkcu.SetValue("",manifestPath,RegistryValueKind.String);
   }
   if(IsAdmin()){
    using(var hklm=Registry.LocalMachine.CreateSubKey(FirefoxHostRegKey)){
     if(hklm!=null)hklm.SetValue("",manifestPath,RegistryValueKind.String);
    }
   }
  }catch{}
 }

#if !UNINSTALLER_ONLY
 public static void InstallAll(string installDir,bool includeMedia,bool createShortcuts,bool autoStart,Action<int,string> report){
  string err=ValidateInstallDir(installDir);
  if(err!=null)throw new ArgumentException(err);
  installDir=Path.GetFullPath(installDir);

  report(3,"Checking running NodiDM processes...");
  if(IsAppRunning())StopRunningInstances();

  report(7,"Preparing destination directory "+installDir+" ...");
  Directory.CreateDirectory(installDir);

  Stream payload=Assembly.GetExecutingAssembly().GetManifestResourceStream("Payload.zip");
  if(payload==null)throw new IOException("Installer payload resource is missing.");

  long installedBytes=0;
  using(payload)
  using(var zip=new ZipArchive(payload,ZipArchiveMode.Read)){
   long totalBytes=0;
   foreach(var e in zip.Entries){
    if(String.IsNullOrEmpty(e.Name))continue;
    if(!includeMedia&&e.FullName.StartsWith("bin/",StringComparison.OrdinalIgnoreCase))continue;
    totalBytes+=Math.Max(1,e.Length);
   }

   long doneBytes=0;
   byte[] buf=new byte[131072];
   string rootPrefix=installDir.TrimEnd('\\')+"\\";
   var sw=Stopwatch.StartNew();
   long lastUiMs=-100;

   foreach(var entry in zip.Entries){
    if(String.IsNullOrEmpty(entry.Name))continue;
    if(!includeMedia&&entry.FullName.StartsWith("bin/",StringComparison.OrdinalIgnoreCase))continue;

    string rel=entry.FullName.Replace('/','\\');
    string dest=Path.GetFullPath(Path.Combine(installDir,rel));
    if(!dest.StartsWith(rootPrefix,StringComparison.OrdinalIgnoreCase))
     throw new IOException("Unsafe archive path: "+rel);
    string parent=Path.GetDirectoryName(dest);
    if(!String.IsNullOrEmpty(parent))Directory.CreateDirectory(parent);

    int startPct=10+(int)(74L*doneBytes/Math.Max(1,totalBytes));
    report(startPct,"Extracting "+rel+" ...");

    using(var src=entry.Open())
    using(var dst=new FileStream(dest,FileMode.Create,FileAccess.Write,FileShare.None,buf.Length)){
     int n;
     while((n=src.Read(buf,0,buf.Length))>0){
      dst.Write(buf,0,n);
      doneBytes+=n;
      installedBytes+=n;
      long nowMs=sw.ElapsedMilliseconds;
      if(nowMs-lastUiMs>=35){
       lastUiMs=nowMs;
       int pct=10+(int)(74L*doneBytes/Math.Max(1,totalBytes));
       report(Math.Min(84,pct),"Installing "+rel+" ("+(doneBytes/1048576.0).ToString("0.0")+" / "+(totalBytes/1048576.0).ToString("0.0")+" MB)");
      }
     }
    }
   }
  }

  string connectHtml=Path.Combine(installDir,"Connect.html");
  if(File.Exists(connectHtml)){
   try{
    string htmlEscaped=installDir.TrimEnd('\\').Replace("&","&amp;").Replace("<","&lt;").Replace(">","&gt;").Replace("\"","&quot;");
    string rawHtml=File.ReadAllText(connectHtml,Encoding.UTF8);
    File.WriteAllText(connectHtml,rawHtml.Replace("{{INSTALL_DIR}}",htmlEscaped),new UTF8Encoding(false));
   }catch{}
  }

  string mainExe=Path.Combine(installDir,"NodiDM.exe");
  string uninstExe=Path.Combine(installDir,"Uninstall-NodiDM.exe");

  report(86,"Configuring folder permissions for seamless in-app updates...");
  GrantUpdaterWriteAccess(installDir);

  report(89,"Registering Native Messaging host & local firewall bridge...");
  WriteFirefoxManifestAndRegistry(installDir);
  ConfigureFirewallRule(mainExe,true);

  if(createShortcuts){
   report(93,"Creating Desktop & Start Menu shortcuts...");
   string desk=Environment.GetFolderPath(IsAdmin()?Environment.SpecialFolder.CommonDesktopDirectory:Environment.SpecialFolder.DesktopDirectory);
   if(String.IsNullOrEmpty(desk))desk=Environment.GetFolderPath(Environment.SpecialFolder.DesktopDirectory);
   CreateShortcut(Path.Combine(desk,"NodiDM.lnk"),mainExe,installDir,"NodiDM 8-Segment Download Manager",null);

   string smRoot=Environment.GetFolderPath(IsAdmin()?Environment.SpecialFolder.CommonPrograms:Environment.SpecialFolder.Programs);
   if(String.IsNullOrEmpty(smRoot))smRoot=Environment.GetFolderPath(Environment.SpecialFolder.Programs);
   string smDir=Path.Combine(smRoot,"NodiDM");
   Directory.CreateDirectory(smDir);
   CreateShortcut(Path.Combine(smDir,"NodiDM.lnk"),mainExe,installDir,"NodiDM 8-Segment Download Manager",null);
   CreateShortcut(Path.Combine(smDir,"Connect browsers.lnk"),connectHtml,installDir,"Connect browsers to NodiDM",null);
   if(File.Exists(uninstExe)){
    CreateShortcut(Path.Combine(smDir,"Uninstall NodiDM.lnk"),uninstExe,installDir,"Uninstall NodiDM","--uninstall");
   }
  }

  report(97,"Registering NodiDM "+Shared.Version+" in Windows Installed Apps...");
  RegistryKey hive=IsAdmin()?Registry.LocalMachine:Registry.CurrentUser;
  using(var key=hive.CreateSubKey(UninstallRegKey)){
   if(key!=null){
    key.SetValue("DisplayName","NodiDM Download Manager "+Shared.Version);
    key.SetValue("DisplayVersion",Shared.Version+".0");
    key.SetValue("Publisher","jABER-IT · Nodi Browser");
    key.SetValue("DisplayIcon",mainExe+",0");
    key.SetValue("InstallLocation",installDir);
    key.SetValue("UninstallString","\""+uninstExe+"\" --uninstall");
    key.SetValue("QuietUninstallString","\""+uninstExe+"\" --uninstall --silent");
    key.SetValue("URLInfoAbout","https://github.com/bdtechinfo/Nodi-Browser");
    key.SetValue("HelpLink",Shared.PrivacyUrl);
    key.SetValue("InstallDate",DateTime.Now.ToString("yyyyMMdd"));
    key.SetValue("NoModify",1,RegistryValueKind.DWord);
    key.SetValue("NoRepair",1,RegistryValueKind.DWord);
    key.SetValue("EstimatedSize",(int)Math.Max(512,installedBytes/1024),RegistryValueKind.DWord);
   }
  }

  try{
   using(var runKey=Registry.CurrentUser.CreateSubKey(RunRegKey)){
    if(runKey!=null){
     if(autoStart)runKey.SetValue("NodiDM","\""+mainExe+"\"");
     else runKey.DeleteValue("NodiDM",false);
    }
   }
  }catch{}

  report(100,"Installation finished successfully.");
 }
#endif

 public static string FindInstalledLocation(string overrideDir){
  if(!String.IsNullOrWhiteSpace(overrideDir))return Path.GetFullPath(overrideDir);
  foreach(var hive in new[]{Registry.LocalMachine,Registry.CurrentUser}){
   try{
    using(var k=hive.OpenSubKey(UninstallRegKey)){
     if(k!=null){
      string loc=k.GetValue("InstallLocation") as string;
      if(!String.IsNullOrEmpty(loc)&&Directory.Exists(loc))return Path.GetFullPath(loc);
     }
    }
   }catch{}
  }
  string curDir=Path.GetDirectoryName(Application.ExecutablePath);
  if(!String.IsNullOrEmpty(curDir)&&File.Exists(Path.Combine(curDir,"NodiDM.exe")))return Path.GetFullPath(curDir);
  return DefaultInstallDir();
 }

 public static int RunUninstallSilent(string customDir){
  try{
   string dir=FindInstalledLocation(customDir);
   PerformUninstall(dir,false,true,(p,m)=>{});
   return 0;
  }catch{return 1;}
 }

 static void RemoveNativeHostIfMatching(RegistryKey hive,string subKey,string installDir){
  try{
   using(var k=hive.OpenSubKey(subKey,false)){
    if(k==null)return;
    string val=(k.GetValue("") as string)??"";
    if(val.StartsWith(installDir.TrimEnd('\\')+"\\",StringComparison.OrdinalIgnoreCase)){
     hive.DeleteSubKeyTree(subKey,false);
    }
   }
  }catch{}
 }

 public static void PerformUninstall(string installDir,bool removeUserData,bool cleanRegistryAndShortcuts,Action<int,string> report){
  report(10,"Stopping running NodiDM processes...");
  StopRunningInstances();

  if(cleanRegistryAndShortcuts){
   report(30,"Removing shortcuts & firewall rule...");
   ConfigureFirewallRule(Path.Combine(installDir,"NodiDM.exe"),false);

   foreach(var sp in new[]{Environment.SpecialFolder.CommonDesktopDirectory,Environment.SpecialFolder.DesktopDirectory}){
    try{
     string d=Environment.GetFolderPath(sp);
     if(!String.IsNullOrEmpty(d)){
      string p=Path.Combine(d,"NodiDM.lnk");
      if(File.Exists(p))File.Delete(p);
     }
    }catch{}
   }
   foreach(var sp in new[]{Environment.SpecialFolder.CommonPrograms,Environment.SpecialFolder.Programs}){
    try{
     string r=Environment.GetFolderPath(sp);
     if(!String.IsNullOrEmpty(r)){
      string d=Path.Combine(r,"NodiDM");
      if(Directory.Exists(d)){
       foreach(string n in new[]{"NodiDM.lnk","Uninstall NodiDM.lnk","Connect browsers.lnk"}){
        string lp=Path.Combine(d,n);
        try{if(File.Exists(lp))File.Delete(lp);}catch{}
       }
       try{if(Directory.GetFileSystemEntries(d).Length==0)Directory.Delete(d,false);}catch{}
      }
     }
    }catch{}
   }

   report(55,"Cleaning Windows Registry & Native Messaging entries...");
   string[] hostKeys=new[]{
    FirefoxHostRegKey,
    @"Software\Google\Chrome\NativeMessagingHosts\io.nodi.dm",
    @"Software\Microsoft\Edge\NativeMessagingHosts\io.nodi.dm"
   };
   foreach(var hive in new[]{Registry.LocalMachine,Registry.CurrentUser}){
    try{
     using(var uk=hive.OpenSubKey(UninstallRegKey,false)){
      if(uk!=null){
       string regLoc=(uk.GetValue("InstallLocation") as string)??"";
       if(String.IsNullOrEmpty(regLoc)||String.Equals(Path.GetFullPath(regLoc).TrimEnd('\\'),Path.GetFullPath(installDir).TrimEnd('\\'),StringComparison.OrdinalIgnoreCase)){
        hive.DeleteSubKeyTree(UninstallRegKey,false);
       }
      }
     }
    }catch{}
    foreach(string hk in hostKeys)RemoveNativeHostIfMatching(hive,hk,installDir);
   }
   try{
    using(var rk=Registry.CurrentUser.OpenSubKey(RunRegKey,true)){
     if(rk!=null){
      string rv=(rk.GetValue("NodiDM") as string)??"";
      if(rv.IndexOf(installDir.TrimEnd('\\'),StringComparison.OrdinalIgnoreCase)>=0)rk.DeleteValue("NodiDM",false);
     }
    }
   }catch{}
  }

  if(removeUserData){
   report(72,"Removing local download queue history & settings...");
   string appData=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"NodiDM");
   foreach(string file in new[]{"account.dat","settings.json"})try{File.Delete(Path.Combine(appData,file));}catch{}
   foreach(string sub in new[]{"Queue","Inbox"}){
    string path=Path.Combine(appData,sub);
    if(Directory.Exists(path))foreach(string file in Directory.GetFiles(path,sub=="Queue"?"*.dat":"*.job"))try{File.Delete(file);}catch{}
   }
  }

  report(86,"Removing installed application files...");
  if(!String.IsNullOrEmpty(installDir)&&Directory.Exists(installDir)){
   string selfPath=Path.GetFullPath(Application.ExecutablePath);
   string binDir=Path.Combine(installDir,"bin");
   if(Directory.Exists(binDir)){
    foreach(string bf in KnownBinFiles){
     string p=Path.Combine(binDir,bf);
     try{if(File.Exists(p))File.Delete(p);}catch{}
    }
    try{if(Directory.GetFileSystemEntries(binDir).Length==0)Directory.Delete(binDir,false);}catch{}
   }

   string extensions=Path.Combine(installDir,"Extensions");
   if(Directory.Exists(extensions)){
    foreach(string browser in new[]{"Chrome","Edge","Firefox"}){
     string folder=Path.Combine(extensions,browser);
     if(!Directory.Exists(folder))continue;
     string[] names=browser=="Firefox"?new[]{"NodiDM-Firefox.xpi"}:
      new[]{"about.html","background.js","content.js","manifest.json","popup.html","popup.js","icon16.png","icon32.png","icon48.png","icon96.png","icon128.png"};
     foreach(string name in names)try{File.Delete(Path.Combine(folder,name));}catch{}
     try{if(Directory.GetFileSystemEntries(folder).Length==0)Directory.Delete(folder,false);}catch{}
    }
    try{if(Directory.GetFileSystemEntries(extensions).Length==0)Directory.Delete(extensions,false);}catch{}
   }

   bool deferSelfDelete=false;
   foreach(string rf in KnownRootFiles){
    string p=Path.GetFullPath(Path.Combine(installDir,rf));
    if(!File.Exists(p))continue;
    if(String.Equals(p,selfPath,StringComparison.OrdinalIgnoreCase)){
     deferSelfDelete=true;
     continue;
    }
    try{File.Delete(p);}catch{}
   }

   if(deferSelfDelete){
    try{
     string cleanDir=installDir.TrimEnd('\\');
     string cmd="/C ping 127.0.0.1 -n 2 > nul & del /F /Q \""+selfPath+"\" > nul 2>&1 & rmdir \""+cleanDir+"\" > nul 2>&1";
     Process.Start(new ProcessStartInfo("cmd.exe",cmd){UseShellExecute=false,CreateNoWindow=true});
    }catch{}
   }else{
    try{if(Directory.GetFileSystemEntries(installDir).Length==0)Directory.Delete(installDir,false);}catch{}
   }
  }
  report(100,"NodiDM uninstalled cleanly.");
 }
}

#if !UNINSTALLER_ONLY
sealed class SetupWizardForm : Form {
 static readonly Color BaseBg=Color.FromArgb(30,33,38);
 static readonly Color CardBg=Color.FromArgb(39,43,50);
 static readonly Color HeaderBg=Color.FromArgb(24,27,32);
 static readonly Color BorderCol=Color.FromArgb(56,62,72);
 static readonly Color Mint=Color.FromArgb(159,226,206);
 static readonly Color GreenBar=Color.FromArgb(46,160,67);
 static readonly Color TextPrimary=Color.FromArgb(244,246,249);
 static readonly Color TextMuted=Color.FromArgb(166,175,188);

 readonly Panel[] steps=new Panel[4];
 readonly Label stepTitle=new Label(),stepSub=new Label(),stepBadge=new Label();
 readonly Button backBtn=new Button(),nextBtn=new Button(),cancelBtn=new Button();
 readonly RadioButton acceptRadio=new RadioButton(),declineRadio=new RadioButton();
 readonly TextBox dirBox=new TextBox();
 readonly Label spaceLbl=new Label();
 readonly CheckBox coreChk=new CheckBox(),mediaChk=new CheckBox(),shortcutChk=new CheckBox(),startChk=new CheckBox();
 readonly CheckBox guideChk=new CheckBox(),launchChk=new CheckBox(),openDirChk=new CheckBox();
 readonly Label doneSummary=new Label();
 readonly Label progStatus=new Label(),progPct=new Label();
 readonly Panel progBar=new Panel();
 readonly TextBox progLog=new TextBox();
 readonly Font titleFont=new Font("Segoe UI Semibold",13f);
 readonly Font boldFont=new Font("Segoe UI Semibold",9.5f);
 readonly Font monoFont=new Font("Consolas",8.8f);
 Bitmap brandBmp;
 Icon winIcon;
 int stepIndex;
 int currentPct;
 bool installing,finished;

 public int CurrentStep{get{return stepIndex;}}
 public void PreviewStepForTest(int idx,int pct,string logLine){
  currentPct=pct;
  if(!String.IsNullOrEmpty(logLine)){
   progStatus.Text=logLine;
   progPct.Text=pct+"%";
   progLog.Text=logLine+"\r\n";
  }
  if(idx==0)acceptRadio.Checked=true;
  if(idx==3)PopulateCompletionSummary();
  ShowStep(idx);
 }

 public SetupWizardForm(string initialDir){
  DoubleBuffered=true;
  AutoScaleMode=AutoScaleMode.Dpi;
  Text="NodiDM "+Shared.Version+" Setup";
  ClientSize=new Size(600,440);
  FormBorderStyle=FormBorderStyle.FixedDialog;
  MaximizeBox=false;
  StartPosition=FormStartPosition.CenterScreen;
  BackColor=BaseBg;
  ForeColor=TextPrimary;
  Font=new Font("Segoe UI",9.5f);

  brandBmp=NodiWaveIcon.RenderApkBrandBitmap(48,0f,false);
  using(var b32=NodiWaveIcon.RenderApkBrandBitmap(32,0f,false)){
   IntPtr h=b32.GetHicon();
   using(var tmp=Icon.FromHandle(h))winIcon=(Icon)tmp.Clone();
  }
  Icon=winIcon;

  var header=new Panel{Dock=DockStyle.Top,Height=78,BackColor=HeaderBg};
  header.Paint+=(s,e)=>{
   using(var p=new Pen(BorderCol))e.Graphics.DrawLine(p,0,header.Height-1,header.Width,header.Height-1);
  };
  var pic=new PictureBox{Image=brandBmp,Location=new Point(20,15),Size=new Size(48,48),SizeMode=PictureBoxSizeMode.Zoom};
  stepTitle.Location=new Point(82,14);stepTitle.Size=new Size(406,26);stepTitle.Font=titleFont;stepTitle.ForeColor=Mint;stepTitle.UseMnemonic=false;
  stepSub.Location=new Point(82,42);stepSub.Size=new Size(494,20);stepSub.ForeColor=TextMuted;stepSub.UseMnemonic=false;
  stepBadge.Location=new Point(492,16);stepBadge.Size=new Size(86,22);stepBadge.TextAlign=ContentAlignment.MiddleRight;
  stepBadge.ForeColor=TextMuted;stepBadge.Font=boldFont;
  header.Controls.AddRange(new Control[]{pic,stepTitle,stepSub,stepBadge});

  var footer=new Panel{Dock=DockStyle.Bottom,Height=56,BackColor=HeaderBg};
  footer.Paint+=(s,e)=>{
   using(var p=new Pen(BorderCol))e.Graphics.DrawLine(p,0,0,footer.Width,0);
  };
  var verFoot=new Label{
   Text="NodiDM v"+Shared.Version+(SetupEngine.IsAdmin()?" · Administrator Setup":" · User Setup"),
   Location=new Point(20,18),Size=new Size(250,20),ForeColor=TextMuted
  };
  StyleButton(backBtn,"< Back",false,new Point(292,12),90);
  StyleButton(nextBtn,"Next >",true,new Point(390,12),98);
  StyleButton(cancelBtn,"Cancel",false,new Point(496,12),86);
  backBtn.Click+=(s,e)=>{if(stepIndex>0&&!installing&&!finished)ShowStep(stepIndex-1);};
  nextBtn.Click+=(s,e)=>OnNext();
  cancelBtn.Click+=(s,e)=>Close();
  footer.Controls.AddRange(new Control[]{verFoot,backBtn,nextBtn,cancelBtn});

  // --- STEP 0: Welcome & License Permission ---
  var p0=MakeStepPanel();
  var welcomeTxt=new Label{
   Text="Welcome to the NodiDM "+Shared.Version+" Setup Wizard.\n"
    +"This installer sets up NodiDM Download Manager (8-segment HTTP accelerator, 3-tab progress dialog, bundled Chrome/Edge/Firefox extensions, and FFmpeg 9.0.2 + yt-dlp).",
   Location=new Point(22,12),Size=new Size(556,62),ForeColor=TextPrimary,UseMnemonic=false
  };
  var licBox=new TextBox{
   Multiline=true,ReadOnly=true,TabStop=false,ScrollBars=ScrollBars.Vertical,
   Location=new Point(22,78),Size=new Size(556,148),
   BackColor=CardBg,ForeColor=TextMuted,BorderStyle=BorderStyle.FixedSingle,
   Text="NodiDM & Nodi Browser — Apache License 2.0\r\n"
    +"Copyright (c) 2026 jABER-IT (https://github.com/bdtechinfo/Nodi-Browser)\r\n"
    +"Privacy Policy & User Guide: "+Shared.PrivacyUrl+"\r\n\r\n"
    +"PERMISSIONS & TERMS OF USE:\r\n"
    +"1. Grant of License: You are free to install, run, and update NodiDM on personal or commercial Windows PCs.\r\n"
    +"2. System Changes: Setup installs program files & browser extensions, registers the local Browser Bridge (127.0.0.1:17891) & Firefox Native Host, and registers an uninstaller in Windows Installed Apps.\r\n"
    +"3. Authorized Media Only: Use NodiDM only for files and streams you have permission to download. Respect copyright and DRM.\r\n"
    +"4. Bundled Open-Source Tools: Includes NodiDM.exe, NodiDM-Host.exe, browser extensions, yt-dlp, and FFmpeg 9.0.2.\r\n"
    +"5. No Warranty: Provided \"AS IS\" without warranties of any kind under Apache License 2.0."
  };
  acceptRadio.Text="I accept the agreement and grant permission to install NodiDM";
  acceptRadio.Location=new Point(22,236);acceptRadio.AutoSize=true;acceptRadio.ForeColor=Mint;acceptRadio.Font=boldFont;
  declineRadio.Text="I do not accept the agreement";
  declineRadio.Location=new Point(22,262);declineRadio.AutoSize=true;declineRadio.ForeColor=TextMuted;
  declineRadio.Checked=true;
  acceptRadio.CheckedChanged+=(s,e)=>UpdateNavButtons();
  declineRadio.CheckedChanged+=(s,e)=>UpdateNavButtons();
  p0.Controls.AddRange(new Control[]{welcomeTxt,licBox,acceptRadio,declineRadio});
  steps[0]=p0;

  // --- STEP 1: Destination & Components ---
  var p1=MakeStepPanel();
  var dirLbl=new Label{Text="Installation Folder:",Location=new Point(22,14),AutoSize=true,ForeColor=TextMuted};
  dirBox.Text=!String.IsNullOrWhiteSpace(initialDir)?initialDir:SetupEngine.DefaultInstallDir();
  dirBox.Location=new Point(22,36);dirBox.Size=new Size(452,27);
  dirBox.BackColor=CardBg;dirBox.ForeColor=TextPrimary;dirBox.BorderStyle=BorderStyle.FixedSingle;
  var browseBtn=new Button();
  StyleButton(browseBtn,"Browse...",false,new Point(484,33),94);
  browseBtn.Height=29;
  browseBtn.Click+=(s,e)=>{
   using(var fb=new FolderBrowserDialog{SelectedPath=dirBox.Text,Description="Select destination folder for NodiDM"}){
    if(fb.ShowDialog(this)==DialogResult.OK){
     string picked=fb.SelectedPath.Trim();
     if(!picked.EndsWith("NodiDM",StringComparison.OrdinalIgnoreCase))picked=Path.Combine(picked,"NodiDM");
     dirBox.Text=picked;
    }
   }
  };

  spaceLbl.Location=new Point(22,70);spaceLbl.Size=new Size(556,20);spaceLbl.ForeColor=Mint;spaceLbl.UseMnemonic=false;

  var optCard=new Panel{Location=new Point(22,98),Size=new Size(556,184),BackColor=CardBg};
  optCard.Paint+=(s,e)=>{using(var p=new Pen(BorderCol))e.Graphics.DrawRectangle(p,0,0,optCard.Width-1,optCard.Height-1);};

  coreChk.Text="NodiDM 8-Segment Core, 3-Tab Popup & Browser Extensions (Required)";
  coreChk.Checked=true;coreChk.AutoCheck=false;coreChk.Location=new Point(16,14);coreChk.AutoSize=true;coreChk.ForeColor=TextPrimary;coreChk.UseMnemonic=false;

  mediaChk.Text="Bundled HD Video & Stream Engine (yt-dlp + FFmpeg 9.0.2 offline muxer)";
  mediaChk.Checked=true;mediaChk.Location=new Point(16,48);mediaChk.AutoSize=true;mediaChk.ForeColor=TextPrimary;mediaChk.UseMnemonic=false;
  mediaChk.CheckedChanged+=(s,e)=>UpdateSpaceLabel();

  shortcutChk.Text="Create Desktop and Start Menu shortcuts";
  shortcutChk.Checked=true;shortcutChk.Location=new Point(16,82);shortcutChk.AutoSize=true;shortcutChk.ForeColor=TextPrimary;shortcutChk.UseMnemonic=false;

  startChk.Text="Launch NodiDM in system tray when Windows starts";
  startChk.Checked=true;startChk.Location=new Point(16,116);startChk.AutoSize=true;startChk.ForeColor=TextPrimary;startChk.UseMnemonic=false;

  var bridgeNote=new Label{
   Text="Registers Windows Installed Apps uninstaller, Firefox Native Host & loopback port 17891.",
   Location=new Point(16,152),Size=new Size(524,20),ForeColor=TextMuted,UseMnemonic=false
  };
  optCard.Controls.AddRange(new Control[]{coreChk,mediaChk,shortcutChk,startChk,bridgeNote});
  UpdateSpaceLabel();

  p1.Controls.AddRange(new Control[]{dirLbl,dirBox,browseBtn,spaceLbl,optCard});
  steps[1]=p1;

  // --- STEP 2: Installing Progress ---
  var p2=MakeStepPanel();
  progStatus.Text="Preparing installation...";
  progStatus.Location=new Point(22,18);progStatus.Size=new Size(476,22);progStatus.ForeColor=TextPrimary;progStatus.UseMnemonic=false;
  progPct.Text="0%";
  progPct.Location=new Point(504,18);progPct.Size=new Size(74,22);progPct.TextAlign=ContentAlignment.MiddleRight;progPct.ForeColor=Mint;progPct.Font=boldFont;

  progBar.Location=new Point(22,46);progBar.Size=new Size(556,24);progBar.BackColor=CardBg;
  progBar.Paint+=(s,e)=>{
   using(var b=new SolidBrush(Color.FromArgb(44,49,57)))e.Graphics.FillRectangle(b,progBar.ClientRectangle);
   int fw=(int)Math.Round((progBar.Width-2)*currentPct/100.0);
   if(fw>0){
    using(var fb=new SolidBrush(GreenBar))e.Graphics.FillRectangle(fb,1,1,fw,progBar.Height-2);
   }
   using(var pen=new Pen(BorderCol))e.Graphics.DrawRectangle(pen,0,0,progBar.Width-1,progBar.Height-1);
  };

  progLog.Multiline=true;progLog.ReadOnly=true;progLog.ScrollBars=ScrollBars.Vertical;
  progLog.Location=new Point(22,82);progLog.Size=new Size(556,202);
  progLog.BackColor=CardBg;progLog.ForeColor=TextMuted;progLog.BorderStyle=BorderStyle.FixedSingle;
  progLog.Font=monoFont;
  p2.Controls.AddRange(new Control[]{progStatus,progPct,progBar,progLog});
  steps[2]=p2;

  // --- STEP 3: Completed ---
  var p3=MakeStepPanel();
  var doneHead=new Label{
   Text="NodiDM "+Shared.Version+" has been installed on your computer.",
   Location=new Point(22,14),Size=new Size(556,26),Font=titleFont,ForeColor=Mint
  };
  var summaryCard=new Panel{Location=new Point(22,46),Size=new Size(556,134),BackColor=CardBg};
  summaryCard.Paint+=(s,e)=>{using(var p=new Pen(BorderCol))e.Graphics.DrawRectangle(p,0,0,summaryCard.Width-1,summaryCard.Height-1);};
  doneSummary.Location=new Point(14,10);doneSummary.Size=new Size(528,114);doneSummary.ForeColor=TextPrimary;doneSummary.UseMnemonic=false;
  summaryCard.Controls.Add(doneSummary);

  guideChk.Text="Open Browser Extension Setup Guide in default browser (Chrome, Edge & Firefox)";
  guideChk.Checked=true;guideChk.Location=new Point(22,194);guideChk.AutoSize=true;guideChk.ForeColor=Mint;guideChk.Font=boldFont;guideChk.UseMnemonic=false;

  launchChk.Text="Launch NodiDM "+Shared.Version+" now";
  launchChk.Checked=true;launchChk.Location=new Point(22,224);launchChk.AutoSize=true;launchChk.ForeColor=TextPrimary;launchChk.Font=boldFont;

  openDirChk.Text="Open installation folder";
  openDirChk.Checked=false;openDirChk.Location=new Point(22,254);openDirChk.AutoSize=true;openDirChk.ForeColor=TextMuted;

  p3.Controls.AddRange(new Control[]{doneHead,summaryCard,guideChk,launchChk,openDirChk});
  steps[3]=p3;

  foreach(var sp in steps)Controls.Add(sp);
  Controls.Add(footer);
  Controls.Add(header);

  ShowStep(0);
  Shown+=(s,e)=>{licBox.SelectionLength=0;};

  FormClosing+=(s,e)=>{if(installing)e.Cancel=true;};
  FormClosed+=(s,e)=>{
   titleFont.Dispose();boldFont.Dispose();monoFont.Dispose();
   if(brandBmp!=null)brandBmp.Dispose();
   if(winIcon!=null)winIcon.Dispose();
  };
 }

 Panel MakeStepPanel(){
  return new Panel{Location=new Point(0,78),Size=new Size(600,306),BackColor=BaseBg,Visible=false};
 }

 void UpdateSpaceLabel(){
  spaceLbl.Text=mediaChk.Checked
   ?"Required disk space: ~124 MB (Full offline: NodiDM + Extensions + FFmpeg 9.0.2 + yt-dlp)"
   :"Required disk space: ~1.2 MB (Core NodiDM + Bundled Browser Extensions)";
 }

 void PopulateCompletionSummary(){
  string t=dirBox.Text.Trim();
  doneSummary.Text="Location: "+t+"\n"
   +"Extensions: Extracted to "+Path.Combine(t,"Extensions")+" (Chrome, Edge & Signed Firefox XPI)\n"
   +"Browser Bridge: Active on 127.0.0.1:17891 · "+(mediaChk.Checked?"FFmpeg 9.0.2 + yt-dlp ready":"Core HTTP engine")+"\n"
   +"Uninstaller: Registered in Windows Settings -> Apps -> Installed apps";
 }

 void StyleButton(Button b,string text,bool primary,Point loc,int w){
  b.Text=text;
  b.Location=loc;
  b.Size=new Size(w,32);
  b.FlatStyle=FlatStyle.Flat;
  b.Cursor=Cursors.Hand;
  b.Font=primary?boldFont:Font;
  b.BackColor=primary?Mint:Color.FromArgb(46,51,59);
  b.ForeColor=primary?Color.FromArgb(20,24,28):TextPrimary;
  b.FlatAppearance.BorderSize=primary?0:1;
  b.FlatAppearance.BorderColor=BorderCol;
 }

 void ShowStep(int idx){
  stepIndex=idx;
  for(int i=0;i<steps.Length;i++)steps[i].Visible=(i==idx);
  stepBadge.Text="Step "+(idx+1)+" of 4";
  if(idx==0){
   stepTitle.Text="License & Permissions";
   stepSub.Text="Review and accept the software terms before installing NodiDM.";
  }else if(idx==1){
   stepTitle.Text="Location & Components";
   stepSub.Text="Choose where to install NodiDM and select optional features.";
  }else if(idx==2){
   stepTitle.Text="Installing NodiDM "+Shared.Version;
   stepSub.Text="Extracting program files, extensions, media tools, and configuring Windows...";
  }else{
   stepTitle.Text="Setup Complete";
   stepSub.Text="NodiDM "+Shared.Version+" is ready to accelerate your downloads.";
  }
  UpdateNavButtons();
 }

 void UpdateNavButtons(){
  if(stepIndex==0){
   backBtn.Visible=true;
   backBtn.Enabled=false;
   cancelBtn.Visible=true;
   cancelBtn.Enabled=true;
   nextBtn.Location=new Point(390,12);
   nextBtn.Text="Next >";
   nextBtn.Enabled=acceptRadio.Checked;
  }else if(stepIndex==1){
   backBtn.Visible=true;
   backBtn.Enabled=true;
   cancelBtn.Visible=true;
   cancelBtn.Enabled=true;
   nextBtn.Location=new Point(390,12);
   nextBtn.Text="Install";
   nextBtn.Enabled=true;
  }else if(stepIndex==2){
   backBtn.Enabled=false;
   nextBtn.Enabled=false;
   cancelBtn.Enabled=false;
  }else{
   backBtn.Visible=false;
   cancelBtn.Visible=false;
   nextBtn.Location=new Point(484,12);
   nextBtn.Text="Finish";
   nextBtn.Enabled=true;
  }
 }

 async void OnNext(){
  if(stepIndex==0){ShowStep(1);return;}
  if(stepIndex==1){
   string target=dirBox.Text.Trim();
   string err=SetupEngine.ValidateInstallDir(target);
   if(err!=null){
    MessageBox.Show(this,err,"NodiDM Setup",MessageBoxButtons.OK,MessageBoxIcon.Warning);
    return;
   }
   if(SetupEngine.IsAppRunning()){
    var ans=MessageBox.Show(
     this,
     "NodiDM is currently running in the system tray.\n\nMake sure any active downloads are paused or finished, then click OK to close NodiDM and continue installation.",
     "Close Running NodiDM",
     MessageBoxButtons.OKCancel,
     MessageBoxIcon.Information
    );
    if(ans!=DialogResult.OK)return;
   }
   target=Path.GetFullPath(target);
   dirBox.Text=target;
   currentPct=0;
   progLog.Clear();
   ShowStep(2);
   installing=true;
   UpdateNavButtons();

   string lastLogged="";
   Action<int,string> report=(pct,msg)=>{
    if(IsDisposed||!IsHandleCreated)return;
    try{
     BeginInvoke(new Action(()=>{
      if(IsDisposed)return;
      currentPct=Math.Max(currentPct,Math.Min(100,pct));
      progStatus.Text=msg;
      progPct.Text=currentPct+"%";
      progBar.Invalidate();
      string key=msg;
      int paren=msg.IndexOf(" (",StringComparison.Ordinal);
      if(paren>0)key=msg.Substring(0,paren);
      if(key!=lastLogged){
       lastLogged=key;
       progLog.AppendText("["+DateTime.Now.ToString("HH:mm:ss")+"] "+key+"\r\n");
      }
     }));
    }catch{}
   };

   bool incMedia=mediaChk.Checked,scChk=shortcutChk.Checked,stChk=startChk.Checked;
   try{
    await Task.Run(()=>SetupEngine.InstallAll(target,incMedia,scChk,stChk,report));
    installing=false;
    finished=true;
    PopulateCompletionSummary();
    ShowStep(3);
   }catch(Exception ex){
    installing=false;
    MessageBox.Show(this,"Installation failed:\n"+ex.Message,"NodiDM Setup",MessageBoxButtons.OK,MessageBoxIcon.Error);
    ShowStep(1);
   }
   return;
  }
  if(stepIndex==3){
   string target=dirBox.Text.Trim();
   if(launchChk.Checked){
    string exe=Path.Combine(target,"NodiDM.exe");
    if(File.Exists(exe))SetupEngine.OpenInDesktopShell(exe,target);
   }
   if(guideChk.Checked){
    string guide=Path.Combine(target,"Connect.html");
    if(File.Exists(guide))SetupEngine.OpenInDesktopShell(guide,target);
   }
   if(openDirChk.Checked&&Directory.Exists(target)){
    try{Process.Start("explorer.exe","\""+target+"\"");}catch{}
   }
   Close();
  }
 }
}
#endif

sealed class UninstallForm : Form {
 static readonly Color BaseBg=Color.FromArgb(30,33,38);
 static readonly Color CardBg=Color.FromArgb(39,43,50);
 static readonly Color BorderCol=Color.FromArgb(56,62,72);
 static readonly Color Mint=Color.FromArgb(159,226,206);
 static readonly Color TextPrimary=Color.FromArgb(244,246,249);
 static readonly Color TextMuted=Color.FromArgb(166,175,188);
 Icon winIcon;

 public UninstallForm(string overrideDir){
  AutoScaleMode=AutoScaleMode.Dpi;
  Text="Uninstall NodiDM";
  ClientSize=new Size(480,240);
  FormBorderStyle=FormBorderStyle.FixedDialog;
  MaximizeBox=false;
  StartPosition=FormStartPosition.CenterScreen;
  BackColor=BaseBg;
  ForeColor=TextPrimary;
  Font=new Font("Segoe UI",9.5f);

  using(var b32=NodiWaveIcon.RenderApkBrandBitmap(32,0f,false)){
   IntPtr h=b32.GetHicon();
   using(var tmp=Icon.FromHandle(h))winIcon=(Icon)tmp.Clone();
  }
  Icon=winIcon;

  string dir=SetupEngine.FindInstalledLocation(overrideDir);
  var head=new Label{
   Text="Remove NodiDM Download Manager?",
   Location=new Point(20,18),Size=new Size(440,26),
   Font=new Font("Segoe UI Semibold",12f),ForeColor=Mint
  };
  var locLbl=new Label{
   Text="Folder: "+dir,
   Location=new Point(20,50),Size=new Size(440,42),ForeColor=TextMuted
  };
  var wipeChk=new CheckBox{
   Text="Also delete saved download queue history & local settings",
   Checked=false,Location=new Point(20,98),AutoSize=true,ForeColor=TextPrimary
  };
  var statusLbl=new Label{Text="",Location=new Point(20,136),Size=new Size(440,24),ForeColor=Mint};

  var removeBtn=new Button{
   Text="Uninstall",Location=new Point(264,186),Size=new Size(98,32),
   FlatStyle=FlatStyle.Flat,BackColor=Color.FromArgb(158,50,56),ForeColor=TextPrimary,Cursor=Cursors.Hand
  };
  removeBtn.FlatAppearance.BorderSize=0;

  var cancelBtn=new Button{
   Text="Cancel",Location=new Point(372,186),Size=new Size(88,32),
   FlatStyle=FlatStyle.Flat,BackColor=CardBg,ForeColor=TextPrimary,Cursor=Cursors.Hand
  };
  cancelBtn.FlatAppearance.BorderColor=BorderCol;
  cancelBtn.Click+=(s,e)=>Close();

  removeBtn.Click+=async(s,e)=>{
   removeBtn.Enabled=false;cancelBtn.Enabled=false;wipeChk.Enabled=false;
   bool wipe=wipeChk.Checked;
   await Task.Run(()=>SetupEngine.PerformUninstall(dir,wipe,true,(p,m)=>{
    if(!IsDisposed&&IsHandleCreated){
     try{BeginInvoke(new Action(()=>{if(!IsDisposed)statusLbl.Text=m;}));}catch{}
    }
   }));
   MessageBox.Show(this,"NodiDM has been uninstalled from your computer.","NodiDM Uninstall",MessageBoxButtons.OK,MessageBoxIcon.Information);
   Close();
  };

  FormClosed+=(s,e)=>{if(winIcon!=null)winIcon.Dispose();};
  Controls.AddRange(new Control[]{head,locLbl,wipeChk,statusLbl,removeBtn,cancelBtn});
 }
}
