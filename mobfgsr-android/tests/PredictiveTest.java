package dev.mobfgsr.mobile;
public final class PredictiveTest{
 static void ok(boolean b,String s){if(!b)throw new AssertionError(s);System.out.println("PASS "+s);}
 static void tick(PredictivePolicy p,long t,int miss,int skip,double r,double f,int tier,boolean valid,boolean auto,int max,double budget){p.update(t,miss,skip,r,f,tier,valid,0,true,3,auto,max,budget);}
 public static void main(String[] args){
  PredictivePolicy p=new PredictivePolicy(2);long t=10000000000L;
  for(int i=0;i<4;i++)tick(p,t+=1000000000L,0,3,14,3.4,0,true,false,2,16.6667);
  ok(p.depth==1&&p.tier==0,"callback misses alone do not increase depth or reduce quality");
  for(int i=0;i<3;i++)tick(p,t+=1000000000L,3,0,42,10,0,true,false,2,16.6667);
  ok(p.depth==2&&p.tier==3,"sustained overload predicted reduction");
  for(int i=0;i<3;i++)tick(p,t+=1000000000L,0,0,14,2.4,0,true,false,2,16.6667);
  ok(p.tier==3,"stale tier samples cannot restore quality");
  for(int i=0;i<2;i++)tick(p,t+=1000000000L,0,0,14,2.4,3,true,false,2,16.6667);
  ok(p.tier==0,"rapid recovery to full quality");
  for(int i=0;i<6;i++)tick(p,t+=1000000000L,0,0,14,3.4,0,true,false,2,16.6667);
  ok(p.depth==1,"low latency recovery");
  PredictivePolicy m=new PredictivePolicy(4);
  for(int i=0;i<4;i++)tick(m,t+=1000000000L,0,0,8,2,0,true,true,4,8.3333);
  ok(m.mult==3,"auto multiplier reduces when source cadence fits");
  for(int i=0;i<4;i++)tick(m,t+=1000000000L,0,0,20,3,0,true,true,4,8.3333);
  ok(m.mult==4,"auto multiplier increases on overload");
  for(int fps:new int[]{60,90,120}){
    PhaseGrid g=new PhaseGrid();long nominal=8333333L,actual=8250000L;int count=0;
    for(int i=0;i<7200;i++)count+=g.due(1000000000L+i*actual,1000000000L/fps,nominal);
    ok(Math.abs(count-fps*60)<=1,"phase grid "+fps+" fps under clock drift");
  }
  PhaseGrid g=new PhaseGrid();ok(g.due(1000000000L,16666666,8333333)==1&&g.due(1050000000L,16666666,8333333)==3,"missed slots accounted");
 }
}
