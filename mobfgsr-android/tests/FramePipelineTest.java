package dev.mobfgsr.mobile;
public final class FramePipelineTest {
    static void ok(boolean x,String s){if(!x)throw new AssertionError(s);System.out.println("PASS "+s);}
    public static void main(String[] args){
        ok(FramePipeline.stopReason(false,0,false,false,"same","same")==null,"stable settings do not abort");
        ok("cancel button".equals(FramePipeline.stopReason(true,0,false,false,"same","same")),"explicit cancel");
        ok("thermal status 3".equals(FramePipeline.stopReason(false,3,false,false,"same","same")),"thermal stop");
        ok(FramePipeline.stopReason(false,0,false,false,"a","b").contains("render controls changed"),"report actual settings change");
        FramePipeline.Slots q=new FramePipeline.Slots();ok(q.free()==0&&q.peek()==-1,"empty");
        q.push(0);q.push(1);ok(q.peek()==0&&q.free()==2,"FIFO pending");
        ok(q.pop()==0&&q.held==0&&q.free()==2,"held slot protected");
        q.push(2);ok(q.free()==-1,"all slots owned");
        ok(q.pop()==1&&q.free()==0,"release previous held only");
        q.push(0);ok(q.pop()==2&&q.pop()==0&&q.peek()==-1,"wrap order");
        q.reset();ok(q.held==-1&&q.count==0,"reset");
        FramePipeline.PresentClock c=new FramePipeline.PresentClock();long p=16666667L,t=1000000000L;
        ok(c.due(t,p,0)==1,"first presentation");
        ok(c.due(t+p/2,p,0)==0,"no early presentation");
        ok(c.due(t+p,p,0)==1,"next presentation");
        ok(c.due(t+4*p,p,0)==3,"missed slots counted");
        ok(c.due(t+4*p+p/2,p,0)==0,"no catchup burst");
        FramePipeline.Stats s=new FramePipeline.Stats();s.produce(true);s.produce(false);s.present(t,p,t-5000000);s.present(t+p,p,t+p-6000000);
        ok(s.generated==2&&s.real==1&&s.shown==2&&s.ageN==2&&s.intervalN==1,"independent counts");
        ok(Math.abs(FramePipeline.percentile(s.interval,s.intervalN,.99)-16.666667)<.0001,"submission cadence");
        s.present(t+3*p,p,t+2*p);ok(s.late==1&&s.shortCount==0,"late interval");
    }
}
