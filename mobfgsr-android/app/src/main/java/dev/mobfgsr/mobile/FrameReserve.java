package dev.mobfgsr.mobile;
/** Producer lookahead: permit a second pending slot before expensive real work.
 * One producer, FIFO order and ownership rules unchanged. Caller holds queue lock.
 */
final class FrameReserve {
    long riskUntil=0;
    double realMs=Double.NaN,fgMs=Double.NaN,cpuReal=0,cpuFG=0;
    void sample(double real,double fg){realMs=real;fgMs=fg;}
    void submitted(boolean real,double ms){
        if(!Double.isFinite(ms)||ms<0||ms>500)return;
        if(real)cpuReal=cpuReal==0?ms:cpuReal*.85+ms*.15;
        else cpuFG=cpuFG==0?ms:cpuFG*.85+ms*.15;
    }
    void miss(long now){riskUntil=Math.max(riskUntil,now+12000000000L);}
    double estimate(boolean real){
        double gpu=real?realMs:fgMs,cpu=real?cpuReal:cpuFG;
        return Double.isFinite(gpu)&&gpu>0?gpu+Math.max(.75,cpu)+.75:Double.NaN;
    }
    int limit(long now,int base,int phase,int mult,double periodMs){
        if(base>=2)return 2;
        boolean nearReal=phase==0||phase>=Math.max(1,mult-2);
        double real=estimate(true);
        boolean risk=now<riskUntil||(!Double.isFinite(real)?periodMs<=10:real>=periodMs);
        return nearReal&&risk?2:1;
    }
}
