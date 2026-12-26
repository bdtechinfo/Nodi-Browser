package io.nodi.browser;
import android.content.Context;
import android.net.*;
import android.os.Handler;
import android.os.Looper;
import androidx.webkit.ProxyConfig;
import androidx.webkit.ProxyController;
import androidx.webkit.WebViewFeature;
import java.io.*;
import java.net.*;
import java.util.*;

final class NetworkShield {
 static final class Status {
  boolean connected;
  boolean vpnActive;
  boolean wifi;
  boolean cellular;
  boolean privateDnsActive;
  String privateDnsHost="";
  String interfaceName="";
  String dnsServers="";
  boolean proxyEnabled;
  String proxySpec="";
  boolean killSwitch;
 }

 static final String[][] DNS_PRESETS={
  {"AdGuard DNS (Blocks Ads & Trackers)","dns.adguard-dns.com"},
  {"Cloudflare 1.1.1.1 (Fast & Private)","one.one.one.one"},
  {"Cloudflare Malware Block","security.cloudflare-dns.com"},
  {"Mullvad Ad-Blocking DNS","adblock.dns.mullvad.net"},
  {"Quad9 Security DNS","dns.quad9.net"}
 };

 static Status inspect(Context c){
  Status st=new Status();
  if(Transfers.prefs!=null){
   st.killSwitch=Transfers.prefs.getBoolean("vpnOnly",false);
   st.proxyEnabled=Transfers.prefs.getBoolean("proxyOn",false);
   String scheme=Transfers.prefs.getString("proxyScheme","http");
   String host=Transfers.prefs.getString("proxyHost","");
   int port=Transfers.prefs.getInt("proxyPort",0);
   if(!host.isEmpty()&&port>0)st.proxySpec=scheme+"://"+host+":"+port;
  }
  try{
   ConnectivityManager cm=c.getSystemService(ConnectivityManager.class);
   if(cm==null)return st;
   Network active=cm.getActiveNetwork();
   if(active!=null){
    NetworkCapabilities caps=cm.getNetworkCapabilities(active);
    if(caps!=null){
     st.connected=caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
     st.vpnActive=caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)||!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN);
     st.wifi=caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
     st.cellular=caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR);
    }
    LinkProperties lp=cm.getLinkProperties(active);
    if(lp!=null){
     if(lp.getInterfaceName()!=null)st.interfaceName=lp.getInterfaceName();
     st.privateDnsActive=lp.isPrivateDnsActive();
     if(lp.getPrivateDnsServerName()!=null)st.privateDnsHost=lp.getPrivateDnsServerName();
     StringBuilder dns=new StringBuilder();
     for(InetAddress addr:lp.getDnsServers()){
      if(dns.length()>0)dns.append(", ");
      dns.append(addr.getHostAddress());
      if(dns.length()>42)break;
     }
     st.dnsServers=dns.toString();
    }
   }
   if(!st.vpnActive){
    for(Network n:cm.getAllNetworks()){
     NetworkCapabilities nc=cm.getNetworkCapabilities(n);
     if(nc!=null&&nc.hasTransport(NetworkCapabilities.TRANSPORT_VPN)&&nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)){
      st.vpnActive=true;
      LinkProperties vlp=cm.getLinkProperties(n);
      if(vlp!=null&&vlp.getInterfaceName()!=null)st.interfaceName=vlp.getInterfaceName();
      break;
     }
    }
   }
   if(!st.vpnActive){
    Enumeration<NetworkInterface> ifs=NetworkInterface.getNetworkInterfaces();
    while(ifs!=null&&ifs.hasMoreElements()){
     NetworkInterface nif=ifs.nextElement();
     String nm=nif.getName()==null?"":nif.getName().toLowerCase(Locale.ROOT);
     if(nif.isUp()&&(nm.startsWith("tun")||nm.startsWith("wg")||nm.startsWith("ppp")||nm.startsWith("tap"))){
      st.vpnActive=true;if(st.interfaceName.isEmpty())st.interfaceName=nif.getName();break;
     }
    }
   }
  }catch(Exception ignored){}
  return st;
 }

 static boolean isVpnActive(Context c){
  return inspect(c).vpnActive;
 }

 static boolean shouldBlockWithoutVpn(Context c){
  if(Transfers.prefs==null||!Transfers.prefs.getBoolean("vpnOnly",false))return false;
  return !isVpnActive(c);
 }

 static boolean proxySupported(){
  try{
   return WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE);
  }catch(Throwable t){return false;}
 }

 static void applySavedProxy(Runnable onApplied){
  if(Transfers.prefs==null||!proxySupported())return;
  boolean on=Transfers.prefs.getBoolean("proxyOn",false);
  String scheme=Transfers.prefs.getString("proxyScheme","http");
  String host=Transfers.prefs.getString("proxyHost","").trim();
  int port=Transfers.prefs.getInt("proxyPort",0);
  Handler main=new Handler(Looper.getMainLooper());
  try{
   if(on&&!host.isEmpty()&&port>=1&&port<=65535){
    String rule=("socks5".equalsIgnoreCase(scheme)?"socks5://":"http://")+host+":"+port;
    ProxyConfig cfg=new ProxyConfig.Builder()
     .addProxyRule(rule)
     .addBypassRule("127.0.0.1")
     .addBypassRule("localhost")
     .addBypassRule("<local>")
     .build();
    ProxyController.getInstance().setProxyOverride(cfg,main::post,()->{if(onApplied!=null)onApplied.run();});
   }else{
    ProxyController.getInstance().clearProxyOverride(main::post,()->{if(onApplied!=null)onApplied.run();});
   }
  }catch(Exception e){
   if(onApplied!=null)onApplied.run();
  }
 }

 interface ProbeCallback{void done(boolean ok,String summary);}

 static void testProxyEndpoint(String host,int port,ProbeCallback cb){
  Handler main=new Handler(Looper.getMainLooper());
  new Thread(()->{
   long t0=System.currentTimeMillis();
   try(Socket s=new Socket()){
    s.connect(new InetSocketAddress(host.trim(),port),4500);
    long ms=Math.max(1,System.currentTimeMillis()-t0);
    main.post(()->cb.done(true,"Proxy reachable • "+ms+" ms latency"));
   }catch(Exception e){
    main.post(()->cb.done(false,"Unreachable • "+e.getClass().getSimpleName()));
   }
  }).start();
 }

 static void verifyExitIp(ProbeCallback cb){
  Handler main=new Handler(Looper.getMainLooper());
  new Thread(()->{
   try{
    java.net.Proxy proxy=java.net.Proxy.NO_PROXY;
    if(Transfers.prefs!=null&&Transfers.prefs.getBoolean("proxyOn",false)){
     String scheme=Transfers.prefs.getString("proxyScheme","http");
     String host=Transfers.prefs.getString("proxyHost","").trim();
     int port=Transfers.prefs.getInt("proxyPort",0);
     if(!host.isEmpty()&&port>0){
      proxy=new java.net.Proxy("socks5".equalsIgnoreCase(scheme)?java.net.Proxy.Type.SOCKS:java.net.Proxy.Type.HTTP,new InetSocketAddress(host,port));
     }
    }
    HttpURLConnection conn=proxy==java.net.Proxy.NO_PROXY
     ?(HttpURLConnection)new URL("https://1.1.1.1/cdn-cgi/trace").openConnection()
     :(HttpURLConnection)new URL("https://1.1.1.1/cdn-cgi/trace").openConnection(proxy);
    conn.setConnectTimeout(7000);conn.setReadTimeout(7000);
    conn.setRequestProperty("User-Agent","NodiBrowser/Android");
    String ip="",loc="",tls="",warp="",sni="";
    try(BufferedReader br=new BufferedReader(new InputStreamReader(conn.getInputStream(),"UTF-8"))){
     String line;
     while((line=br.readLine())!=null){
      if(line.startsWith("ip="))ip=line.substring(3).trim();
      else if(line.startsWith("loc="))loc=line.substring(4).trim();
      else if(line.startsWith("tls="))tls=line.substring(4).trim();
      else if(line.startsWith("warp="))warp=line.substring(5).trim();
      else if(line.startsWith("sni="))sni=line.substring(4).trim();
     }
    }
    String info="Exit IP: "+(ip.isEmpty()?"Unknown":ip)
     +(loc.isEmpty()?"":"  •  Region: "+loc)
     +(tls.isEmpty()?"":"\n"+tls+(sni.isEmpty()?"":" (SNI "+sni+")"))
     +("on".equals(warp)||"plus".equals(warp)?"  •  Cloudflare WARP":"");
    final boolean hasIp=!ip.isEmpty();
    main.post(()->cb.done(hasIp,info));
   }catch(Exception e){
    main.post(()->cb.done(false,"Connection check blocked or offline ("+e.getClass().getSimpleName()+")"));
   }
  }).start();
 }
}
