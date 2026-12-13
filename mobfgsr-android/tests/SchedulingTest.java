package dev.mobfgsr.mobile;
public final class SchedulingTest {
 static void ok(boolean b,String n){if(!b)throw new AssertionError(n);System.out.println("PASS "+n);}
 public static void main(String[] args){
  FrameReserve p=new FrameReserve();long t=10000000000L;
  p.sample(13.7,3.3);p.submitted(true,1);
  ok(p.limit(t,1,0,4,8.33)==2&&p.limit(t,1,3,4,8.33)==2,"reserve before real at 120");
  ok(p.limit(t,1,1,4,8.33)==1,"cheap FG drains reserve");
  ok(p.limit(t,1,0,2,16.67)==1,"60 FPS no unnecessary reserve");
  p.miss(t);ok(p.limit(t+1000000000L,1,0,2,16.67)==2,"immediate risk reserve");
  ok(p.limit(t+13000000000L,1,0,2,16.67)==1,"risk expires");
  ok(p.limit(t,2,1,4,8.33)==2,"fixed depth two respected");
  long display=8333333L;
  ok(CadenceBounds.min(11111111L,display)==display&&CadenceBounds.max(11111111L,display)==2*display,"90 FPS legal intervals");
  ok(CadenceBounds.min(16666666L,display)==2*display&&CadenceBounds.max(16666666L,display)==2*display,"60 FPS legal interval");
  FramePipeline.Stats s=new FramePipeline.Stats();s.present(t,11111111L,0,display,2*display);
  s.present(t+display,11111111L,0,display,2*display);
  s.present(t+3*display,11111111L,0,display,2*display);
  ok(s.late==0&&s.shortCount==0,"90 FPS alternation not late or short");
  PredictivePolicy policy=new PredictivePolicy(2);long now=t;
  for(int i=0;i<3;i++)policy.update(now+=1000000000L,3,0,14,3.4,0,true,0,false,3,false,2,16.67);
  ok(policy.depth==2,"base depth increases");
  for(int i=0;i<6;i++)policy.update(now+=1000000000L,0,0,14,3.4,0,true,0,false,3,false,2,16.67);
  ok(policy.depth==1,"base depth attempts recovery");
  policy.update(now+=1000000000L,3,0,14,3.4,0,true,0,false,3,false,2,16.67);
  ok(policy.depth==2,"failed depth reduction immediately undone");
  for(int i=0;i<6;i++)policy.update(now+=1000000000L,0,0,14,3.4,0,true,0,false,3,false,2,16.67);
  ok(policy.depth==2,"failed probe locks reserve");
 }
}
