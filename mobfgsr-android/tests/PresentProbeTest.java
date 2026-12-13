package dev.mobfgsr.mobile;
public final class PresentProbeTest{
 static void ok(boolean b,String n){if(!b)throw new AssertionError(n);System.out.println("PASS "+n);}
 public static void main(String[] args){
  PresentHistory h=new PresentHistory();long t=1000000000L;
  h.add(0,1,t);h.resolve(-1);h.add(1,1,t+8000000L);h.resolve(t+16000000L);
  h.add(2,1,t+16000000L);h.resolve(t+24000000L);h.add(3,2,t+24000000L);h.resolve(t+32666667L);
  ok(h.unique==2&&h.valid==3&&h.invalid==1&&h.skipped==0&&h.n==1,"repeated swaps do not count as unique");
  h.add(4,4,t+33000000L);h.resolve(t+49333334L);ok(h.skipped==1,"content gap");
  h.add(5,5,t+50000000L);h.resolve(-2);ok(h.expired==1,"pending timeout not display");
  h.reset();ok(h.unique==0&&h.count==0,"measurement reset");
  VsyncGrid g=new VsyncGrid();long p=8333333L;
  ok(g.due(t,2*p,p)==1&&g.due(t+p,2*p,p)==0&&g.due(t+2*p+1000000L,2*p,p)==1,"two display periods");
  ok(g.due(t+3*p,2*p,p)==0&&g.due(t+6*p,2*p,p)==2,"missed scheduled slot");
  g.reset();ok(g.due(t,11111111L,p)==-1,"fractional ratio fallback");
 }
}
