package com.rizetngan.morninglaunch;
import android.content.*;
import android.os.PowerManager;
import android.util.Log;
public final class FireReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent i) {
        Log.i(Alarms.TAG,"alarm received "+i.getAction()+" interactive="+c.getSystemService(PowerManager.class).isInteractive());
        if(!Alarms.consume(c,i.getAction()))return;
        if(!android.provider.Settings.canDrawOverlays(c)){Alarms.report(c,"未授予后台打开界面的权限，未启动应用");return;}
        try{c.startActivity(new Intent(c,FireActivity.class).setAction(i.getAction()).putExtra("expires", System.currentTimeMillis()+15000L).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP));}
        catch(RuntimeException e){Alarms.report(c,"系统拦截了后台启动");}
    }
}
