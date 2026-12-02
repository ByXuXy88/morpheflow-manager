package org.morpheflow.manager;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.util.Map;

final class AppearanceChecks {
    static void run(Instrumentation runner,AutomationChecks.Check check) throws Exception {
        Context context=runner.getTargetContext();SharedPreferences prefs=context.getSharedPreferences("appearance",0);
        Map<String,?> original=new java.util.HashMap<>(prefs.getAll());
        Activity activity=null;
        try {
            int[][] variants={{1,120,0,0},{2,120,0,0},{1,90,1,0},{2,90,1,1},{1,100,2,0},{2,100,2,1}};
            for(int[] variant:variants){
                prefs.edit().putInt("theme",variant[0]).putFloat("scale",variant[1]/100f).putInt("background_style",variant[2]).putBoolean("black",variant[3]==1).putBoolean("circles",true).putBoolean("motion",false).commit();
                runner.runOnMainSync(()->FlowStyle.apply(context));runner.waitForIdleSync();
                // Keep the seeded home task visible between cases. Each case must create its
                // own activity; a reused task never satisfies startActivitySync's monitor.
                activity=runner.startActivitySync(new Intent(context,MainActivity.class).setAction("org.morpheflow.manager.APPEARANCE_"+variant[0]+"_"+variant[1]+"_"+variant[2]).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_MULTIPLE_TASK));
                runner.waitForIdleSync();Activity current=activity;
                java.util.concurrent.atomic.AtomicReference<Throwable> error=new java.util.concurrent.atomic.AtomicReference<>();
                runner.runOnMainSync(()->{try{
                    View root=current.getWindow().getDecorView();
                    for(String name:new String[]{"Fuentes","Aplicaciones","Ajustes"}){
                        View nav=findDescription(root,name);if(nav==null)throw new AssertionError("Missing navigation "+name);
                        Rect bounds=new Rect();if(!nav.getGlobalVisibleRect(bounds)||bounds.height()!=nav.getHeight())throw new AssertionError("Clipped navigation "+name);
                        TextView label=findText(nav,name);if(label==null||label.getLayout()==null||label.getLayout().getEllipsisCount(0)>0)throw new AssertionError("Clipped navigation label "+name);
                    }
                    TextView title=findText(root,"MorpheFlow");if(title==null||title.getLayout()==null||title.getLayout().getEllipsisCount(0)>0)throw new AssertionError("Clipped toolbar title");
                    if(prefs.getBoolean("mono",true)){com.google.android.material.button.MaterialButton control=new com.google.android.material.button.MaterialButton(current);int expected=current.getColor(R.color.flow_neutral_container),actual=control.getBackgroundTintList().getColorForState(new int[]{android.R.attr.state_enabled},0);if(actual!=expected)throw new AssertionError("Monochrome native controls used a colored container");}
                    Bitmap bitmap=Bitmap.createBitmap(root.getWidth(),root.getHeight(),Bitmap.Config.ARGB_8888);root.draw(new Canvas(bitmap));
                    String name="appearance-"+variant[0]+"-"+variant[1]+"-"+variant[2]+".png";
                    try(java.io.FileOutputStream file=new java.io.FileOutputStream(new java.io.File(context.getCacheDir(),name))){bitmap.compress(Bitmap.CompressFormat.PNG,100,file);}bitmap.recycle();
                }catch(Throwable failure){error.set(failure);}});
                if(error.get()!=null)throw new AssertionError(error.get());
                check.test(true,"theme "+variant[0]+" scale "+variant[1]+" background "+variant[2]+" navigation and title fit");
                runner.runOnMainSync(current::finish);runner.waitForIdleSync();activity=null;
            }
        } finally {
            if(activity!=null){Activity current=activity;runner.runOnMainSync(current::finish);runner.waitForIdleSync();}
            SharedPreferences.Editor restore=prefs.edit().clear();
            for(Map.Entry<String,?> entry:original.entrySet()){
                String key=entry.getKey();Object value=entry.getValue();
                if(value instanceof Boolean)restore.putBoolean(key,(Boolean)value);
                else if(value instanceof Integer)restore.putInt(key,(Integer)value);
                else if(value instanceof Long)restore.putLong(key,(Long)value);
                else if(value instanceof Float)restore.putFloat(key,(Float)value);
                else if(value instanceof String)restore.putString(key,(String)value);
            }
            restore.commit();runner.runOnMainSync(()->FlowStyle.apply(context));
        }
        check.test(prefs.getAll().equals(original),"appearance preferences restored after matrix verification");
    }
    private static View findDescription(View root,String value){
        if(value.contentEquals(root.getContentDescription()==null?"":root.getContentDescription()))return root;
        if(root instanceof ViewGroup){ViewGroup group=(ViewGroup)root;for(int i=0;i<group.getChildCount();i++){View found=findDescription(group.getChildAt(i),value);if(found!=null)return found;}}
        return null;
    }
    private static TextView findText(View root,String value){
        if(root instanceof TextView&&value.contentEquals(((TextView)root).getText()))return (TextView)root;
        if(root instanceof ViewGroup){ViewGroup group=(ViewGroup)root;for(int i=0;i<group.getChildCount();i++){TextView found=findText(group.getChildAt(i),value);if(found!=null)return found;}}
        return null;
    }
}
