package dev.mobfgsr.mobile;
final class StrictPlan {
    static final String[] CONFIG={"A GLSL + old gather","B CPU + old gather","C GLSL + fast gather","D CPU + fast gather"};
    static final String[] WORK={"Native","Low","FG","SR+FG","SR only","SR real","FG synthetic"};
    static final int TRIALS=3*7*4;
    static int round(int i){return i/28;}
    static int work(int i){return (i/4)%7;}
    // Rotate/reverse order to reduce correlation with warm-up and thermal drift.
    static int config(int i){int r=round(i),w=work(i),p=i%4;return Math.floorMod(r+w+(r==1?-p:p),4);}
    static int frames(int work){return work<5?60:24;}
    static boolean complete(double[] a){for(double x:a)if(!Double.isFinite(x)||x<=0)return false;return true;}
    static double min(double[] a){return complete(a)?Math.min(a[0],Math.min(a[1],a[2])):Double.NaN;}
    static double max(double[] a){return complete(a)?Math.max(a[0],Math.max(a[1],a[2])):Double.NaN;}
    static double median(double[] a){if(!complete(a))return Double.NaN;double[] b=a.clone();java.util.Arrays.sort(b);return b[1];}
}
