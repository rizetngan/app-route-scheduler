package com.rizetngan.morninglaunch;
import android.app.*;
import android.content.*;
import android.os.*;
public final class FireActivity extends Activity {
    boolean done=false;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if(state!=null || !fresh()){finish();return;}
        KeyguardManager k=getSystemService(KeyguardManager.class);
        if(k.isKeyguardLocked()&&k.isDeviceSecure()){
            Alarms.report(this,"设备已加密锁屏，未打开应用"); finish(); return;
        }
        setShowWhenLocked(true);
        setTurnScreenOn(true);
        PowerManager p=getSystemService(PowerManager.class);
        android.util.Log.i(Alarms.TAG,"fired interactive="+p.isInteractive()+" keyguard="+k.isKeyguardLocked());
        if(k.isKeyguardLocked()){
            k.requestDismissKeyguard(this,new KeyguardManager.KeyguardDismissCallback(){
                @Override public void onDismissSucceeded(){launchTarget();}
                @Override public void onDismissError(){failure();}
                @Override public void onDismissCancelled(){failure();}
            });
            new Handler(Looper.getMainLooper()).postDelayed(()->{if(!done)failure();},4500);
        } else launchTarget();
    }
    private boolean fresh(){
        long now=System.currentTimeMillis(), expiry=getIntent().getLongExtra("expires",0);
        if(now>=expiry||expiry-now>18000)return false;
        Planner.Window window=Alarms.window(getIntent().getAction());
        if(window!=null){
            java.time.ZonedDateTime t=Alarms.zoned(now);
            return Alarms.prefs(this).getBoolean("enabled",false)
                && Alarms.spec(this,window).includes(t)
                && t.toLocalDate().toString().equals(Alarms.prefs(this).getString(Alarms.key("handled",window),""));
        }
        return Alarms.TEST.equals(getIntent().getAction());
    }
    private void launchTarget(){
        if(done)return;
        if(!fresh()){done=true;Alarms.report(this,"已超过启动时限，未打开应用");finish();return;}
        done=true;
        String a=getIntent().getAction();
        boolean test=Alarms.TEST.equals(a);
        Planner.Window window=test
            ? (Alarms.prefs(this).getBoolean("test_evening",false)?Planner.Window.PM:Planner.Window.AM)
            : Alarms.window(a);
        String target=Destinations.pkg(this,window);
        java.util.List<String> path=Destinations.path(this,window);
        Intent app=getPackageManager().getLaunchIntentForPackage(target);
        try{
            if(app==null)throw new IllegalStateException("missing app");
            startActivity(app.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            PageNavigation n=PageNavigation.live;
            if(path.isEmpty())Alarms.report(this,"已发出启动请求："+Destinations.app(this,window));
            else if(n==null)Alarms.report(this,"已发出启动请求；页面导航未获授权");
            else n.startRoute(target,path,test);
        }catch(RuntimeException e){Alarms.report(this,"无法打开应用："+e.getClass().getSimpleName());}
        finish();
    }
    private void failure(){
        if(done)return;done=true;Alarms.report(this,"系统未解除滑动锁屏，未打开应用");finish();
    }
}
