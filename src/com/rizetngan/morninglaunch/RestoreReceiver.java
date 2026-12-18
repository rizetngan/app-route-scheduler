package com.rizetngan.morninglaunch;
import android.content.*;
import android.util.Log;
public final class RestoreReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent i) {
        try{Alarms.restore(c);}catch(RuntimeException e){Log.w(Alarms.TAG,"Could not restore schedule",e);}
    }
}
