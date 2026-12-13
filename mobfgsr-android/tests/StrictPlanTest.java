package dev.mobfgsr.mobile;
public final class StrictPlanTest {
    static void ok(boolean b,String n){if(!b)throw new AssertionError(n);System.out.println("PASS "+n);}
    public static void main(String[] a){
        int[][][] count=new int[3][9][4];for(int i=0;i<StrictPlan.TRIALS;i++)count[StrictPlan.round(i)][StrictPlan.work(i)][StrictPlan.config(i)]++;
        boolean all=true;for(int[][] r:count)for(int[] w:r)for(int v:w)all&=v==1;ok(all,"108 balanced trials");
        ok(StrictPlan.frames(0)%2==0&&StrictPlan.frames(0)%3==0&&StrictPlan.frames(0)%4==0,"complete FG cycles");
        ok(StrictPlan.median(new double[]{7,3,5})==5,"median");
        ok(StrictPlan.min(new double[]{7,3,5})==3&&StrictPlan.max(new double[]{7,3,5})==7,"range");
        ok(Double.isNaN(StrictPlan.median(new double[]{1,2,Double.NaN})),"reject incomplete");
        ok(!StrictPlan.validTimer(5.49,2.80)&&StrictPlan.validTimer(4.26,4.63),"reject impossible timer");
        ok(!StrictPlan.validTimer(0,10)&&!StrictPlan.validTimer(4295,5000),"reject invalid or overflow");
        ok(StrictPlan.eligible(10,.85,10.2,.849)&&!StrictPlan.eligible(10,.85,12,.849)&&!StrictPlan.eligible(10,.85,10,.83),"quality gate");
        ok(StrictPlan.better(new double[]{10,10.1,10.2},new double[]{9,9.1,9.2}),"clear speed win");
        ok(!StrictPlan.better(new double[]{10,10.1,10.2},new double[]{9.9,10,10.3}),"no noisy selection");
        ok(StrictPlan.config(0)!=StrictPlan.config(36)&&StrictPlan.config(36)!=StrictPlan.config(72),"rotate order");
    }
}
