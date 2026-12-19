package com.rizetngan.morninglaunch;

import android.content.Context;
import java.util.*;
import static com.rizetngan.morninglaunch.Planner.Window;

final class Destinations {
    static final String[] CHOICES={"首页","工作台","日历","日程","消息","通讯录","文件","文档","收藏","概览","报表","菜单","更多","帮助","关于","设置","通用","显示","Home","Workspace","Calendar","Schedule","Messages","Contacts","Files","Documents","Favorites","Overview","Reports","Menu","More","Help","About","Settings","General","Display"};
    static final List<String> SAFE=Collections.unmodifiableList(Arrays.asList(CHOICES));
    private static String k(Window w,String field){return "destination_"+w.name()+"_"+field;}
    static String pkg(Context c,Window w){return Alarms.prefs(c).getString(k(w,"package"),Alarms.TARGET);}
    static String app(Context c,Window w){
        String p=pkg(c,w);
        try{return c.getPackageManager().getApplicationLabel(c.getPackageManager().getApplicationInfo(p,0)).toString();}
        catch(Exception e){return p;}
    }
    static void setPkg(Context c,Window w,String pkg){
        if(!pkg.equals(pkg(c,w))) Alarms.prefs(c).edit().putString(k(w,"package"),pkg).remove(k(w,"path")).commit();
    }
    static List<String> path(Context c,Window w){
        String p=Alarms.prefs(c).getString(k(w,"path"),"");
        if(p.isEmpty())return new ArrayList<>();
        List<String> ls=new ArrayList<>(Arrays.asList(p.split("\n",-1)));
        if(ls.size()>6||!SAFE.containsAll(ls))return new ArrayList<>();
        return ls;
    }
    static boolean save(Context c,Window w,String pkg,List<String> path){
        return pkg.equals(pkg(c,w))&&path.size()<=6&&SAFE.containsAll(path)
            && Alarms.prefs(c).edit().putString(k(w,"path"),android.text.TextUtils.join("\n",path)).commit();
    }
    static String read(CharSequence s){return s==null?"":s.toString().trim().replaceAll("\\s+"," ");}
    static boolean blocked(String s){
        return s!=null&&s.matches("(?i).*(权限验证|人机验证|请输入|请登录|重新登录|验证码|安全验证|身份验证|确认提交|确认支付|确认发送|pay now|sign in required|enter password|verify your identity).*");
    }
    static boolean blockedId(String id){
        return id.matches("(?i).*(attendance|check_?in|clock_?in|clock_?out|password|login|captcha|verify|confirm|submit|payment|delete|approve).*");
    }
}
