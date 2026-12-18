package com.rizetngan.morninglaunch;
import java.time.*;
import java.util.Random;

final class Planner {
    static final ZoneId ZONE=ZoneId.of("Asia/Shanghai");
    enum Window {
        AM(8*60+30,9*60+50), PM(18*60+30,19*60);
        final int first, end;
        Window(int first,int end){this.first=first;this.end=end;}
        boolean includes(ZonedDateTime t) {
            int m=minute(t.withZoneSameInstant(ZONE));
            return m>=first&&m<end;
        }
    }
    static int minute(ZonedDateTime dt){return dt.getHour()*60+dt.getMinute();}
    static ZonedDateTime choose(Window w,ZonedDateTime now, LocalDate earliestDate,int previousMinute,Random rng){
        ZonedDateTime after=now.withZoneSameInstant(ZONE).plusSeconds(2);
        LocalDate first=after.toLocalDate().isAfter(earliestDate)?after.toLocalDate():earliestDate;
        for(LocalDate d=first;;d=d.plusDays(1)){
            int[] options=new int[w.end-w.first];int count=0;
            for(int m=w.first;m<w.end;m++){
                ZonedDateTime candidate=d.atTime(m/60,m%60).atZone(ZONE);
                if(m!=previousMinute&&!candidate.isBefore(after)) options[count++]=m;
            }
            if(count>0){int m=options[rng.nextInt(count)];return d.atTime(m/60,m%60).atZone(ZONE);}
        }
    }
    static boolean allowTodayLaunch(Window w,ZonedDateTime now,ZonedDateTime planned){
        now=now.withZoneSameInstant(ZONE); planned=planned.withZoneSameInstant(ZONE);
        return now.toLocalDate().equals(planned.toLocalDate())&&!now.toInstant().isBefore(planned.toInstant())&&w.includes(now)&&w.includes(planned);
    }
}
