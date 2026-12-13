package dev.mobfgsr.mobile;
public final class FrameControlTest {
    static void ok(boolean b,String name){if(!b)throw new AssertionError(name);System.out.println("PASS "+name);}
    public static void main(String[] a){
        FrameControl.Clock c=new FrameControl.Clock();long p=16666667L,t=1000000000L;
        ok(c.due(t,p,0),"first");ok(!c.due(t+8000000,p,0),"skip early");ok(c.due(t+p,p,0),"regular");
        ok(c.due(t+3*p+1000000,p,0),"late");ok(c.due(t+3*p+2000000,p,0),"late debt not lost");
        ok(c.due(t+100*p,p,0)&&c.deadline>=t+99*p,"bounded debt");
        c.reset();ok(c.due(t+200*p,p,0),"reset");
        FrameControl.Policy q=new FrameControl.Policy();long n=10000000000L;int tier=0;
        q.switched(n);for(int k=0;k<7;k++)tier=q.choose(tier,2,n+3000000000L+k*100000000L,1.2,0,false,true);
        ok(tier==0,"hysteresis");tier=q.choose(tier,2,n+4000000000L,1.2,0,false,true);ok(tier==1,"overload");
        for(int k=0;k<20;k++)tier=q.choose(tier,2,n+4100000000L+k*10000000L,1.3,0,false,true);ok(tier==1,"cooldown");
        for(int k=0;k<12;k++)tier=q.choose(tier,2,n+7000000000L+k*100000000L,1.3,0,true,true);ok(tier==2,"second tier");
        for(int k=0;k<79;k++)tier=q.choose(tier,2,n+12000000000L+k*100000000L,.4,0,false,true);ok(tier==2,"slow recovery");
        tier=q.choose(tier,2,n+21000000000L,.4,0,false,true);ok(tier==1,"recover one");
        for(int k=0;k<100;k++)tier=q.choose(tier,2,n+25000000000L+k*100000000L,.4,2,false,true);ok(tier==1,"no recovery when warm");
        c.reset();ok(c.dueEven(t,p,0),"even first");ok(c.dueEven(t+3*p,p,0),"even late");ok(!c.dueEven(t+3*p+p/2,p,0),"even blocks short burst");ok(c.dueEven(t+4*p,p,0),"even resumes");
        System.out.println("FrameControl tests complete");
    }
}
