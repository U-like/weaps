package dev.mobfgsr.mobile;
final class StrictPlan {
    static final String[] CONFIG={"Raw Spec CPU","Indexed","Indexed + backface","Indexed + backface + compact"};
    static final String[] WORK={"Native","Low","FG","SR+FG","SR only","SR real","FG synthetic","LR raster","SR pass fixed input"};
    static final int TRIALS=3*9*4;
    static int round(int i){return i/36;}
    static int work(int i){return (i/4)%9;}
    static int config(int i){int r=round(i),w=work(i),p=i%4;return Math.floorMod(r+w+(r==1?-p:p),4);}
    static int frames(int work){return work<5?60:24;}
    static boolean complete(double[] a){for(double x:a)if(!Double.isFinite(x)||x<=0)return false;return true;}
    static double min(double[] a){return complete(a)?Math.min(a[0],Math.min(a[1],a[2])):Double.NaN;}
    static double max(double[] a){return complete(a)?Math.max(a[0],Math.max(a[1],a[2])):Double.NaN;}
    static double median(double[] a){if(!complete(a))return Double.NaN;double[] b=a.clone();java.util.Arrays.sort(b);return b[1];}
    static boolean validTimer(double gpu,double wall){return Double.isFinite(gpu)&&gpu>0&&gpu<4290&&gpu<=wall*1.10+.30;}
    static boolean eligible(double refMse,double refSsim,double mse,double ssim){return Double.isFinite(mse)&&Double.isFinite(ssim)&&mse<=Math.max(1e-12,refMse)*Math.pow(10,.2/10)&&ssim>=refSsim-.005;}
    static boolean better(double[] prev,double[] next){return median(next)<=median(prev)*.98&&max(next)<min(prev);}
}
