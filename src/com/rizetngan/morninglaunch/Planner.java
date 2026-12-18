package com.rizetngan.morninglaunch;
import java.time.*;
import java.util.*;

final class Planner {
    static final ZoneId ZONE=ZoneId.of("Asia/Shanghai");
    enum Window {
        AM(8*60+30,8*60+50,"早上"), PM(18*60+30,19*60,"傍晚");
        final int first,end;
        final String label;
        Window(int first,int end,String label){this.first=first;this.end=end;this.label=label;}
        Spec defaults(){return new Spec(first,end,true);}
    }
    static final class Spec {
        final int first,end;
        final boolean random;
        Spec(int first,int end,boolean random){
            if(first<0||first>=1440||end<=first||end>1440||(random&&end-first<2))
                throw new IllegalArgumentException("随机时段至少需要两分钟，且不能跨天。");
            this.first=first;this.end=end;this.random=random;
        }
        int cutoff(){return random?end:first+1;}
        boolean includes(ZonedDateTime t){
            int m=minute(t.withZoneSameInstant(ZONE));
            return m>=first&&m<cutoff();
        }
        boolean overlaps(Spec other){return first<other.cutoff()&&other.first<cutoff();}
        boolean sameSelection(Spec other){
            return random==other.random&&first==other.first&&(!random||end==other.end);
        }
        String description(){return random?"随机 "+clock(first)+"–"+clock(end):"固定 "+clock(first);}
    }
    static String clock(int m){return String.format(Locale.CHINA,"%02d:%02d",m/60,m%60);}
    static int minute(ZonedDateTime dt){return dt.getHour()*60+dt.getMinute();}
    static ZonedDateTime choose(Spec spec,ZonedDateTime now,LocalDate earliestDate,int previousMinute,Random rng){
        ZonedDateTime after=now.withZoneSameInstant(ZONE).plusSeconds(2);
        LocalDate first=after.toLocalDate().isAfter(earliestDate)?after.toLocalDate():earliestDate;
        for(LocalDate d=first;;d=d.plusDays(1)){
            int[] options=new int[spec.cutoff()-spec.first];int count=0;
            for(int m=spec.first;m<spec.cutoff();m++){
                ZonedDateTime candidate=d.atTime(m/60,m%60).atZone(ZONE);
                if((!spec.random||m!=previousMinute)&&!candidate.isBefore(after))options[count++]=m;
            }
            if(count>0){int m=options[rng.nextInt(count)];return d.atTime(m/60,m%60).atZone(ZONE);}
        }
    }
    static boolean allowTodayLaunch(Spec spec,ZonedDateTime now,ZonedDateTime planned){
        now=now.withZoneSameInstant(ZONE);planned=planned.withZoneSameInstant(ZONE);
        return now.toLocalDate().equals(planned.toLocalDate())&&!now.toInstant().isBefore(planned.toInstant())&&spec.includes(now)&&spec.includes(planned);
    }
}
