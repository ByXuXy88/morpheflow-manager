package org.morpheflow.manager;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;
import java.util.concurrent.atomic.AtomicReference;

/** Real frames and lifecycle: the bar must survive page changes and interrupted selections. */
final class NavigationChecks {
    static void run(Instrumentation test,AutomationChecks.Check check)throws Exception {
        Context context=test.getTargetContext();
        android.content.SharedPreferences prefs=context.getSharedPreferences("manager_state",0);
        String oldRepo=prefs.getString("github_repository",null);
        android.content.SharedPreferences appearance=context.getSharedPreferences("appearance",0);
        boolean hadCircles=appearance.contains("circles"),oldCircles=appearance.getBoolean("circles",true);
        Activity activity=null;
        try{
            // Measure the bar animation without an unrelated perpetual background keeping old loopers busy.
            // System animation scales and the navigation springs remain enabled.
            appearance.edit().putBoolean("circles",false).commit();
            prefs.edit().putString("github_repository","").commit();
            activity=test.startActivitySync(new Intent(context,MainActivity.class).setAction("org.morpheflow.manager.NAVIGATION_TEST").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_MULTIPLE_TASK));
            test.waitForIdleSync();Thread.sleep(150);
            final Activity screen=activity;
            final FlowBottomNavigation[] original={null};final View[] root={null};final float[] start={0},mid={0},target={0};
            onMain(test,()->{root[0]=screen.getWindow().getDecorView();original[0]=find(root[0],FlowBottomNavigation.class);start[0]=original[0].indicatorPosition();target[0]=description(original[0],"Ajustes").getLeft();snapshot(context,original[0],"navigation-before.png");});
            check.test(original[0]!=null&&original[0].selectedTab()==1,"apps is initially selected on the real laid-out bar");
            onMain(test,()->tap(original[0],"Ajustes"));
            boolean[] inBetween={false};
            if(android.animation.ValueAnimator.areAnimatorsEnabled()){
                for(int i=0;i<60&&!inBetween[0];i++){
                    Thread.sleep(8);
                    onMain(test,()->{float x=original[0].indicatorPosition(),distance=target[0]-start[0];if(original[0].indicatorMoving()&&x>start[0]+distance*.25f&&x<start[0]+distance*.85f){inBetween[0]=true;mid[0]=x;snapshot(context,original[0],"navigation-in-motion.png");}});
                }
                check.test(inBetween[0],"selection occupies an intermediate rendered position instead of jumping");
            }else check.test(!original[0].indicatorMoving(),"system-disabled animations do not start a selection spring");
            Thread.sleep(900);test.waitForIdleSync();
            final float[] end={0};
            onMain(test,()->{end[0]=original[0].indicatorPosition();snapshot(context,original[0],"navigation-after.png");});
            check.test(find(root[0],FlowBottomNavigation.class)==original[0],"same bottom navigation instance remains attached across a tab change");
            check.test(original[0].selectedTab()==2&&!original[0].indicatorMoving()&&end[0]>start[0],"indicator settles on settings");
            if(inBetween[0])check.test(mid[0]>start[0]&&mid[0]<end[0],"captured moving frame lies strictly between start and end");
            onMain(test,()->tap(original[0],"Fuentes"));Thread.sleep(110);
            onMain(test,()->tap(original[0],"Aplicaciones"));Thread.sleep(1000);test.waitForIdleSync();
            check.test(original[0].selectedTab()==1&&!original[0].indicatorMoving(),"rapid opposite selections settle on the last requested tab");
            check.test(count(root[0],FlowBottomNavigation.class)==1&&count(root[0],FlowBackground.class)==1,"rapid navigation keeps one bar and one background");
            check.test(count(root[0],ScrollView.class)==1,"outgoing pages are removed after the content transition");
            final View[] page={null};onMain(test,()->{page[0]=find(root[0],ScrollView.class);tap(original[0],"Aplicaciones");});test.waitForIdleSync();
            check.test(page[0]==find(root[0],ScrollView.class),"reselecting the current tab keeps its content and scroll view");
            onMain(test,()->original[0].select(0,false));
            check.test(original[0].selectedTab()==0&&!original[0].indicatorMoving(),"nonanimated selection settles immediately without pending motion");
            onMain(test,()->original[0].select(1,false));
        }finally{
            if(activity!=null){Activity screen=activity;onMain(test,screen::finish);}
            android.content.SharedPreferences.Editor restore=prefs.edit();if(oldRepo==null)restore.remove("github_repository");else restore.putString("github_repository",oldRepo);restore.commit();
            android.content.SharedPreferences.Editor restoreAppearance=appearance.edit();if(hadCircles)restoreAppearance.putBoolean("circles",oldCircles);else restoreAppearance.remove("circles");restoreAppearance.commit();
        }
        check.test(java.util.Objects.equals(oldRepo,prefs.getString("github_repository",null))&&appearance.contains("circles")==hadCircles&&appearance.getBoolean("circles",true)==oldCircles,"repository and background preference restored after navigation verification");
    }
    private static void snapshot(Context context,View view,String name){
        Bitmap bitmap=Bitmap.createBitmap(view.getWidth(),view.getHeight(),Bitmap.Config.ARGB_8888);
        view.draw(new Canvas(bitmap));
        try(java.io.FileOutputStream file=new java.io.FileOutputStream(new java.io.File(context.getCacheDir(),name))){bitmap.compress(Bitmap.CompressFormat.PNG,100,file);}catch(Exception e){throw new AssertionError(e);}finally{bitmap.recycle();}
    }
    private static void onMain(Instrumentation test,Runnable task){AtomicReference<Throwable> error=new AtomicReference<>();test.runOnMainSync(()->{try{task.run();}catch(Throwable e){error.set(e);}});if(error.get()!=null)throw new AssertionError(error.get());}
    private static void tap(View root,String label){View target=description(root,label);if(target==null)throw new AssertionError("Missing navigation "+label);target.performClick();}
    private static View description(View root,String label){if(label.equals(root.getContentDescription()))return root;if(root instanceof ViewGroup){ViewGroup group=(ViewGroup)root;for(int i=0;i<group.getChildCount();i++){View match=description(group.getChildAt(i),label);if(match!=null)return match;}}return null;}
    private static <T extends View>T find(View root,Class<T> type){if(type.isInstance(root))return type.cast(root);if(root instanceof ViewGroup){ViewGroup group=(ViewGroup)root;for(int i=0;i<group.getChildCount();i++){T found=find(group.getChildAt(i),type);if(found!=null)return found;}}return null;}
    private static int count(View root,Class<?> type){int result=type.isInstance(root)?1:0;if(root instanceof ViewGroup){ViewGroup group=(ViewGroup)root;for(int i=0;i<group.getChildCount();i++)result+=count(group.getChildAt(i),type);}return result;}
}
