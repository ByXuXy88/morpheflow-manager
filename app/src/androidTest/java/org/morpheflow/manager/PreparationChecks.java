package org.morpheflow.manager;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.view.View;
import android.widget.TextView;
import org.json.JSONObject;
import org.json.JSONArray;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicReference;

/** Offline UI fixtures: no credential, private repository, upload, or install is involved. */
final class PreparationChecks {
    static void run(Instrumentation test,AutomationChecks.Check check) throws Exception {
        Context context=test.getTargetContext();SharedPreferences prefs=context.getSharedPreferences("manager_state",0);
        String oldRepo=prefs.getString("github_repository",null),oldChoices=prefs.getString("morphe_automation_choices",null);
        JSONObject choice=new JSONObject().put("name","Prueba local del asistente").put("package",context.getPackageName())
            .put("sources",new JSONArray().put(new JSONObject().put("source","fixture/patches").put("patches",new JSONArray().put("Parche elegido en la prueba"))));
        Activity activity=null;
        try {
            prefs.edit().putString("github_repository","").putString("morphe_automation_choices",new JSONArray().put(choice).toString()).commit();
            activity=test.startActivitySync(new Intent(context,PrepareAppActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("package",context.getPackageName()));
            final Activity screen=activity;
            check.test((screen.getWindow().getAttributes().flags&android.view.WindowManager.LayoutParams.FLAG_SECURE)!=0,"preparation keeps private screen protection");
            check.test(!enabled(test,screen,"Automatizar esta app"),"new profile cannot be saved before repository and original verification");
            Intent original=new Intent().setData(Uri.fromFile(new java.io.File(context.getApplicationInfo().sourceDir)));
            onMain(test,()->((PrepareAppActivity)screen).onActivityResult(81,Activity.RESULT_OK,original));
            check.test(text(test,screen,"Esperando la comprobación del repositorio y las firmas…"),"early APK picker result waits for renewed requirements instead of using a missing signer");
            check.test(!enabled(test,screen,"Automatizar esta app"),"early picker result does not enable cloud creation");
            String certificate=new String(new char[64]).replace('\0','b');
            onMain(test,()->invoke(screen,"requirementsSucceeded",new Class<?>[]{String.class,String.class,String.class,JSONObject.class},"fixture/patches","fixture-stable",certificate,null));
            for(int i=0;i<80&&!enabled(test,screen,"Automatizar esta app");i++)Thread.sleep(100);
            check.test(enabled(test,screen,"Automatizar esta app"),"deferred real APK inspection completes after requirements arrive");
            String version=context.getPackageManager().getPackageInfo(context.getPackageName(),0).versionName;
            check.test(text(test,screen,"✓ Identidad del APK original leída\nVersión del archivo: "+version),"preparation displays the inspected real APK version");
            boolean[] titleFits={false},buttonFits={false};
            onMain(test,()->{View root=screen.getWindow().getDecorView();TextView title=(TextView)find(root,"Preparar automatización");titleFits[0]=title!=null&&title.getLayout()!=null&&title.getLayout().getEllipsisCount(0)==0;renderFixture(context,root,"fixture-preparation-top.png");android.widget.ScrollView scroll=findScroll(root);if(scroll!=null)scroll.fullScroll(View.FOCUS_DOWN);});test.waitForIdleSync();
            check.test(titleFits[0],"preparation toolbar title fits without clipping");
            onMain(test,()->{View root=screen.getWindow().getDecorView(),button=find(root,"Automatizar esta app");android.graphics.Rect visible=new android.graphics.Rect();buttonFits[0]=button.getGlobalVisibleRect(visible)&&visible.height()==button.getHeight();renderFixture(context,root,"fixture-preparation-bottom.png");});
            check.test(buttonFits[0],"review action remains fully reachable at the bottom of the wizard");
            onMain(test,()->find(screen.getWindow().getDecorView(),"Automatizar esta app").performClick());test.waitForIdleSync();
            android.view.accessibility.AccessibilityNodeInfo dialog=null;
            for(int i=0;i<40;i++){dialog=test.getUiAutomation().getRootInActiveWindow();if(dialog!=null&&!dialog.findAccessibilityNodeInfosByText("Guardar y automatizar").isEmpty())break;Thread.sleep(100);}
            check.test(dialog!=null&&!dialog.findAccessibilityNodeInfosByText("Guardar y automatizar").isEmpty(),"saving requires an explicit review dialog");
            check.test(!dialog.findAccessibilityNodeInfosByText("Parche elegido en la prueba").isEmpty(),"review shows the exact selected patch");
            java.util.List<android.view.accessibility.AccessibilityNodeInfo> cancel=dialog.findAccessibilityNodeInfosByText("Cancelar");
            check.test(!cancel.isEmpty()&&cancel.get(0).performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK),"review can be canceled without a cloud write");test.waitForIdleSync();
            onMain(test,()->invoke(screen,"requirementsFailed",new Class<?>[]{Exception.class},new IllegalArgumentException("Prueba local: verificación rechazada")));
            check.test(!enabled(test,screen,"Automatizar esta app")&&!enabled(test,screen,"Seleccionar archivo original"),"failed recheck invalidates a previously prepared plan and both actions");
            check.test(text(test,screen,"✕ Prueba local: verificación rechazada"),"failed recheck replaces the old successful status");
        }finally{
            if(activity!=null){final Activity closing=activity;test.runOnMainSync(closing::finish);}
            SharedPreferences.Editor restore=prefs.edit();if(oldRepo==null)restore.remove("github_repository");else restore.putString("github_repository",oldRepo);
            if(oldChoices==null)restore.remove("morphe_automation_choices");else restore.putString("morphe_automation_choices",oldChoices);restore.commit();
        }
        check.test(java.util.Objects.equals(oldRepo,prefs.getString("github_repository",null))&&java.util.Objects.equals(oldChoices,prefs.getString("morphe_automation_choices",null)),"offline wizard fixtures restore existing repository and pending choices");
    }
    private static void invoke(Activity screen,String name,Class<?>[] types,Object...values){try{Method method=PrepareAppActivity.class.getDeclaredMethod(name,types);method.setAccessible(true);method.invoke(screen,values);}catch(Exception e){throw new RuntimeException(e);}}
    private static void renderFixture(Context context,View root,String name){android.graphics.Bitmap bitmap=android.graphics.Bitmap.createBitmap(root.getWidth(),root.getHeight(),android.graphics.Bitmap.Config.ARGB_8888);root.draw(new android.graphics.Canvas(bitmap));try(java.io.FileOutputStream out=new java.io.FileOutputStream(new java.io.File(context.getCacheDir(),name))){bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out);}catch(Exception e){throw new RuntimeException(e);}finally{bitmap.recycle();}}
    private static android.widget.ScrollView findScroll(View root){if(root instanceof android.widget.ScrollView)return (android.widget.ScrollView)root;if(root instanceof android.view.ViewGroup){android.view.ViewGroup group=(android.view.ViewGroup)root;for(int i=0;i<group.getChildCount();i++){android.widget.ScrollView found=findScroll(group.getChildAt(i));if(found!=null)return found;}}return null;}
    private static void onMain(Instrumentation test,Runnable action)throws Exception {AtomicReference<Throwable> failure=new AtomicReference<>();test.runOnMainSync(()->{try{action.run();}catch(Throwable e){failure.set(e);}});if(failure.get()!=null)throw new Exception(failure.get());}
    private static boolean enabled(Instrumentation test,Activity screen,String label)throws Exception {boolean[] value={false};onMain(test,()->{View v=find(screen.getWindow().getDecorView(),label);value[0]=v!=null&&v.isEnabled();});return value[0];}
    private static boolean text(Instrumentation test,Activity screen,String label)throws Exception {boolean[] value={false};onMain(test,()->value[0]=find(screen.getWindow().getDecorView(),label)!=null);return value[0];}
    private static View find(View root,String label){if(root instanceof TextView&&label.contentEquals(((TextView)root).getText()))return root;if(root instanceof android.view.ViewGroup){android.view.ViewGroup group=(android.view.ViewGroup)root;for(int i=0;i<group.getChildCount();i++){View found=find(group.getChildAt(i),label);if(found!=null)return found;}}return null;}
}
