package io.nodi.browser;
import java.io.*;
import java.util.zip.GZIPInputStream;

class FeaturesCheck{
 public static void main(String[] args)throws Exception{
  // Load packed 222k+ official AdGuard/EasyList/EasyPrivacy/Peter Lowe binary filter database
  File dat=new File("assets/adblock.dat");
  assert dat.exists():"Missing assets/adblock.dat";
  try(DataInputStream head=new DataInputStream(new FileInputStream(dat))){
   int count=head.readInt();
   assert count>200000:"Expected 200k+ official domains, got "+count;
   try(DataInputStream gz=new DataInputStream(new BufferedInputStream(new GZIPInputStream(head),32768))){
    long[] arr=new long[count];
    for(int i=0;i<count;i++)arr[i]=gz.readLong();
    HostRules.HASHES=arr;
   }
  }
  assert HostRules.activeRuleCount()>200000;
  assert HostRules.blocked("AD.DOUBLECLICK.net.",false,true);
  assert HostRules.blocked("doubleclick.net",false,true);
  assert HostRules.blocked("pagead2.googlesyndication.com",false,true);
  assert HostRules.blocked("cdn.popads.net",false,true);
  assert HostRules.blocked("trc.taboola.com",false,true);
  assert !HostRules.blocked("doubleclick.net",true,true);
  assert !HostRules.blocked("doubleclick.net",false,false);
  assert !HostRules.blocked("notdoubleclick.net",false,true);
  assert !HostRules.blocked("doubleclick.net.example.org",false,true);
  assert !HostRules.blocked(null,false,true);

  // Never block essential safe domains
  assert !HostRules.blocked("www.youtube.com",false,true);
  assert !HostRules.blocked("rr1---sn-a5mekn6z.googlevideo.com",false,true);
  assert !HostRules.blocked("www.jaberit.com",false,true);
  assert !HostRules.blocked("github.com",false,true);
  assert !HostRules.blocked("www.gstatic.com",false,true);

  // Per-site allowlist round-trip
  HostRules.setSiteAllowed("news.example.com",true);
  assert HostRules.isSiteAllowed("sub.news.example.com");
  HostRules.setSiteAllowed("news.example.com",false);
  assert !HostRules.isSiteAllowed("news.example.com");

  // Proxy port validation
  assert HostRules.parsePort("9050")==9050;
  assert HostRules.parsePort("0")==-1;
  assert HostRules.parsePort("70000")==-1;

  String u="https://example.org/notice?id=92&lang=bn";
  assert Qr.read(Qr.pixels(u,512),512,512).equals(u);
  System.out.println("Host filtering ("+HostRules.activeRuleCount()+" official rules), safety allowlist, per-site pause, proxy checks and QR round trip OK");
 }
}
