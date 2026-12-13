package dev.mobfgsr.mobile;
final class FramePipeline {
    static String stopReason(boolean cancel,int thermal,boolean strict,boolean bench,String before,String after){
        if(cancel)return "cancel button";if(thermal>=3)return "thermal status "+thermal;
        if(strict)return "calibration requested";if(bench)return "benchmark requested";
        if(!before.equals(after))return "render controls changed ["+before+" -> "+after+"]";return null;
    }
    // 2 pending slots plus one currently displayed; never reuse the held image.
    static final class Slots {
        final int[] fifo=new int[3];int head=0,count=0,held=-1;
        void reset(){head=count=0;held=-1;}
        int free(){for(int i=0;i<3;i++){if(i==held)continue;boolean used=false;for(int j=0;j<count;j++)if(fifo[(head+j)%3]==i)used=true;if(!used)return i;}return -1;}
        int peek(){return count==0?-1:fifo[head];}
        void push(int id){if(id<0||id>2||count>=2||id==held)throw new IllegalStateException("queue push");for(int j=0;j<count;j++)if(fifo[(head+j)%3]==id)throw new IllegalStateException("duplicate slot");fifo[(head+count)%3]=id;count++;}
        int pop(){if(count==0)return -1;held=fifo[head];head=(head+1)%3;count--;return held;}
    }
    static final class PresentClock {
        long next=0;
        void reset(){next=0;}
        // A delayed callback may miss slots, but cannot issue a burst of presentations.
        int due(long now,long period,long slack){
            if(period<=0)throw new IllegalArgumentException("period");
            if(next==0)next=now;
            if(now+slack<next)return 0;
            long slots=1+Math.max(0,(now+slack-next)/period);
            next+=slots*period;
            return (int)Math.min(slots,Integer.MAX_VALUE);
        }
    }
    static double percentile(double[] a,int n,double q){if(n<=0)return 0;double[] b=java.util.Arrays.copyOf(a,n);java.util.Arrays.sort(b);return b[Math.max(0,(int)Math.ceil(n*q)-1)];}
    static final class Stats {
        final double[] interval,age;final TimedSamples recentInterval,recentAge;
        Stats(){this(0);}
        Stats(long window){int capacity=window==0?32768:1024;interval=new double[capacity];age=new double[capacity];recentInterval=new TimedSamples(capacity,window);recentAge=new TimedSamples(capacity,window);}
        double pInterval(double q){return recentInterval.percentile(System.nanoTime(),q);}
        double pAge(double q){return recentAge.percentile(System.nanoTime(),q);}
        int generated,real,shown,repeat,missed,late,shortCount,intervalN,intervalPos,ageN,agePos;long last;
        void reset(){generated=real=shown=repeat=missed=late=shortCount=intervalN=intervalPos=ageN=agePos=0;last=0;recentInterval.reset();recentAge.reset();}
        void produce(boolean r){generated++;if(r)real++;}
        void present(long n,long period,long enqueued){present(n,period,enqueued,period,period);}
        void present(long n,long period,long enqueued,long min,long max){
            shown++;if(last!=0&&n>last){double ms=(n-last)/1e6;recentInterval.add(n,ms);interval[intervalPos++%interval.length]=ms;intervalN=Math.min(interval.length,intervalN+1);if(n-last>max*1.5)late++;if(n-last<min*.75)shortCount++;}
            last=n;if(enqueued>0){recentAge.add(n,Math.max(0,(n-enqueued)/1e6));age[agePos++%age.length]=Math.max(0,(n-enqueued)/1e6);ageN=Math.min(age.length,ageN+1);}
        }
        String report(double seconds,boolean queue){
            return String.format(java.util.Locale.US,"new %.1f/s | real %.1f/s | submitted %.1f/s | submit P50/P99 %.2f/%.2f ms | late %d | short %d | repeats %s | missed slots %s | age P50/P99 %s",
                generated/seconds,real/seconds,shown/seconds,pInterval(.5),pInterval(.99),late,shortCount,queue?Integer.toString(repeat):"n/a",queue?Integer.toString(missed):"n/a",queue?String.format(java.util.Locale.US,"%.2f/%.2f ms",pAge(.5),pAge(.99)):"n/a");
        }
    }
}
