package dev.mobfgsr.mobile;
/** Conservative prediction from measured costs at the applied tier. No stale data is used for recovery. */
final class PredictivePolicy {
    int depth=1,tier=0,mult,depthChanges,tierChanges,multChanges;boolean externalDepth=false;
    int starved,stable,over,under,rateStable;
    long depthAt=Long.MIN_VALUE/2,tierAt=Long.MIN_VALUE/2,multAt=Long.MIN_VALUE/2,probeAt=Long.MIN_VALUE/2,depthHoldUntil=0;
    double predicted=Double.NaN;
    PredictivePolicy(int maxMult){mult=maxMult;}
    // Empirical scaling model: fixed overhead + pixel dependent work; intentionally conservative.
    static double fgScale(int tier){return tier==0?1:tier==1?.84:.70;}
    static double realScale(int tier){return tier==3?.90:1;}
    static double load(double real,double fg,int measuredTier,int candidateTier,int m,double slotMs){
        return (real*realScale(candidateTier)/realScale(measuredTier)+fg*fgScale(candidateTier)/fgScale(measuredTier)*(m-1))/(slotMs*m);
    }
    void update(long now,int readyMiss,int skipped,double real,double fg,int measuredTier,boolean valid,int thermal,boolean resolution,int maxTier,boolean autoMult,int maxMult,double slotMs){
        if(!externalDepth){if(readyMiss>=2){starved++;stable=0;}else if(readyMiss==0&&skipped==0){stable++;starved=0;}else{stable=starved=0;}
        if(depth==1&&readyMiss>=2&&now-probeAt<=4000000000L){depth=2;depthAt=now;depthHoldUntil=now+30000000000L;depthChanges++;stable=starved=0;}
        else if(depth==1&&starved>=3&&now-depthAt>=12000000000L){depth=2;depthAt=now;depthChanges++;stable=starved=0;}
        else if(depth==2&&stable>=6&&now-depthAt>=6000000000L&&now>=depthHoldUntil){depth=1;depthAt=probeAt=now;depthChanges++;stable=starved=0;}
        }
        valid=valid&&measuredTier==tier&&Double.isFinite(real)&&Double.isFinite(fg)&&real>0&&fg>0&&slotMs>0;
        predicted=valid?load(real,fg,measuredTier,tier,mult,slotMs):Double.NaN;
        if(!autoMult&&mult!=maxMult){mult=maxMult;multChanges++;multAt=now;}
        if(autoMult&&valid&&resolution&&thermal<3){
            // Change source cadence only at cycle boundary; use a safety margin and hysteresis.
            if(mult<maxMult&&predicted>.90){if(now-multAt>=1000000000L){mult++;multChanges++;multAt=now;rateStable=0;}return;}
            if(mult>2&&readyMiss==0&&skipped==0&&load(real,fg,measuredTier,tier,mult-1,slotMs)<.78)rateStable++;else rateStable=0;
            if(rateStable>=4&&now-multAt>=4000000000L){mult--;multChanges++;multAt=now;rateStable=0;return;}
        }
        int next=tier;
        if(!resolution)next=0;else if(tier>maxTier)next=maxTier;
        else {
            boolean hot=thermal>=3;
            boolean overloaded=(valid&&predicted>.93)||(depth==2&&readyMiss>=2);
            over=overloaded?over+1:0;
            // A candidate must fit the budget, rather than wait for a fixed 12-second threshold.
            boolean recovery=valid&&tier>0&&thermal<2&&readyMiss==0&&skipped<=1&&load(real,fg,measuredTier,tier-1,mult,slotMs)<.83;
            under=recovery?under+1:0;
            if(hot&&tier<maxTier&&now-tierAt>=2000000000L)next=tier+1;
            else if(over>=2&&now-tierAt>=2000000000L&&tier<maxTier){
                next=tier+1;
                if(valid){while(next<maxTier&&load(real,fg,measuredTier,next,mult,slotMs)>.98)next++;}
            }else if(under>=2&&now-tierAt>=2000000000L){
                next=tier-1;
                if(valid&&load(real,fg,measuredTier,0,mult,slotMs)<.72)next=0;
            }
        }
        if(next!=tier){tier=next;tierChanges++;tierAt=now;over=under=rateStable=0;}
    }
}
