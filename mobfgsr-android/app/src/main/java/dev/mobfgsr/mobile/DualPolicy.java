package dev.mobfgsr.mobile;
/** One-second windows. Queue depth responds to ready-frame starvation, not missed callbacks. */
final class DualPolicy {
    int depth=1,tier=0,depthChanges=0,tierChanges=0,stable=0,starved=0,over=0,under=0;
    long depthAt=Long.MIN_VALUE/2,tierAt=Long.MIN_VALUE/2;
    void update(long now,int readyMiss,int skippedSlots,double load,boolean valid,int thermal,boolean resolution,int maxTier){
        if(readyMiss>=2){starved++;stable=0;}else if(readyMiss==0&&skippedSlots==0){stable++;starved=0;}else{stable=starved=0;}
        if(depth==1&&starved>=2&&now-depthAt>=3000000000L){depth=2;depthChanges++;depthAt=now;stable=starved=0;}
        else if(depth==2&&stable>=10&&now-depthAt>=3000000000L){depth=1;depthChanges++;depthAt=now;stable=starved=0;}
        int next=tier;
        if(!resolution)next=0;
        else if(tier>maxTier)next=maxTier;
        else{
            boolean hot=thermal>=3;
            boolean overloaded=(valid&&load>.92)||(depth==2&&readyMiss>=2);
            boolean headroom=readyMiss==0&&skippedSlots==0&&valid&&load<.68&&thermal<2;
            over=overloaded?over+1:0;under=headroom?under+1:0;
            if(now-tierAt>=4000000000L){
                if(tier<maxTier&&(hot||over>=3))next=tier+1;
                else if(tier>0&&under>=12)next=tier-1;
            }
        }
        if(next!=tier){tier=next;tierChanges++;tierAt=now;over=under=0;}
    }
}
