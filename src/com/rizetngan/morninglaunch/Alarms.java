package com.rizetngan.morninglaunch;
import android.app.*;
import android.content.*;
import android.util.Log;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Random;
import static com.rizetngan.morninglaunch.Planner.Window;

final class Alarms {
    static final String TARGET="com.alibaba.android.rimet", TAG="MorningLaunch";
    static final String PREFIX="com.rizetngan.morninglaunch.";
    static final String TEST=PREFIX+"TEST", LEGACY=PREFIX+"DAILY";
    static final int ONE_OFF=44;
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("morning",Context.MODE_PRIVATE);}
    static ZonedDateTime zoned(long ms){return Instant.ofEpochMilli(ms).atZone(Planner.ZONE);}
    static String show(long ms){return ms<=0?"未安排":zoned(ms).format(DateTimeFormatter.ofPattern("MM-dd HH:mm:ss"));}
    static AlarmManager manager(Context c){return c.getSystemService(AlarmManager.class);}
    static boolean allowed(Context c){return manager(c).canScheduleExactAlarms();}
    static String action(Window w){return PREFIX+"DAILY_"+w.name();}
    static String key(String key,Window w){return key+"_"+w.name();}
    static Planner.Spec spec(Context c,Window w){
        SharedPreferences p=prefs(c);
        return new Planner.Spec(p.getInt(key("start",w),w.first),p.getInt(key("end",w),w.end),p.getBoolean(key("random",w),true));
    }
    static void edit(Context c,Window w,Planner.Spec selected){
        Window other=w==Window.AM?Window.PM:Window.AM;
        if(selected.overlaps(spec(c,other)))throw new IllegalArgumentException("两条任务的时间不能重叠。");
        SharedPreferences p=prefs(c);
        Planner.Spec old=spec(c,w);
        SharedPreferences.Editor changes=p.edit().putInt(key("start",w),selected.first).putInt(key("end",w),selected.end).putBoolean(key("random",w),selected.random);
        if(!selected.sameSelection(old)){
            long oldDue=p.getLong(key("due",w),0);
            long now=System.currentTimeMillis();
            if(oldDue>0&&oldDue<=now&&zoned(oldDue).toLocalDate().equals(zoned(now).toLocalDate()))
                changes.putString(key("handled",w),zoned(now).toLocalDate().toString());
            changes.remove(key("due",w));cancel(c,action(w),code(w));
        }
        changes.commit();
        restore(c);
    }
    static int code(Window w){return 51+w.ordinal();}
    static Window window(String action){for(Window w:Window.values())if(action(w).equals(action))return w;return null;}

    static PendingIntent pending(Context c,String action,int code,int flags) {
        return PendingIntent.getBroadcast(c,code,new Intent(c,FireReceiver.class).setAction(action),PendingIntent.FLAG_IMMUTABLE|flags);
    }
    static void arm(Context c,String action,int code,long at){
        PendingIntent settings=PendingIntent.getActivity(c,46,new Intent(c,MainActivity.class),PendingIntent.FLAG_IMMUTABLE);
        manager(c).setAlarmClock(new AlarmManager.AlarmClockInfo(at,settings),pending(c,action,code,PendingIntent.FLAG_UPDATE_CURRENT));
        Log.i(TAG,"armed "+action+" "+show(at));
    }
    static void test(Context c,Window window){
        long at=System.currentTimeMillis()+45000;
        SharedPreferences p=prefs(c);
        p.edit().putBoolean("test_evening",window==Window.PM).putLong("test",at).putString("result","测试已预约："+show(at)).commit();
        try { arm(c,TEST,ONE_OFF,at); }
        catch(RuntimeException e){p.edit().remove("test").putString("result","定时未设置："+e.getClass().getSimpleName()).commit();throw e;}
    }
    static void enable(Context c){
        prefs(c).edit().putBoolean("enabled",true).commit();
        restore(c);
    }
    static void cancel(Context c,String action,int code){
        PendingIntent p=pending(c,action,code,PendingIntent.FLAG_NO_CREATE);
        if(p!=null){manager(c).cancel(p);p.cancel();}
    }
    static void disable(Context c){
        SharedPreferences.Editor e=prefs(c).edit().putBoolean("enabled",false).remove("daily").remove("test");
        for(Window w:Window.values()){e.remove(key("due",w));cancel(c,action(w),code(w));}
        e.commit();cancel(c,LEGACY,45);cancel(c,TEST,ONE_OFF);
    }
    static void restore(Context c){
        SharedPreferences p=prefs(c);
        if(!p.getBoolean("enabled",false)||!allowed(c)||!android.provider.Settings.canDrawOverlays(c))return;
        if(!p.getBoolean("migrated3",false)){
            cancel(c,LEGACY,45);
            SharedPreferences.Editor m=p.edit().putBoolean("migrated3",true).remove("daily");
            String handled=p.getString("handled","");
            if(!handled.isEmpty())m.putString(key("handled",Window.AM),handled);
            int last=p.getInt("lastMinute",-1);
            if(last>=30&&last<50)m.putInt(key("last",Window.AM),8*60+last);
            m.commit();
        }
        long now=System.currentTimeMillis();
        for(Window w:Window.values())restoreWindow(c,p,w,now);
    }
    static void restoreWindow(Context c,SharedPreferences p,Window w,long now){
        long existing=p.getLong(key("due",w),0);
        ZonedDateTime zNow=zoned(now);
        if(existing>now&&spec(c,w).includes(zoned(existing))&&!zoned(existing).toLocalDate().isBefore(zNow.toLocalDate())
            &&!zoned(existing).toLocalDate().isAfter(zNow.toLocalDate().plusDays(1))){
            arm(c,action(w),code(w),existing);return;
        }
        LocalDate earliest=zNow.toLocalDate();
        if(p.getString(key("handled",w),"").equals(earliest.toString())||
            (existing>0&&zoned(existing).toLocalDate().equals(earliest)&&existing<=now))earliest=earliest.plusDays(1);
        schedule(c,w,zNow,earliest,p.getInt(key("last",w),-1));
    }
    static void schedule(Context c,Window w,ZonedDateTime now,LocalDate earliest,int exclude){
        long at=Planner.choose(spec(c,w),now,earliest,exclude,new Random()).toInstant().toEpochMilli();
        arm(c,action(w),code(w),at);
        prefs(c).edit().putLong(key("due",w),at).commit();
    }
    static boolean consume(Context c,String action){
        SharedPreferences p=prefs(c);long now=System.currentTimeMillis();
        if(TEST.equals(action)){
            long at=p.getLong("test",0);
            if(at<=0||now<at-1000||now>at+120000)return false;
            p.edit().remove("test").commit();return true;
        }
        Window w=window(action);
        if(w==null||!p.getBoolean("enabled",false))return false;
        long at=p.getLong(key("due",w),0);
        if(at<=0||now<at)return false;
        ZonedDateTime planned=zoned(at),current=zoned(now);
        boolean valid=Planner.allowTodayLaunch(spec(c,w),current,planned)&&!p.getString(key("handled",w),"").equals(current.toLocalDate().toString());
        int m=Planner.minute(planned);
        p.edit().remove(key("due",w)).putString(key("handled",w),planned.toLocalDate().toString()).putInt(key("last",w),m).commit();
        try{schedule(c,w,current,planned.toLocalDate().plusDays(1),m);}
        catch(RuntimeException e){Log.w(TAG,"Could not schedule following day for "+w,e);}
        if(!valid)report(c,"已超出"+(w==Window.AM?"早间":"傍晚")+"时间段，未打开应用");
        return valid;
    }
    static void report(Context c,String msg){
        prefs(c).edit().putString("result",show(System.currentTimeMillis())+"："+msg).commit();
        Log.i(TAG,msg);
    }
}
