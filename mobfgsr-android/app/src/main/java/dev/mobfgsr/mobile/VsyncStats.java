package dev.mobfgsr.mobile;
final class VsyncStats {
    final double[] interval,lag;final TimedSamples recentInterval,recentLag;
    VsyncStats(){this(0);}
    VsyncStats(long window){int capacity=window==0?32768:1024;interval=new double[capacity];lag=new double[capacity];recentInterval=new TimedSamples(capacity,window);recentLag=new TimedSamples(capacity,window);}int n,pos,ln,lp,shown,starved,skipped;long last;
    void reset(){n=pos=ln=lp=shown=starved=skipped=0;last=0;recentInterval.reset();recentLag.reset();}
    void add(long callback,long vsync,boolean fresh,boolean underrun,int missed){
        skipped+=missed;if(underrun)starved++;
        if(!fresh||vsync<=0)return;
        shown++;
        if(last>0&&vsync>last){recentInterval.add(callback,(vsync-last)/1e6);interval[pos++%interval.length]=(vsync-last)/1e6;n=Math.min(n+1,interval.length);}
        last=vsync;recentLag.add(callback,Math.max(0,(callback-vsync)/1e6));lag[lp++%lag.length]=Math.max(0,(callback-vsync)/1e6);ln=Math.min(ln+1,lag.length);
    }
    String report(){
        if(shown==0)return "VSync selection n/a";
        return String.format(java.util.Locale.US,"VSync selected P50/P99 %.2f/%.2f ms | callback lag P50/P99 %.2f/%.2f ms | ready misses %d | skipped VSync slots %d",
            recentInterval.percentile(System.nanoTime(),.5),recentInterval.percentile(System.nanoTime(),.99),recentLag.percentile(System.nanoTime(),.5),recentLag.percentile(System.nanoTime(),.99),starved,skipped);
    }
}
