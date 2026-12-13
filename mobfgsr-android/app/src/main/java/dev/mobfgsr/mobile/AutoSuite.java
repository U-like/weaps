package dev.mobfgsr.mobile;
/** Single foreground suite. All measurement lengths exclude warmup/cooling. */
final class AutoSuite {
    static final int[] SECONDS={180,180,45};
    static final String[] NAMES={"Meta private / 120 FPS","Meta shared / 120 FPS","Adaptive load / 60 FPS"};
    int stage=0;
    boolean advance(){return ++stage<SECONDS.length;}
    boolean shared(){return stage==1;}
    boolean load(){return stage==2;}
    static boolean unsafe(int thermal,int battery){return thermal>=3||battery>=430;}
    static boolean cool(long seconds,int thermal,int battery,int baseline){
        return seconds>=20&&thermal<=1&&(battery<0||baseline<0||battery<=baseline+10);
    }
    static int progress(int stage,double measuredSeconds){
        double done=0,total=0;for(int i=0;i<SECONDS.length;i++){total+=SECONDS[i];if(i<stage)done+=SECONDS[i];}
        if(stage<SECONDS.length)done+=Math.max(0,Math.min(SECONDS[stage],measuredSeconds));
        return (int)Math.min(1000,Math.round(1000*done/total));
    }
}
