package dev.mobfgsr.mobile;
/** Callback interval bounds account for fractional output/display ratios. */
final class CadenceBounds {
    static long min(long period,long display){if(display<=0)return period;double r=period/(double)display;return Math.max(1,(long)Math.floor(r+.04))*display;}
    static long max(long period,long display){if(display<=0)return period;return Math.max(1,(long)Math.ceil(period/(double)display-.04))*display;}
}
