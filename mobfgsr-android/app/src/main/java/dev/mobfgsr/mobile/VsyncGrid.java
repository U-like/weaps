package dev.mobfgsr.mobile;
/** Quantized VSync phase for integer refresh/output ratios; fractional rates retain deadline scheduling. */
final class VsyncGrid {
    long anchor=0,nextIndex=0,lastIndex=-1;
    void reset(){anchor=0;nextIndex=0;lastIndex=-1;}
    int due(long vsync,long period,long displayPeriod){
        if(vsync<=0||period<=0||displayPeriod<=0)return 0;
        double ratio=period/(double)displayPeriod;long stride=Math.max(1,Math.round(ratio));
        if(Math.abs(ratio-stride)>.04)return -1;
        if(anchor==0){anchor=vsync;nextIndex=0;}
        long index=Math.round((vsync-anchor)/(double)displayPeriod);
        if(index<=lastIndex)return 0;lastIndex=index;
        if(index<nextIndex)return 0;
        long slots=1+(index-nextIndex)/stride;nextIndex+=slots*stride;
        return (int)Math.min(Integer.MAX_VALUE,slots);
    }
}
