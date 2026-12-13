package dev.mobfgsr.mobile;
public final class AutoSuiteTest {
 static void ok(boolean b,String s){if(!b)throw new AssertionError(s);System.out.println("PASS "+s);}
 public static void main(String[] args){
  AutoSuite a=new AutoSuite();ok(!a.shared()&&!a.load(),"private first");
  ok(a.advance()&&a.shared(),"shared second");ok(a.advance()&&a.load(),"load third");ok(!a.advance(),"complete once");
  ok(AutoSuite.progress(0,0)==0&&AutoSuite.progress(3,0)==1000,"progress endpoints");
  ok(AutoSuite.progress(0,180)==AutoSuite.progress(1,0),"stage boundary");
  ok(!AutoSuite.cool(19,0,350,350)&&AutoSuite.cool(20,0,359,350),"cooling gate");
  ok(!AutoSuite.cool(90,0,380,350),"temperature mismatch");
  ok(AutoSuite.unsafe(3,350)&&AutoSuite.unsafe(0,430)&&!AutoSuite.unsafe(0,390),"thermal guard");
 }
}
