package org.morpheflow.manager;

import android.app.*;
import android.content.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;

/** Offline initial setup UI; never clicks a network or upload confirmation. */
final class BootstrapUiChecks {
    static void run(Instrumentation runner,AutomationChecks.Check check) throws Exception {
        Context context=runner.getTargetContext();SharedPreferences appearance=context.getSharedPreferences("appearance",0),state=context.getSharedPreferences("manager_state",0);Map<String,?> old=new HashMap<>(appearance.getAll());String repo=state.getString("github_repository",null);Activity activity=null;
        try{
            state.edit().putString("github_repository","").commit();
            for(int[] variant:new int[][]{{1,90},{1,120},{2,120}}){
                appearance.edit().putInt("theme",variant[0]).putFloat("scale",variant[1]/100f).putBoolean("motion",false).commit();
                // Apply the global theme before creating the activity under inspection.
                runner.runOnMainSync(()->FlowStyle.apply(context));runner.waitForIdleSync();
                activity=runner.startActivitySync(new Intent(context,BootstrapActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));runner.waitForIdleSync();Activity screen=activity;
                final int[] headerTop={0};onMain(runner,()->{android.graphics.Rect bounds=new android.graphics.Rect();if(!find(screen.getWindow().getDecorView(),"Primeros pasos").getGlobalVisibleRect(bounds))throw new AssertionError("header invisible at start");headerTop[0]=bounds.top;});
                check.test((screen.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE)!=0,"bootstrap protects signing UI at scale "+variant[1]);
                check.test(find(screen.getWindow().getDecorView(),"Tu siguiente paso")!=null&&find(screen.getWindow().getDecorView(),"Continuar con el siguiente paso")!=null,"setup presents a next-step guide before the long instructions");
                onMain(runner,()->{View root=screen.getWindow().getDecorView();validate(root);render(context,root,"bootstrap-"+variant[0]+"-"+variant[1]+"-top.png");find(root,"Comprobar estado").performClick();});
                check.test(find(screen.getWindow().getDecorView(),"Conecta primero tu repositorio privado en el paso 1.",true)!=null,"bootstrap check without a repository stays local and reports the missing step");
                onMain(runner,()->{View root=screen.getWindow().getDecorView();ScrollView scroll=scroll(root);scroll.smoothScrollTo(0,scroll.getChildAt(0).getHeight()/2);});Thread.sleep(350);runner.waitForIdleSync();onMain(runner,()->{assertHeader(screen,headerTop[0]);render(context,screen.getWindow().getDecorView(),"bootstrap-"+variant[0]+"-"+variant[1]+"-middle.png");});
                onMain(runner,()->scroll(screen.getWindow().getDecorView()).fullScroll(View.FOCUS_DOWN));Thread.sleep(350);runner.waitForIdleSync();
                onMain(runner,()->{assertHeader(screen,headerTop[0]);View root=screen.getWindow().getDecorView();validate(root);View button=find(root,"Ver mis aplicaciones");android.graphics.Rect bounds=new android.graphics.Rect();boolean visible=button.getGlobalVisibleRect(bounds);render(context,root,"bootstrap-"+variant[0]+"-"+variant[1]+"-bottom.png");if(!visible||bounds.height()!=button.getHeight())throw new AssertionError("last action clipped: visible="+visible+" bounds="+bounds+" buttonHeight="+button.getHeight()+" scrollY="+scroll(root).getScrollY()+" contentHeight="+scroll(root).getChildAt(0).getHeight()+" viewportHeight="+scroll(root).getHeight());});
                check.test(true,"bootstrap text buttons and final action fit light/dark variant "+variant[0]+" scale "+variant[1]);
                runner.runOnMainSync(screen::finish);runner.waitForIdleSync();activity=null;
            }
            state.edit().putString("github_repository","example/setup").commit();
            appearance.edit().putInt("theme",2).putFloat("scale",1.2f).putBoolean("motion",false).commit();
            activity=runner.startActivitySync(new Intent(context,BootstrapActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));runner.waitForIdleSync();Activity existing=activity;
            onMain(runner,()->{try{java.lang.reflect.Method method=BootstrapActivity.class.getDeclaredMethod("showProgress",BootstrapService.SetupState.class);method.setAccessible(true);method.invoke(existing,new BootstrapService.SetupState(true,14,"ready","checked"));}catch(Exception e){throw new RuntimeException(e);}});
            Thread.sleep(150);runner.waitForIdleSync();onMain(runner,()->{validate(existing.getWindow().getDecorView());render(context,existing.getWindow().getDecorView(),"bootstrap-existing-120-top.png");});
            check.test(find(existing.getWindow().getDecorView(),"14 en el repositorio",true)!=null&&find(existing.getWindow().getDecorView(),"sin repetir la preparación",true)!=null,"existing setup has an accurate count and skips repeat key import");
            onMain(runner,()->find(existing.getWindow().getDecorView(),"Continuar con el siguiente paso").performClick());Thread.sleep(350);runner.waitForIdleSync();
            check.test(scroll(existing.getWindow().getDecorView()).getScrollY()>0,"next-step action moves existing users to apps without a network or write");
            onMain(runner,()->{state.edit().putString("github_repository","example/changed").commit();((BootstrapActivity)existing).onResume();});
            check.test(find(existing.getWindow().getDecorView(),"14 en el repositorio",true)==null&&find(existing.getWindow().getDecorView(),"Repositorio cambiado",true)!=null,"changing repository clears the old checklist and checked status");
            runner.runOnMainSync(existing::finish);runner.waitForIdleSync();activity=null;
        }finally{
            if(activity!=null){Activity screen=activity;runner.runOnMainSync(screen::finish);runner.waitForIdleSync();}
            SharedPreferences.Editor restore=appearance.edit().clear();for(Map.Entry<String,?> entry:old.entrySet()){Object value=entry.getValue();String name=entry.getKey();if(value instanceof String)restore.putString(name,(String)value);else if(value instanceof Integer)restore.putInt(name,(Integer)value);else if(value instanceof Float)restore.putFloat(name,(Float)value);else if(value instanceof Boolean)restore.putBoolean(name,(Boolean)value);else if(value instanceof Long)restore.putLong(name,(Long)value);}restore.commit();
            if(repo==null)state.edit().remove("github_repository").commit();else state.edit().putString("github_repository",repo).commit();runner.runOnMainSync(()->FlowStyle.apply(context));
        }
        check.test(old.equals(appearance.getAll())&&Objects.equals(repo,state.getString("github_repository",null)),"bootstrap UI tests restore preferences and repository");
    }
    static void onMain(Instrumentation runner,Runnable action) throws Exception {AtomicReference<Throwable> failure=new AtomicReference<>();runner.runOnMainSync(()->{try{action.run();}catch(Throwable e){failure.set(e);}});if(failure.get()!=null)throw new Exception(failure.get());}
    static void assertHeader(Activity screen,int expectedTop){View header=find(screen.getWindow().getDecorView(),"Primeros pasos");android.graphics.Rect bounds=new android.graphics.Rect();if(!header.getGlobalVisibleRect(bounds)||bounds.top!=expectedTop||bounds.height()!=header.getHeight())throw new AssertionError("header position changed while scrolling");}
    static View find(View root,String text){return find(root,text,false);}static View find(View root,String text,boolean contains){if(root instanceof TextView&&(contains?((TextView)root).getText().toString().contains(text):text.contentEquals(((TextView)root).getText())))return root;if(root instanceof ViewGroup){ViewGroup group=(ViewGroup)root;for(int i=0;i<group.getChildCount();i++){View result=find(group.getChildAt(i),text,contains);if(result!=null)return result;}}return null;}
    static ScrollView scroll(View root){if(root instanceof ScrollView)return (ScrollView)root;if(root instanceof ViewGroup){ViewGroup group=(ViewGroup)root;for(int i=0;i<group.getChildCount();i++){ScrollView found=scroll(group.getChildAt(i));if(found!=null)return found;}}return null;}
    static void validate(View root){if(root instanceof TextView){TextView view=(TextView)root;if(view.getLayout()!=null){for(int i=0;i<view.getLayout().getLineCount();i++)if(view.getLayout().getEllipsisCount(i)>0)throw new AssertionError("ellipsized: "+view.getText());if(view.getLayout().getHeight()>view.getHeight()-view.getCompoundPaddingTop()-view.getCompoundPaddingBottom()+2)throw new AssertionError("text clipped: "+view.getText());}}if(root instanceof ViewGroup){ViewGroup group=(ViewGroup)root;for(int i=0;i<group.getChildCount();i++)validate(group.getChildAt(i));}}
    static void render(Context context,View root,String name){android.graphics.Bitmap bitmap=android.graphics.Bitmap.createBitmap(root.getWidth(),root.getHeight(),android.graphics.Bitmap.Config.ARGB_8888);root.draw(new android.graphics.Canvas(bitmap));try(java.io.FileOutputStream out=new java.io.FileOutputStream(new java.io.File(context.getCacheDir(),name))){bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out);}catch(Exception e){throw new RuntimeException(e);}finally{bitmap.recycle();}}
}
