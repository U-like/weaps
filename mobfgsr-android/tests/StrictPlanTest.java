package dev.mobfgsr.mobile;
public final class StrictPlanTest {
    static void ok(boolean b,String n){if(!b)throw new AssertionError(n);System.out.println("PASS "+n);}
    public static void main(String[] a){
        int[][][] count=new int[3][7][4];
        for(int i=0;i<StrictPlan.TRIALS;i++)count[StrictPlan.round(i)][StrictPlan.work(i)][StrictPlan.config(i)]++;
        boolean complete=true;for(int[][] r:count)for(int[] w:r)for(int v:w)complete&=v==1;
        ok(complete,"84 unique trials / balanced combinations");
        ok(StrictPlan.frames(0)%2==0&&StrictPlan.frames(0)%3==0&&StrictPlan.frames(0)%4==0,"complete FG cycles");
        ok(StrictPlan.median(new double[]{7,3,5})==5,"median");
        ok(StrictPlan.min(new double[]{7,3,5})==3&&StrictPlan.max(new double[]{7,3,5})==7,"range");
        ok(Double.isNaN(StrictPlan.median(new double[]{1,2,Double.NaN})),"reject incomplete or disjoint");
        ok(Double.isNaN(StrictPlan.median(new double[]{1,2,0})),"reject invalid timer");
        ok(StrictPlan.config(0)!=StrictPlan.config(28)&&StrictPlan.config(28)!=StrictPlan.config(56),"rotate order");
    }
}
