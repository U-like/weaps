package dev.mobfgsr.mobile;
final class PresentHistory {
    final long[] ids=new long[128],content=new long[128],times=new long[128];
    final double[] intervals=new double[8192],submitLag=new double[8192];
    int head,count,valid,invalid,errors,expired,unique,skipped,n,pos,ln,lp;long lastContent,lastTime,lastId=-1;
    void reset(){head=count=valid=invalid=errors=expired=unique=skipped=n=pos=ln=lp=0;lastContent=lastTime=0;lastId=-1;}
    void add(long id,long image,long time){
        if(id==lastId)return;lastId=id;
        if(count==ids.length){expired++;head=(head+1)%ids.length;count--;}
        int i=(head+count)%ids.length;ids[i]=id;content[i]=image;times[i]=time;count++;
    }
    void resolve(long value){
        if(count==0)return;int i=head;head=(head+1)%ids.length;count--;
        if(value==-1){invalid++;return;}if(value==-2){expired++;return;}if(value<=0){errors++;return;}
        valid++;
        long image=content[i];
        if(image<=lastContent)return;
        if(lastContent>0){skipped+=(int)Math.max(0,image-lastContent-1);if(value>lastTime){intervals[pos++%intervals.length]=(value-lastTime)/1e6;n=Math.min(n+1,intervals.length);}}
        unique++;lastContent=image;lastTime=value;
        if(value>=times[i]){submitLag[lp++%submitLag.length]=(value-times[i])/1e6;ln=Math.min(ln+1,submitLag.length);}
    }
    String report(){
        return String.format(java.util.Locale.US,"EGL display present | unique %d | valid swaps %d | invalid %d | errors %d | expired %d | pending %d | content gaps %d | present P50/P99 %s | swap-to-display P50/P99 %s",
            unique,valid,invalid,errors,expired,count,skipped,n>0?String.format(java.util.Locale.US,"%.2f/%.2f ms",FramePipeline.percentile(intervals,n,.5),FramePipeline.percentile(intervals,n,.99)):"n/a",ln>0?String.format(java.util.Locale.US,"%.2f/%.2f ms",FramePipeline.percentile(submitLag,ln,.5),FramePipeline.percentile(submitLag,ln,.99)):"n/a");
    }
}
