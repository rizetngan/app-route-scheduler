package com.rizetngan.morninglaunch;
import java.time.*;
import java.util.*;
public class PlannerTest {
    static void require(boolean c){if(!c)throw new AssertionError();}
    public static void main(String[] args){
        LocalDate start=LocalDate.of(2026,12,19);
        for(Planner.Window w:Planner.Window.values()){
            int last=-1;Random rng=new Random(9013);Set<Integer> seen=new HashSet<>();
            for(int i=0;i<36600;i++){
                LocalDate d=start.plusDays(i);
                ZonedDateTime t=Planner.choose(w,d.atStartOfDay(Planner.ZONE),d,last,rng);
                require(t.toLocalDate().equals(d)&&w.includes(t)&&Planner.minute(t)!=last);
                seen.add(last=Planner.minute(t));
                require(Planner.allowTodayLaunch(w,t,t));
                require(!Planner.allowTodayLaunch(w,t.minusSeconds(1),t));
                require(!Planner.allowTodayLaunch(w,d.atStartOfDay(Planner.ZONE).plusMinutes(w.end),t));
                require(!Planner.allowTodayLaunch(w,t.plusDays(1),t));
            }
            require(seen.size()==w.end-w.first);
            ZonedDateTime close=start.atStartOfDay(Planner.ZONE).plusMinutes(w.end-2).plusSeconds(30);
            require(Planner.minute(Planner.choose(w,close,start,-1,rng))==w.end-1);
            require(Planner.choose(w,close,start,w.end-1,rng).toLocalDate().equals(start.plusDays(1)));
            System.out.println("PASS "+w+" 36,600 dates; "+seen.size()+" allowed slots; no adjacent repeat; exclusive end");
        }
    }
}
