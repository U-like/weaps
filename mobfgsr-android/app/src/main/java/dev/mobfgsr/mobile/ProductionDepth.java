package dev.mobfgsr.mobile;
/** Production reserve is rate-based, with starvation fallback, not a per-phase cost threshold. */
final class ProductionDepth {
    static int minimum(long period){return period<=10000000L?2:1;}
    final int minimum;
    int depth,changes,starved,stable;long changedAt,holdUntil,probeAt=Long.MIN_VALUE/2;
    ProductionDepth(long period){minimum=minimum(period);depth=minimum;}
    void update(long now,int readyMiss,int skipped){
        if(minimum==2)return;
        if(readyMiss>=2){starved++;stable=0;}else if(readyMiss==0&&skipped==0){stable++;starved=0;}else{starved=stable=0;}
        if(depth==1&&(starved>=2||(readyMiss>=2&&now-probeAt<=4000000000L))){
            boolean failedProbe=now-probeAt<=4000000000L;depth=2;changes++;changedAt=now;holdUntil=now+(failedProbe?30000000000L:6000000000L);starved=stable=0;
        }else if(depth==2&&stable>=6&&now>=holdUntil){
            depth=1;changes++;changedAt=probeAt=now;starved=stable=0;
        }
    }
}
/** Two metadata pairs suffice: FG never reads its own metadata, and only last Real is history. */
final class MetadataPair {
    private int history=-1;
    void reset(){history=-1;}
    int destination(){return history==0?1:0;}
    void commitReal(int pair){if(pair!=destination())throw new IllegalArgumentException("metadata alias");history=pair;}
    int history(){return history;}
}
