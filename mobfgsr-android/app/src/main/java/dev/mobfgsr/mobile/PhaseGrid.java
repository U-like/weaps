package dev.mobfgsr.mobile;
/** Incremental, refresh-period tracking grid. Fractional target rates use a rounded slot sequence. */
final class PhaseGrid {
    long last=0,index=0,sequence=0;
    double estimate=0;
    void reset(){last=index=sequence=0;estimate=0;}
    int due(long vsync,long outputPeriod,long nominal){
        if(vsync<=0||outputPeriod<=0||nominal<=0)return 0;
        if(last==0){last=vsync;estimate=nominal;sequence=1;return 1;}
        if(vsync<=last)return 0;
        long delta=vsync-last;
        long steps=Math.max(1,Math.round(delta/estimate));
        double sample=delta/(double)steps;
        if(sample>=nominal*.94&&sample<=nominal*1.06)estimate=.96*estimate+.04*sample;
        last=vsync;index+=steps;
        // Keep requested output ratio tied to nominal refresh, not small measured clock drift.
        double ratio=Math.max(1,outputPeriod/(double)nominal);
        long due=0;
        if(Math.round(sequence*ratio)<=index){
            long end=(long)Math.floor((index+.499999999)/ratio);
            due=Math.max(1,end-sequence+1);sequence+=due;
        }
        return (int)Math.min(Integer.MAX_VALUE,due);
    }
}
