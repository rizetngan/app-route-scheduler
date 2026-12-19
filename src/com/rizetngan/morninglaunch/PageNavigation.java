package com.rizetngan.morninglaunch;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.KeyguardManager;
import android.os.*;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.*;

public final class PageNavigation extends AccessibilityService {
    static PageNavigation live;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private int epoch,step,steady;
    private long deadline;
    private String pkg="", expectedWindow="", baseline="", last="", activityClass="";
    private boolean clicked, observed, test;
    private List<String> route=Collections.emptyList();
    @Override protected void onServiceConnected(){live=this;limit("");}
    @Override public void onInterrupt(){stop();}
    @Override public void onDestroy(){stop();if(live==this)live=null;super.onDestroy();}
    @Override public void onAccessibilityEvent(AccessibilityEvent e){
        if(!pkg.isEmpty()&&e.getEventType()==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED&&pkg.equals(Destinations.read(e.getPackageName()))){
            String name=Destinations.read(e.getClassName());
            if(!name.startsWith("android.")&&!name.isEmpty())activityClass=name;
        }
    }
    void stop(){epoch++;route=Collections.emptyList();limit("");pkg="";activityClass="";}
    private void limit(String target){
        AccessibilityServiceInfo s=getServiceInfo();if(s==null)return;
        s.packageNames=target.isEmpty()?new String[]{getPackageName()}:new String[]{target,getPackageName()};setServiceInfo(s);
    }
    void startRoute(String target,List<String> path,boolean oneOff){
        stop();if(path.isEmpty()||!Destinations.SAFE.containsAll(path))return;
        pkg=target;route=new ArrayList<>(path);last="";steady=0;step=0;test=oneOff;clicked=false;observed=false;
        deadline=SystemClock.uptimeMillis()+8500L;limit(pkg);
        next(epoch);
    }
    private void result(String status){Alarms.report(this,status);stop();}
    private void next(int token){handler.postDelayed(()->tick(token),250L);}
    private void tick(int token){
        if(token!=epoch||route.isEmpty())return;
        if(!test&&!Alarms.prefs(this).getBoolean("enabled",false)){result("已关闭定时，停止导航");return;}
        if(getSystemService(KeyguardManager.class).isKeyguardLocked()){result("锁屏未解除，停止导航");return;}
        String label=route.get(step);
        if(SystemClock.uptimeMillis()>=deadline){result(clicked?"无法确认页面已切换，停在当前页":"没有找到唯一可用的「"+label+"」入口");return;}
        AccessibilityNodeInfo root=getRootInActiveWindow();
        if(root==null||!pkg.equals(Destinations.read(root.getPackageName()))){
            if(observed&&root!=null){result("已离开指定应用，停止导航");return;}
            next(token);return;
        }
        observed=true;
        Page f=collect(root,label);
        if(f.blocked){result("发现验证或确认界面，停止导航");return;}
        if(f.truncated){result("页面结构无法完整识别，停止导航");return;}
        String signature=f.signature;
        if(signature.equals(last))steady++;else{last=signature;steady=0;}
        if(clicked){
            boolean changedWindow=!expectedWindow.equals(""+root.getWindowId())||(!activityClass.isEmpty()&&!expectedActivity.equals(activityClass));
            boolean marker=f.selected||f.heading;
            if(steady>=1&&(changedWindow||(!baseline.equals(signature)&&marker))){
                if(++step>=route.size()){result("页面已打开："+label);return;}
                clicked=false;last="";steady=0;deadline=SystemClock.uptimeMillis()+6500L;
            }
        }else if(steady>=1){
            if(f.selected||f.heading){result("已在「"+label+"」页面，未重复点击");return;}
            if(f.candidates.size()>1){result("有多个「"+label+"」入口，未点击");return;}
            if(f.candidates.size()==1){
                AccessibilityNodeInfo n=f.candidates.iterator().next();
                // Any matched action is bound to one visible semantic control in this package.
                if(n.getWindowId()!=root.getWindowId()||!n.refresh()||!n.isVisibleToUser()||!n.isEnabled()
                   ||getSystemService(KeyguardManager.class).isKeyguardLocked()){
                    result("页面已改变，未点击");return;
                }
                expectedWindow=""+root.getWindowId();expectedActivity=activityClass;baseline=signature;
                if(!n.performAction(AccessibilityNodeInfo.ACTION_CLICK)){result("该入口不接受系统点击");return;}
                clicked=true;last="";steady=0;deadline=SystemClock.uptimeMillis()+6000L;
            }
        }
        next(token);
    }
    private String expectedActivity="";
    private static final class Page{
        final Set<AccessibilityNodeInfo> candidates=new LinkedHashSet<>();
        boolean selected,heading,blocked,truncated;
        String signature;
    }
    private Page collect(AccessibilityNodeInfo root,String wanted){
        Page f=new Page();ArrayDeque<AccessibilityNodeInfo> q=new ArrayDeque<>();q.add(root);
        StringBuilder signature=new StringBuilder().append(root.getWindowId()).append(':').append(activityClass);
        int budget=2400;
        while(!q.isEmpty()&&budget-->0){
            AccessibilityNodeInfo n=q.remove();
            if(!pkg.equals(Destinations.read(n.getPackageName()))||(!n.equals(root)&&!n.isVisibleToUser()))continue;
            String t=Destinations.read(n.getText()), d=Destinations.read(n.getContentDescription());
            if(n.isPassword()||Destinations.read(n.getClassName()).endsWith("Dialog")||Destinations.blocked(t)||Destinations.blocked(d)){f.blocked=true;break;}
            if(Destinations.SAFE.contains(t)||Destinations.SAFE.contains(d)){
                signature.append('|').append(Destinations.SAFE.contains(t)?t:d).append(n.isSelected()?"*":"-");
            }
            if(wanted.equals(t)||wanted.equals(d)){
                AccessibilityNodeInfo control=action(n);
                if(n.isSelected()||(control!=null&&control.isSelected()))f.selected=true;
                if(control==null&&n.isHeading())f.heading=true;
                if(control!=null)f.candidates.add(control);
            }
            for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo child=n.getChild(i);if(child!=null)q.add(child);}
        }
        f.truncated=!f.blocked&&!q.isEmpty();f.signature=signature.toString();return f;
    }
    private AccessibilityNodeInfo action(AccessibilityNodeInfo n){
        for(int i=0;n!=null&&i<4;i++,n=n.getParent()){
            if(!pkg.equals(Destinations.read(n.getPackageName()))||!n.isEnabled()||n.isEditable()||n.isPassword()
                || !n.isVisibleToUser()||Destinations.blockedId(Destinations.read(n.getViewIdResourceName())))return null;
            if(n.isClickable())return n;
        }
        return null;
    }
}
