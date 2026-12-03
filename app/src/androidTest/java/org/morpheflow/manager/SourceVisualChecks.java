package org.morpheflow.manager;
import android.app.*;
import android.content.*;
import android.view.*;
import android.widget.*;
import java.util.concurrent.atomic.AtomicReference;

/** Exercises real expand/collapse, patch browsing, search and read-only state on an emulator. */
final class SourceVisualChecks {
 static void run(Instrumentation test,AutomationChecks.Check c)throws Exception{
  Context context=test.getTargetContext();if(!android.os.Build.HARDWARE.matches("ranchu|goldfish"))throw new IllegalStateException("Visual fixtures are emulator-only");SourceCatalogChecks.demo(context);String before=SourceCatalog.known(context).toString();Activity screen=null;SourcePatchesDialog[] dialog={null};
  try{screen=test.startActivitySync(new Intent(context,MainActivity.class).setAction("org.morpheflow.manager.SOURCE_VISUAL_TEST").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_MULTIPLE_TASK));final Activity activity=screen;Thread.sleep(150);onMain(test,()->description(activity.getWindow().getDecorView(),"Fuentes").performClick());Thread.sleep(900);
   View root=activity.getWindow().getDecorView();c.test(text(root,"2 fuentes automáticas")!=null,"source header counts the active automation sources");View header=description(root,"Morphe Patches, Colapsado");c.test(header!=null&&header.getHeight()>=80*context.getResources().getDisplayMetrics().density,"source row has a laid-out accessible expand target");
   TextView sourceName=text(header,"Morphe Patches");c.test(sourceName!=null&&sourceName.getHeight()>=sourceName.getPaint().getFontMetricsInt(null),"source title fits vertically at the chosen display scale");
   onMain(test,header::performClick);Thread.sleep(700);c.test(description(root,"Morphe Patches, Expandido")!=null&&description(root,"Parches, 2")!=null,"source expands to patch and application details");
   onMain(test,header::performClick);Thread.sleep(700);c.test(description(root,"Morphe Patches, Colapsado")!=null,"source folds back without changing its identity");
   onMain(test,()->{dialog[0]=new SourcePatchesDialog(activity,SourceCatalog.known(context).optJSONObject(0),null);dialog[0].show();});Thread.sleep(150);View patches=dialog[0].getWindow().getDecorView();c.test(dialog[0].isShowing()&&text(patches,"Modo oscuro")!=null&&text(patches,"Ocultar avisos")!=null,"patch browser shows the chosen patches grouped by app");
   onMain(test,()->description(patches,"Buscar parches").performClick());EditText search=find(patches,EditText.class);onMain(test,()->search.setText("no such selected patch"));c.test(text(patches,"No hay parches con este filtro.")!=null&&text(patches,"Modo oscuro")==null,"search removes nonmatching patch rows without changing selection");
   onMain(test,()->search.setText("Modo oscuro"));c.test(text(patches,"Modo oscuro")!=null&&text(patches,"Ocultar avisos")==null,"search returns only matching selected patches");
   c.test(before.equals(SourceCatalog.known(context).toString()),"browsing expanding and searching never modifies the source inventory");
  }finally{if(dialog[0]!=null)onMain(test,dialog[0]::dismiss);if(screen!=null){Activity activity=screen;onMain(test,activity::finish);}}
 }
 private static void onMain(Instrumentation test,Runnable task){AtomicReference<Throwable> failure=new AtomicReference<>();test.runOnMainSync(()->{try{task.run();}catch(Throwable e){failure.set(e);}});if(failure.get()!=null)throw new AssertionError(failure.get());}
 private static View description(View v,String label){if(label.equals(v.getContentDescription()))return v;if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View found=description(g.getChildAt(i),label);if(found!=null)return found;}}return null;}
 private static TextView text(View v,String label){if(v instanceof TextView&&label.contentEquals(((TextView)v).getText()))return (TextView)v;if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){TextView found=text(g.getChildAt(i),label);if(found!=null)return found;}}return null;}
 private static <T extends View>T find(View v,Class<T> type){if(type.isInstance(v))return type.cast(v);if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){T found=find(g.getChildAt(i),type);if(found!=null)return found;}}return null;}
}
