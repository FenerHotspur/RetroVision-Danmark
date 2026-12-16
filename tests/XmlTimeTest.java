/** Compares XmlTime.parse with the old SimpleDateFormat code on 200 010 times incl. DST. Run: tools/run_tests.sh */
import dk.sefblood.retrovision.XmlTime;
import java.text.SimpleDateFormat; import java.util.*;
public class XmlTimeTest {
  static long ref(String s){ s=s.trim();
    try { return new SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US).parse(s).getTime(); } catch (Exception ignored) { }
    try { return new SimpleDateFormat("yyyyMMddHHmmss", Locale.US).parse(s.length() >= 14 ? s.substring(0, 14) : s).getTime(); } catch (Exception e) { return 0; } }
  public static void main(String[] a){
    TimeZone.setDefault(TimeZone.getTimeZone("Europe/Copenhagen"));
    Random r=new Random(7); int bad=0,n=0;
    List<String> cases=new ArrayList<>(Arrays.asList("20261216030000 +0100","20260329015959 +0000","20240229120000 -0530","20261231235959 +1400","20261216030000","20260329023000","20261025023000"," 20261216030000 +0100 ","garbage",""));
    for(int i=0;i<200000;i++){int y=1990+r.nextInt(60),mo=1+r.nextInt(12),d=1+r.nextInt(28),h=r.nextInt(24),mi=r.nextInt(60),s=r.nextInt(60);
      String b=String.format("%04d%02d%02d%02d%02d%02d",y,mo,d,h,mi,s);
      int k=r.nextInt(3); cases.add(k==0?b:b+" "+(r.nextBoolean()?"+":"-")+String.format("%02d%02d",r.nextInt(14),r.nextInt(4)*15));}
    for(String c:cases){n++; long x=XmlTime.parse(c), y=ref(c); if(x!=y){bad++; if(bad<10)System.out.println("DIFF '"+c+"' new="+x+" ref="+y);}}
    long t0=System.nanoTime(); for(String c:cases)XmlTime.parse(c); long t1=System.nanoTime(); for(String c:cases)ref(c); long t2=System.nanoTime();
    System.out.println("cases="+n+" diffs="+bad+"  new="+(t1-t0)/n+" ns/parse  old="+(t2-t1)/n+" ns/parse");
    System.exit(bad==0?0:1);}}
