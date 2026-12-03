package org.morpheflow.manager;
import android.app.*;
import android.content.*;
import android.view.*;
import android.widget.*;
import com.google.android.material.materialswitch.MaterialSwitch;

final class AutomaticChecksUi {
 static <T> T find(View root,Class<T> cls){if(cls.isInstance(root))return cls.cast(root);if(root instanceof android.view.ViewGroup){android.view.ViewGroup g=(android.view.ViewGroup)root;for(int i=0;i<g.getChildCount();i++){T found=find(g.getChildAt(i),cls);if(found!=null)return found;}}return null;}
 static void run(Instrumentation test,AutomationChecks.Check c)throws Exception{
  android.content.Context context=test.getTargetContext();SharedPreferences p=AutomaticChecks.prefs(context);String enabled=p.getString("enabled_repository",null);p.edit().remove("enabled_repository").commit();Activity activity=null;
  try{
   activity=test.startActivitySync(new Intent(context,AutomaticChecksActivity.class).setAction("org.morpheflow.manager.AUTOMATIC_CHECK_UI_TEST").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_MULTIPLE_TASK));Thread.sleep(250);final Activity screen=activity;MaterialSwitch[] toggle={null};test.runOnMainSync(()->toggle[0]=find(screen.getWindow().getDecorView(),MaterialSwitch.class));
   c.test(toggle[0]!=null&&!toggle[0].isChecked(),"automatic recovery starts opt-in rather than enabling cloud writes silently");
   test.runOnMainSync(()->toggle[0].performClick());Thread.sleep(150);test.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);Thread.sleep(150);
   c.test(!AutomaticChecks.enabled(context,AppCatalog.repository(context)),"cancelling consent does not enable automatic requests");test.runOnMainSync(()->c.test(!toggle[0].isChecked(),"cancelled opt-in restores the visible switch"));
   test.runOnMainSync(()->{View v=screen.getWindow().getDecorView();c.test(v.getWidth()>0&&v.getHeight()>0,"automatic check settings are laid out on a real Android window");try{android.graphics.Bitmap image=android.graphics.Bitmap.createBitmap(v.getWidth(),v.getHeight(),android.graphics.Bitmap.Config.ARGB_8888);v.draw(new android.graphics.Canvas(image));try(java.io.FileOutputStream out=new java.io.FileOutputStream(new java.io.File(context.getExternalFilesDir(null),"automatic-checks-ui.png"))){image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out);}image.recycle();}catch(Exception error){throw new RuntimeException(error);}});
  }finally{if(activity!=null){final Activity a=activity;test.runOnMainSync(a::finish);}if(enabled==null)p.edit().remove("enabled_repository").commit();else p.edit().putString("enabled_repository",enabled).commit();}
 }
}
