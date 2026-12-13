package dev.mobfgsr.mobile;
public final class ProductionTest{
 static void ok(boolean b,String s){if(!b)throw new AssertionError(s);System.out.println("PASS "+s);}
 public static void main(String[] args){
  ok(ProductionDepth.minimum(16666667)==1&&ProductionDepth.minimum(11111111)==1&&ProductionDepth.minimum(8333333)==2,"rate based defaults");
  ProductionDepth p=new ProductionDepth(16666667);long t=10000000000L;
  for(int i=0;i<4;i++)p.update(t+=1000000000L,0,4);
  ok(p.depth==1,"skipped callbacks do not expand queue");
  p.update(t+=1000000000L,3,0);p.update(t+=1000000000L,3,0);ok(p.depth==2,"starvation fallback");
  for(int i=0;i<6;i++)p.update(t+=1000000000L,0,0);ok(p.depth==1,"recover low latency");
  p.update(t+=1000000000L,3,0);ok(p.depth==2,"failed probe rollback");
  for(int i=0;i<10;i++)p.update(t+=1000000000L,0,0);ok(p.depth==2,"hold after failed probe");
  ProductionDepth q=new ProductionDepth(8333333);
  for(int i=0;i<60;i++)q.update(t+=1000000000L,0,0);ok(q.depth==2,"120 never shrinks below two");
  MetadataPair m=new MetadataPair();int a=m.destination();m.commitReal(a);int b=m.destination();
  ok(a!=b&&m.destination()==b&&m.history()==a,"FG always uses nonhistory metadata");
  m.commitReal(b);ok(m.destination()==a&&m.history()==b,"real alternation");
  TimedSamples s=new TimedSamples(4,5000000000L);s.add(1000000000L,80);s.add(7000000000L,16);s.add(8000000000L,17);
  ok(s.percentile(8000000000L,.99)==17,"old spikes excluded from rolling P99");
  s.add(9000000000L,18);s.add(10000000000L,19);ok(s.percentile(10000000000L,.5)==17,"ring wrap");
  ok(s.percentile(16000000000L,.99)==0,"empty recent window");
 }
}
