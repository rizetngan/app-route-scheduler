package com.rizetngan.morninglaunch;
import android.app.*;
import android.content.*;
import android.content.pm.ResolveInfo;
import java.util.*;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.*;
import android.graphics.Typeface;
import static com.rizetngan.morninglaunch.Planner.Window;

public final class MainActivity extends Activity {
    LinearLayout panel;
    private TextView updateStatus;
    private Button checkUpdateButton, getUpdateButton;
    private boolean updateChecking;
    private String installedVersion = "";
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        try{installedVersion=getPackageManager().getPackageInfo(getPackageName(),0).versionName;}
        catch(android.content.pm.PackageManager.NameNotFoundException ignored){}
    }
    @Override public void onResume(){super.onResume();render();checkUpdates(false);}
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
        label(getString(getResources().getIdentifier("app_name","string",getPackageName())),28);
        label("北京时间 · 每条任务最多运行一次",16);
        label(active?"每日定时已开启":"每日定时未开启",18);
        for(Window w:Window.values()){
            Planner.Spec rule=Alarms.spec(this,w);
            label(w.label+" · "+rule.description()+(active?" · 下次 "+Alarms.show(p.getLong(Alarms.key("due",w),0)):""),18);
            List<String> path=Destinations.path(this,w);
            label(Destinations.app(this,w)+(path.isEmpty()?" · 只打开应用":" → "+android.text.TextUtils.join(" → ",path)),16);
            Button destinations=makeButton("设置"+w.label+"应用和页面");
            destinations.setOnClickListener(v->destinationMenu(w));panel.addView(destinations);
            Button edit=makeButton("编辑"+w.label+"定时");edit.setOnClickListener(v->editRule(w));panel.addView(edit);
        }
        if(granted){
            Button tryRun=makeButton("选择任务试跑（45 秒后）");panel.addView(tryRun);
            tryRun.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("选择要试跑的任务")
                .setItems(new String[]{"早上","傍晚"},(d,i)->{Alarms.test(this,Window.values()[i]);render();}).show());
            if(!active)button("启用每日定时",()->Alarms.enable(this));
        } else if(!Alarms.allowed(this)){
            label("需要「闹钟和提醒」权限。",17);
            button("打开闹钟权限设置",()->startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName()))));
        } else {
            label("需要「在其他应用上层显示」权限来后台打开界面；本工具不显示悬浮窗。",17);
            button("打开上层显示权限设置",()->startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName()))));
        }
        button("关闭定时和测试",()->{Alarms.disable(this);if(PageNavigation.live!=null)PageNavigation.live.stop();});
        label(p.getString("result","尚未测试"),15);
        label("随机时段不含结束时刻；错过不补开。息屏时长沿用系统设置，不代替密码解锁。",14);
        appendUpdates();
    }
    private SharedPreferences updatePrefs(){return getSharedPreferences("release_check", MODE_PRIVATE);}
    private void appendUpdates(){
        label("应用版本 · "+installedVersion,16);
        updateStatus=new TextView(this);
        updateStatus.setTextSize(14);
        updateStatus.setAccessibilityLiveRegion(android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE);
        panel.addView(updateStatus);
        checkUpdateButton=makeButton("检查更新");
        checkUpdateButton.setOnClickListener(v->checkUpdates(true));
        panel.addView(checkUpdateButton);
        getUpdateButton=makeButton("");
        getUpdateButton.setOnClickListener(v->openUpdate());
        panel.addView(getUpdateButton);
        drawUpdateStatus();
    }
    private void drawUpdateStatus(){
        if(updateStatus==null||isDestroyed())return;
        SharedPreferences prefs=updatePrefs();
        boolean checked=prefs.getLong("last",0)>0,ok=prefs.getBoolean("ok",false);
        String version=prefs.getString("version","");
        boolean available=ok&&AppUpdates.apkUrl(version,installedVersion)!=null;
        updateStatus.setText(updateChecking?"正在检查…":available?"有新版可下载":checked?(ok?"已是最新版":"未能检查更新，可稍后重试"):"打开应用时会检查 GitHub 上的正式版本。");
        checkUpdateButton.setEnabled(!updateChecking);
        getUpdateButton.setText(available?"下载 v"+version:"");
        getUpdateButton.setVisibility(available&&!updateChecking?android.view.View.VISIBLE:android.view.View.GONE);
    }
    private void checkUpdates(boolean force){
        if(updateChecking||isDestroyed())return;
        SharedPreferences prefs=updatePrefs();
        if(!force&&!AppUpdates.shouldCheck(System.currentTimeMillis(),prefs.getLong("last",0),prefs.getBoolean("ok",false)))return;
        updateChecking=true;
        drawUpdateStatus();
        new Thread(()->{
            String version="";
            boolean ok=false;
            try{version=AppUpdates.check(installedVersion);ok=true;}catch(Exception ignored){}
            prefs.edit().putLong("last",System.currentTimeMillis()).putBoolean("ok",ok).putString("version",version).apply();
            runOnUiThread(()->{updateChecking=false;drawUpdateStatus();});
        },"release-check").start();
    }
    private void openUpdate(){
        String url=AppUpdates.apkUrl(updatePrefs().getString("version",""),installedVersion);
        if(url==null)return;
        try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE));}
        catch(ActivityNotFoundException e){
            Toast.makeText(this,"未找到浏览器。请从应用的 GitHub Releases 下载。",Toast.LENGTH_LONG).show();
        }
    }
    void destinationMenu(Window w){
        new AlertDialog.Builder(this).setTitle(w.label+" · "+Destinations.app(this,w))
            .setItems(new String[]{"选择应用","设置页面路径","打开无障碍设置"},(d,i)->{
                if(i==0)appPicker(w);if(i==1)pathDialog(w,Destinations.pkg(this,w),Destinations.path(this,w));
                if(i==2)startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            }).show();
    }
    void appPicker(Window w){
        Intent i=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        Map<String,String> found=new LinkedHashMap<>();
        for(ResolveInfo r:getPackageManager().queryIntentActivities(i,0)){
            String name=r.activityInfo.packageName;
            if(!name.equals(getPackageName()))found.putIfAbsent(name,r.loadLabel(getPackageManager()).toString());
        }
        List<Map.Entry<String,String>> apps=new ArrayList<>(found.entrySet());
        java.text.Collator collator=java.text.Collator.getInstance(Locale.CHINA);
        apps.sort((a,b)->collator.compare(a.getValue(),b.getValue()));
        String[] labels=new String[apps.size()];
        for(int n=0;n<labels.length;n++)labels[n]=apps.get(n).getValue()+"\n"+apps.get(n).getKey();
        new AlertDialog.Builder(this).setTitle("选择要打开的应用").setNegativeButton("取消",null)
            .setItems(labels,(d,n)->{String pick=apps.get(n).getKey();
                if(pick.equals(Destinations.pkg(this,w)))return;
                if(Destinations.path(this,w).isEmpty()){Destinations.setPkg(this,w,pick);render();}
                else new AlertDialog.Builder(this).setTitle("换应用会清空旧路径")
                    .setNegativeButton("取消",null).setPositiveButton("更换",(dd,nn)->{Destinations.setPkg(this,w,pick);render();}).show();
            }).show();
    }
    void pathDialog(Window w,String pkg,List<String> draft){
        String path=draft.isEmpty()?"留空只打开应用。":android.text.TextUtils.join(" → ",draft);
        String[] actions={"添加一个页面入口","删除最后一步","清空路径"};
        new AlertDialog.Builder(this).setTitle("设置页面路径")
            .setMessage(path+"\n最多 6 步；只匹配同名的导航按钮。")
            .setNeutralButton("编辑",(d,i)->new AlertDialog.Builder(this).setTitle("编辑路径").setItems(actions,(x,k)->{
                if(k==0){
                    if(draft.size()>=6){Toast.makeText(this,"最多 6 步",Toast.LENGTH_SHORT).show();pathDialog(w,pkg,draft);return;}
                    new AlertDialog.Builder(this).setTitle("添加页面入口").setItems(Destinations.CHOICES,(v,j)->{draft.add(Destinations.CHOICES[j]);pathDialog(w,pkg,draft);})
                        .setNegativeButton("返回",(v,j)->pathDialog(w,pkg,draft)).show();
                } else {
                    if(k==1&&!draft.isEmpty())draft.remove(draft.size()-1);
                    if(k==2)draft.clear();
                    pathDialog(w,pkg,draft);
                }
            }).show())
            .setNegativeButton("取消",null).setPositiveButton("保存",(d,n)->{
                if(!Destinations.save(this,w,pkg,draft)){Toast.makeText(this,"未保存，请重试",Toast.LENGTH_LONG).show();return;}
                render();
                if(!draft.isEmpty()&&PageNavigation.live==null)new AlertDialog.Builder(this).setTitle("路径已保存，页面导航未授权")
                    .setMessage("只打开应用无需无障碍；要点击页面入口需开启「应用定时导航 · 页面导航」。")
                    .setNegativeButton("稍后",null).setPositiveButton("打开无障碍设置",(x,y)->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))).show();
            }).show();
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
