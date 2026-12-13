package dev.mobfgsr.mobile;
public final class SharedSlotsTest {
 static void ok(boolean b,String s){if(!b)throw new AssertionError(s);System.out.println("PASS "+s);}
 public static void main(String[] a){
  SharedSlots s=new SharedSlots();int x=s.acquire(-1,2);s.publish(x);int y=s.acquire(x,2);s.publish(y);
  ok(x==0&&y==1&&s.acquire(x,2)==-1,"bounded FIFO");
  ok(s.peek()==x&&s.present()==-1&&s.held==x,"first held");
  int z=s.acquire(x,2);s.publish(z);ok(z==2,"held and history protected");
  ok(s.present()==x&&s.state[x]==SharedSlots.RELEASE,"requires release fence");
  s.reclaim(x);ok(s.acquire(x,2)==3,"released history still pinned");
  s.publish(3);ok(s.present()==y&&s.held==z,"FIFO order");
  s.reclaim(y);ok(s.acquire(x,2)==1,"released nonhistory recycled");
 }
}
