package dev.mobfgsr.mobile;
/** Timestamped sample ring for exact trailing window, or full trial if window=0. */
final class TimedSamples {
    final double[] values;final long[] times;final long window;int pos,count;
    TimedSamples(int capacity,long window){values=new double[capacity];times=new long[capacity];this.window=window;}
    void reset(){pos=count=0;}
    void add(long time,double value){values[pos]=value;times[pos]=time;pos=(pos+1)%values.length;count=Math.min(count+1,values.length);}
    double percentile(long now,double q){
        if(count==0)return 0;
        double[] a=new double[count];int n=0;
        for(int i=0;i<count;i++)if(window==0||times[i]>=now-window)a[n++]=values[i];
        return FramePipeline.percentile(a,n,q);
    }
}
