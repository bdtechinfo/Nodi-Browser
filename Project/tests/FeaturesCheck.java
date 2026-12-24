package io.nodi.browser;
class FeaturesCheck{
 public static void main(String[] args)throws Exception{
  assert HostRules.blocked("AD.DOUBLECLICK.net.",false,true);
  assert HostRules.blocked("doubleclick.net",false,true);
  assert !HostRules.blocked("doubleclick.net",true,true);
  assert !HostRules.blocked("doubleclick.net",false,false);
  assert !HostRules.blocked("notdoubleclick.net",false,true);
  assert !HostRules.blocked("doubleclick.net.example.org",false,true);
  assert !HostRules.blocked(null,false,true);
  String u="https://example.org/notice?id=92&lang=bn";
  assert Qr.read(Qr.pixels(u,512),512,512).equals(u);
  System.out.println("Host filtering boundaries, main frame exception, toggle and QR round trip OK");
 }
}
