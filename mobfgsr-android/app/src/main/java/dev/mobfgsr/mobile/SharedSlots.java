package dev.mobfgsr.mobile;
final class SharedSlots {
    static final int FREE=0,WRITING=1,READY=2,HELD=3,RELEASE=4;
    final int[] state=new int[4],fifo=new int[4];int head,count,held=-1;
    int acquire(int history,int limit){
        if(count>=limit)return -1;
        for(int i=0;i<state.length;i++)if(i!=history&&state[i]==FREE){state[i]=WRITING;return i;}return -1;
    }
    void publish(int i){if(state[i]!=WRITING||count>=4)throw new IllegalStateException("publish");state[i]=READY;fifo[(head+count)%4]=i;count++;}
    int peek(){return count==0?-1:fifo[head];}
    int present(){if(count==0)throw new IllegalStateException("empty");int old=held;if(old>=0){if(state[old]!=HELD)throw new IllegalStateException("held");state[old]=RELEASE;}held=fifo[head];head=(head+1)%4;count--;state[held]=HELD;return old;}
    void reclaim(int i){if(state[i]!=RELEASE)throw new IllegalStateException("release");state[i]=FREE;}
}
