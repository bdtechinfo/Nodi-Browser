package io.nodi.browser;
import java.util.*;
final class HostRules {
 private static final Set<String> ADS=new HashSet<>(Arrays.asList(
  "doubleclick.net","googlesyndication.com","googleadservices.com","adservice.google.com",
  "adnxs.com","adsrvr.org","taboola.com","outbrain.com","criteo.com","criteo.net",
  "pubmatic.com","rubiconproject.com","openx.net","adsystem.com","amazon-adsystem.com",
  "adform.net","adroll.com","moatads.com","casalemedia.com","smartadserver.com",
  "scorecardresearch.com","advertising.com","media.net","adcolony.com","adzerk.net",
  "popads.net","popcash.net","exoclick.com","trafficjunky.net","adsterra.com",
  "google-analytics.com","analytics.google.com","hotjar.com","clarity.ms"));
 static boolean blocked(String host,boolean main,boolean enabled){
  if(main||!enabled||host==null)return false;
  host=host.toLowerCase(Locale.ROOT);
  if(host.endsWith("."))host=host.substring(0,host.length()-1);
  while(!host.isEmpty()){
   if(ADS.contains(host))return true;
   int dot=host.indexOf('.');
   if(dot<0)break;
   host=host.substring(dot+1);
  }
  return false;
 }
}
