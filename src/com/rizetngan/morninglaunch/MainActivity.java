package com.rizetngan.morninglaunch;
import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.*;
import android.graphics.Typeface;
import static com.rizetngan.morninglaunch.Planner.Window;

public final class MainActivity extends Activity {
    LinearLayout panel;
    @Override public void onCreate(Bundle state){super.onCreate(state);}
    @Override public void onResume(){super.onResume();render();}
    int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    void label(String s,int size){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setPadding(0,dp(4),0,dp(9));if(size>=23)v.setTypeface(null,Typeface.BOLD);panel.addView(v);}
    Button makeButton(String s){Button b=new Button(this);b.setAllCaps(false);b.setText(s);return b;}
    void button(String label,Runnable run){
        Button v=makeButton(label); v.setOnClickListener(w->{try{run.run();}
            catch(RuntimeException e){Toast.makeText(this,"未能完成："+e.getClass().getSimpleName(),Toast.LENGTH_LONG).show();}render();});
        panel.addView(v);
    }
    void render(){
        ScrollView scroll=new ScrollView(this);
        panel=new LinearLayout(this);panel.setOrientation(1);panel.setPadding(dp(25),dp(28),dp(25),dp(23));scroll.addView(panel);setContentView(scroll);
        SharedPreferences p=Alarms.prefs(this);
        boolean granted=Alarms.allowed(this)&&Settings.canDrawOverlays(this);
        boolean active=granted&&p.getBoolean("enabled",false);
        label("晨间定时",28);
        label("北京时间 · 每条任务最多运行一次 · 只打开钉钉",16);
        label(active?"每日定时已开启":"每日定时未开启",18);
        for(Window w:Window.values()){
            Planner.Spec rule=Alarms.spec(this,w);
            label(w.label+" · "+rule.description()+(active?" · 下次 "+Alarms.show(p.getLong(Alarms.key("due",w),0)):""),18);
            Button edit=makeButton("编辑"+w.label+"定时");edit.setOnClickListener(v->editRule(w));panel.addView(edit);
        }
        if(granted){
            button("45 秒后测试打开钉钉",()->Alarms.test(this));
            if(!active)button("启用每日定时",()->Alarms.enable(this));
        } else if(!Alarms.allowed(this)){
            label("需要「闹钟和提醒」权限。",17);
            button("打开闹钟权限设置",()->startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName()))));
        } else {
            label("需要「在其他应用上层显示」权限来后台打开界面；本工具不显示悬浮窗。",17);
            button("打开上层显示权限设置",()->startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName()))));
        }
        button("关闭定时和测试",()->Alarms.disable(this));
        label(p.getString("result","尚未测试"),15);
        label("随机时段不含结束时刻；错过不补开。息屏时长沿用系统设置，不代替密码解锁。",14);
    }
    void editRule(Window w){
        Planner.Spec old=Alarms.spec(this,w);
        int[] picked={old.first,old.end};
        LinearLayout form=new LinearLayout(this);form.setOrientation(1);form.setPadding(dp(22),0,dp(22),dp(8));
        RadioGroup modes=new RadioGroup(this);modes.setOrientation(RadioGroup.VERTICAL);
        RadioButton fixed=new RadioButton(this);fixed.setId(android.view.View.generateViewId());fixed.setText("固定时间");
        RadioButton random=new RadioButton(this);random.setId(android.view.View.generateViewId());random.setText("随机时段");
        modes.addView(fixed);modes.addView(random);form.addView(modes);
        Button begin=makeButton(""),end=makeButton("");form.addView(begin);form.addView(end);
        TextView hint=new TextView(this);form.addView(hint);
        Runnable refresh=()->{
            boolean r=modes.getCheckedRadioButtonId()==random.getId();
            begin.setText((r?"开始 ":"执行 ")+Planner.clock(picked[0]));
            end.setText("截止 "+Planner.clock(picked[1]));
            end.setVisibility(r?android.view.View.VISIBLE:android.view.View.GONE);
            hint.setText(r?"开始时间可抽中，截止时间不抽中。相邻两天不重复。":"每天到这个时间打开一次。");
        };
        modes.setOnCheckedChangeListener((g,id)->refresh.run());modes.check(old.random?random.getId():fixed.getId());
        begin.setOnClickListener(v->pick(picked,0,refresh));
        end.setOnClickListener(v->pick(picked,1,refresh));
        AlertDialog editor=new AlertDialog.Builder(this).setTitle("编辑"+w.label+"定时").setView(form)
            .setNegativeButton("取消",null).setPositiveButton("保存",null).create();
        editor.show();
        editor.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            boolean r=modes.getCheckedRadioButtonId()==random.getId(); int until=picked[1];
            if(!r)until=Math.min(1440,Math.max(picked[0]+2,until));
            try{
                Alarms.edit(this,w,new Planner.Spec(picked[0],until,r));
                editor.dismiss();render();
            } catch(IllegalArgumentException e){hint.setText(e.getMessage());}
              catch(RuntimeException e){hint.setText("系统没有接受定时，请检查闹钟权限。");}
        });
    }
    void pick(int[] value,int index,Runnable refresh){
        int safe=Math.min(1439,value[index]);
        new TimePickerDialog(this,(view,hour,minute)->{value[index]=hour*60+minute;refresh.run();},safe/60,safe%60,true).show();
    }
}
