package dev.mobfgsr.mobile;
final class VsyncStats {
    final double[] interval=new double[8192],lag=new double[8192];int n,pos,ln,lp,shown,starved,skipped;long last;
    void reset(){n=pos=ln=lp=shown=starved=skipped=0;last=0;}
    void add(long callback,long vsync,boolean fresh,boolean underrun,int missed){
        skipped+=missed;if(underrun)starved++;
        if(!fresh||vsync<=0)return;
        shown++;
        if(last>0&&vsync>last){interval[pos++%interval.length]=(vsync-last)/1e6;n=Math.min(n+1,interval.length);}
        last=vsync;lag[lp++%lag.length]=Math.max(0,(callback-vsync)/1e6);ln=Math.min(ln+1,lag.length);
    }
    String report(){
        if(shown==0)return "VSync selection n/a";
        return String.format(java.util.Locale.US,"VSync selected P50/P99 %.2f/%.2f ms | callback lag P50/P99 %.2f/%.2f ms | ready misses %d | skipped VSync slots %d",
            FramePipeline.percentile(interval,n,.5),FramePipeline.percentile(interval,n,.99),FramePipeline.percentile(lag,ln,.5),FramePipeline.percentile(lag,ln,.99),starved,skipped);
    }
}
