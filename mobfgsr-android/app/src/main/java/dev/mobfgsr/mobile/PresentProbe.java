package dev.mobfgsr.mobile;
final class PresentProbe {
    static final boolean loaded;
    static {boolean ok=false;try{System.loadLibrary("mobpresent");ok=true;}catch(LinkageError e){}loaded=ok;}
    static native int enable();
    static native long nextId();
    static native long presentTime(long id);
    // One presenter GL thread only. Frame IDs identify swaps, content IDs identify unique generated images.
    final PresentHistory history=new PresentHistory();
    int status=-1;
    void surfaceChanged(){status=-1;history.reset();}
    void reset(){history.reset();}
    void beforeSwap(long content,long now){
        if(status==-1)status=loaded?enable():0;
        if(status!=1)return;
        for(int k=0;k<12&&history.count>0;k++){
            long v=presentTime(history.ids[history.head]);
            if(v==-2&&now-history.times[history.head]<1000000000L)break;
            history.resolve(v);
        }
        if(content>0){long id=nextId();if(id>=0)history.add(id,content,now);else history.errors++;}
    }
    String report(){return status==1?history.report():status==0?(loaded?"EGL present timestamps unsupported":"native timestamp module unavailable"):"EGL present timestamps not initialized";}
}
