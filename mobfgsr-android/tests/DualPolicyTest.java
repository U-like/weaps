package dev.mobfgsr.mobile;
public final class DualPolicyTest{
 static void ok(boolean b,String n){if(!b)throw new AssertionError(n);System.out.println("PASS "+n);}
 public static void main(String[] args){
  DualPolicy p=new DualPolicy();long t=10000000000L;
  for(int i=0;i<5;i++)p.update(t+=1000000000L,0,3,.5,true,0,true,3);
  ok(p.depth==1&&p.tier==0,"skipped callbacks do not increase depth");
  p.update(t+=1000000000L,3,0,.5,true,0,true,3);p.update(t+=1000000000L,3,0,.5,true,0,true,3);
  ok(p.depth==2,"sustained ready misses increase depth");
  for(int i=0;i<10;i++)p.update(t+=1000000000L,0,0,.5,true,0,true,3);
  ok(p.depth==1,"stable return to low latency");
  for(int i=0;i<3;i++)p.update(t+=1000000000L,0,0,.98,true,0,true,3);
  ok(p.tier==1,"sustained GPU overload");
  p.update(t+=1000000000L,0,0,.98,true,0,false,3);ok(p.tier==0,"AUTO off restores full resolution");
  p.update(t+=10000000000L,0,0,.5,true,3,true,2);ok(p.tier==1,"thermal downshift");
  for(int i=0;i<12;i++)p.update(t+=1000000000L,0,0,.5,true,0,true,2);
  ok(p.tier==0,"recovery with headroom");
  VsyncStats vs=new VsyncStats();vs.add(t+2000000,t,true,false,0);vs.add(t+18666667,t+16666667,true,false,0);
  ok(Math.abs(FramePipeline.percentile(vs.interval,vs.n,.99)-16.666667)<.0001,"separate VSync interval");
 }
}
