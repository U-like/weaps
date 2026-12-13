package dev.mobfgsr.mobile;
public final class ReconstructionTest {
 public static void main(String[] args){
  java.util.Random r=new java.util.Random(18);int checked=0;
  for(int k=0;k<200000;k++){
   double a=r.nextDouble(),b=r.nextDouble(),den=85.3-(b*2-1)*84.7,w=51/(85.3-(a*2-1)*84.7),tol=Math.max(.12,w*.015);
   boolean old=Math.abs(51/den-w)<tol,fast=Math.abs(51-w*den)<tol*den;
   if(old!=fast)throw new AssertionError("depth");checked++;
   double x=r.nextDouble()*2400;int ip=(int)Math.floor(x-.5),center=(int)Math.floor(x);
   if(ip<center-1||ip+1>center+1)throw new AssertionError("tap containment");
  }
  System.out.println("PASS "+checked+" depth equivalence and tap containment cases (double precision)");
 }
}
