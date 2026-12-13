package dev.mobfgsr.mobile;
final class FrameControl {
    static final class Clock {
        long deadline=0,lastEven=0;
        void reset(){deadline=0;lastEven=0;}
        boolean dueEven(long now,long period,long slack){
            if(lastEven!=0&&now-lastEven<period*3/4)return false;
            if(!due(now,period,slack))return false;
            lastEven=now;return true;
        }
        boolean due(long now,long period,long slack){
            if(period<=0)throw new IllegalArgumentException("period");
            if(deadline==0)deadline=now;
            if(now+slack<deadline)return false;
            deadline+=period;
            // Keep phase rather than re-anchoring on every late render. Bound debt to one slot.
            if(deadline<now-period)deadline+=((now-period-deadline+period-1)/period)*period;
            return true;
        }
    }
    static final class Policy {
        int over,under;long lastSwitch;
        void reset(){over=under=0;}
        void switched(long now){lastSwitch=now;reset();}
        int choose(int tier,int max,long now,double load,int thermal,boolean stress,boolean valid){
            if(!valid||!Double.isFinite(load))return tier;
            boolean hot=thermal>=3;
            if(hot||load>.92){over++;under=0;}
            else if(load<.68&&thermal<2){under++;over=0;}
            else reset();
            if(now-lastSwitch<2500000000L)return tier;
            int need=hot?3:stress?12:8;
            if(tier<max&&over>=need){switched(now);return tier+1;}
            if(tier>0&&under>=80){switched(now);return tier-1;}
            return tier;
        }
    }
}
