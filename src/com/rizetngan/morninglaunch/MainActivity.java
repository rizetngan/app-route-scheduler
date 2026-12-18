package com.rizetngan.morninglaunch;
import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.*;
import android.graphics.Typeface;

public final class MainActivity extends Activity {
    LinearLayout panel;
    @Override public void onCreate(Bundle state){super.onCreate(state);}
    @Override public void onResume(){super.onResume();render();}
    int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    void label(String s,int size){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setPadding(0,dp(4),0,dp(12));if(size>=23)v.setTypeface(null,Typeface.BOLD);panel.addView(v);}
    void button(String label,Runnable run){Button v=new Button(this);v.setAllCaps(false);v.setText(label);v.setOnClickListener(w->{try{run.run();}catch(RuntimeException e){Toast.makeText(this,"未能完成："+e.getClass().getSimpleName(),Toast.LENGTH_LONG).show();}render();});panel.addView(v);}
    void render(){
        ScrollView scroll=new ScrollView(this);panel=new LinearLayout(this);panel.setOrientation(1);panel.setPadding(dp(25),dp(35),dp(25),dp(30));scroll.addView(panel);setContentView(scroll);
        SharedPreferences p=Alarms.prefs(this);
        label("晨间定时",28);
        label("北京时间每天两次：08:30 至 09:50 前、18:30 至 19:00 前。各随机一次，同一时段相邻两天不重复。错过不补跑。",17);
        if(Alarms.allowed(this)&&Settings.canDrawOverlays(this)){
            if(p.getBoolean("enabled",false)){
                label("每日定时已开启",18);
                label("早上 · "+Alarms.show(p.getLong(Alarms.key("due",Planner.Window.AM),0)),17);
                label("傍晚 · "+Alarms.show(p.getLong(Alarms.key("due",Planner.Window.PM),0)),17);
            } else label("每日定时未开启",18);
            button("45 秒后测试打开钉钉",()->Alarms.test(this));
            button("启用每日定时",()->Alarms.enable(this));
        } else if (!Alarms.allowed(this)) {
            label("先允许本应用使用「闹钟和提醒」，才能在息屏时准时触发。",17);
            button("打开闹钟权限设置",()->startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName()))));
        } else {
            label("允许后台打开界面：系统设置中对「晨间定时」开启「在其他应用上层显示」。本应用不显示悬浮窗。",17);
            button("打开上层显示权限设置",()->startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName()))));
        }
        button("关闭定时和测试",()->Alarms.disable(this));
        label(p.getString("result","尚未测试"),16);
        label("只启动钉钉，不读屏、不点击、不联网。若启用了密码锁屏，工具不会尝试解锁。",14);
    }
}
