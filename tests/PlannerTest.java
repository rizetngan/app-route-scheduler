package com.rizetngan.morninglaunch;
import java.time.*;
import java.util.*;
public class PlannerTest {
    static void require(boolean c){if(!c)throw new AssertionError();}
    static void reject(Runnable r){try{r.run();throw new AssertionError("Expected rejection");}catch(IllegalArgumentException ok){}}
    public static void main(String[] args){
        LocalDate start=LocalDate.of(2026,12,19);
        for(Planner.Window w:Planner.Window.values()){
            Planner.Spec spec=w.defaults();
            int last=-1;Random rng=new Random(9013);Set<Integer> seen=new HashSet<>();
            for(int i=0;i<36600;i++){
                LocalDate d=start.plusDays(i);
                ZonedDateTime t=Planner.choose(spec,d.atStartOfDay(Planner.ZONE),d,last,rng);
                require(t.toLocalDate().equals(d)&&spec.includes(t)&&Planner.minute(t)!=last);
                seen.add(last=Planner.minute(t));
                require(Planner.allowTodayLaunch(spec,t,t));
                require(!Planner.allowTodayLaunch(spec,t.minusSeconds(1),t));
                require(!Planner.allowTodayLaunch(spec,d.atStartOfDay(Planner.ZONE).plusMinutes(spec.end),t));
                require(!Planner.allowTodayLaunch(spec,t.plusDays(1),t));
            }
            require(seen.size()==(w==Planner.Window.AM?20:30));
            ZonedDateTime close=start.atStartOfDay(Planner.ZONE).plusMinutes(spec.end-2).plusSeconds(30);
            require(Planner.minute(Planner.choose(spec,close,start,-1,rng))==spec.end-1);
            require(Planner.choose(spec,close,start,spec.end-1,rng).toLocalDate().equals(start.plusDays(1)));
            System.out.println("PASS "+w+" 36,600 dates; "+seen.size()+" slots; no adjacent repeat; exclusive end");
        }
        Planner.Spec fixed=new Planner.Spec(623,625,false), varied=new Planner.Spec(780,783,true);
        Random rng=new Random(37);
        for(int j=0;j<90;j++){
            LocalDate d=start.plusDays(j);
            ZonedDateTime t=Planner.choose(fixed,d.atStartOfDay(Planner.ZONE),d,623,rng);
            require(Planner.minute(t)==623&&Planner.allowTodayLaunch(fixed,t,t)&&!Planner.allowTodayLaunch(fixed,t.plusMinutes(1),t));
            ZonedDateTime a=Planner.choose(varied,d.atStartOfDay(Planner.ZONE),d,780,rng);
            require(varied.includes(a)&&Planner.minute(a)!=780);
        }
        require(varied.overlaps(new Planner.Spec(782,783,false)));
        require(!varied.overlaps(new Planner.Spec(783,784,false)));
        reject(()->new Planner.Spec(480,481,true));
        reject(()->new Planner.Spec(1430,30,true));
        System.out.println("PASS fixed mode, custom random ranges, exclusive bounds, overlap and invalid ranges");
    }
}
