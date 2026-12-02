package org.morpheflow.manager;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.core.graphics.ColorUtils;
import androidx.core.widget.TextViewCompat;
import androidx.dynamicanimation.animation.FloatPropertyCompat;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;

/** Persistent native pill. Motion follows Morphe's published 400 / 0.8 selection spring. */
final class FlowBottomNavigation extends FrameLayout {
    interface Selection { void select(int tab); }
    private static final String[] LABELS={"Fuentes","Aplicaciones","Ajustes"};
    private static final String[] ICONS={"sources","apps","settings"};
    private final LinearLayout row;
    private final LinearLayout[] cells=new LinearLayout[3];
    private final ImageView[] icons=new ImageView[3];
    private final TextView[] labels=new TextView[3];
    private final float[] tones=new float[3];
    private final SpringAnimation[] colorMotion=new SpringAnimation[3];
    private final Paint fill=new Paint(Paint.ANTI_ALIAS_FLAG),edge=new Paint(Paint.ANTI_ALIAS_FLAG);
    private FlowStyle style;
    private float indicatorLeft,indicatorWidth;
    private int selected=-1;
    private boolean laidOut;
    private final SpringAnimation leftMotion,widthMotion;
    private final Selection selection;
    private static final FloatPropertyCompat<FlowBottomNavigation> LEFT=new FloatPropertyCompat<>("indicatorLeft") {
        @Override public float getValue(FlowBottomNavigation bar){return bar.indicatorLeft;}
        @Override public void setValue(FlowBottomNavigation bar,float value){bar.indicatorLeft=value;bar.invalidate();}
    };
    private static final FloatPropertyCompat<FlowBottomNavigation> WIDTH=new FloatPropertyCompat<>("indicatorWidth") {
        @Override public float getValue(FlowBottomNavigation bar){return bar.indicatorWidth;}
        @Override public void setValue(FlowBottomNavigation bar,float value){bar.indicatorWidth=value;bar.invalidate();}
    };
    FlowBottomNavigation(Context context,FlowStyle style,Selection selection) {
        super(context);this.style=style;this.selection=selection;
        setWillNotDraw(false);setPadding(style.dp(6),style.dp(6),style.dp(6),style.dp(6));
        setElevation(style.dp(6));
        leftMotion=spring(new SpringAnimation(this,LEFT),400f,.8f);
        widthMotion=spring(new SpringAnimation(this,WIDTH),400f,.8f);
        row=new LinearLayout(context);row.setGravity(Gravity.CENTER_VERTICAL);addView(row,new FrameLayout.LayoutParams(-1,-1));
        float scale=context.getSharedPreferences("appearance",0).getFloat("scale",1f);
        for(int i=0;i<3;i++){
            final int index=i;
            LinearLayout cell=new LinearLayout(context);cells[i]=cell;cell.setOrientation(LinearLayout.VERTICAL);cell.setGravity(Gravity.CENTER);
            cell.setContentDescription(LABELS[i]);cell.setFocusable(true);
            ImageView icon=new ImageView(context);icons[i]=icon;cell.addView(icon,new LinearLayout.LayoutParams(style.dp(22),style.dp(22)));
            TextView label=new TextView(context);labels[i]=label;label.setText(LABELS[i]);label.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));label.setGravity(Gravity.CENTER);label.setMaxLines(1);
            label.setPadding(style.dp(4),0,style.dp(4),0);
            TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(label,Math.max(10,Math.round(10*scale)),Math.max(12,Math.round(12*scale)),1,android.util.TypedValue.COMPLEX_UNIT_SP);
            cell.addView(label,new LinearLayout.LayoutParams(-1,style.dp(20)));
            cell.setOnClickListener(v->selection.select(index));
            cell.setOnTouchListener((v,event)->{
                if(ValueAnimator.areAnimatorsEnabled()){
                    float target=event.getActionMasked()==MotionEvent.ACTION_DOWN?.96f:1f;
                    if(event.getActionMasked()==MotionEvent.ACTION_DOWN||event.getActionMasked()==MotionEvent.ACTION_UP||event.getActionMasked()==MotionEvent.ACTION_CANCEL)
                        v.animate().scaleX(target).scaleY(target).setDuration(target==1f?120:80).start();
                }
                return false;
            });
            colorMotion[i]=spring(new SpringAnimation(new androidx.dynamicanimation.animation.FloatValueHolder()),1500f,1f);
            colorMotion[i].setMinimumVisibleChange(.001f).addUpdateListener((a,value,velocity)->{tones[index]=value;updateTone(index);});
            row.addView(cell,new LinearLayout.LayoutParams(0,-1,1));
        }
        updateStyle(style);
    }
    private static SpringAnimation spring(SpringAnimation animation,float stiffness,float damping){
        return animation.setSpring(new SpringForce().setStiffness(stiffness).setDampingRatio(damping));
    }
    void updateStyle(FlowStyle value){
        style=value;setBackground(style.shape(style.card,48,true));
        edge.setStyle(Paint.Style.STROKE);edge.setStrokeWidth(style.dp(1));
        for(int i=0;i<3;i++){
            cells[i].setBackground(new RippleDrawable(ColorStateList.valueOf(ColorUtils.setAlphaComponent(style.ink,28)),null,style.shape(0xFFFFFFFF,26,false)));
            updateTone(i);
        }
        invalidate();
    }
    private void updateTone(int index){
        float t=Math.max(0,Math.min(1,tones[index]));
        labels[index].setTextColor(ColorUtils.blendARGB(style.muted,0xFF171717,t));
        icons[index].setImageDrawable(style.icon(ICONS[index],ColorUtils.blendARGB(style.ink,0xFF171717,t)));
    }
    void select(int index,boolean animate){
        if(index<0||index>=3)throw new IllegalArgumentException();
        boolean enabled=animate&&laidOut&&ValueAnimator.areAnimatorsEnabled();
        selected=index;
        for(int i=0;i<3;i++){
            cells[i].setSelected(i==index);
            float target=i==index?1f:0f;
            if(enabled){if(!colorMotion[i].isRunning())colorMotion[i].setStartValue(tones[i]);colorMotion[i].animateToFinalPosition(target);}
            else {colorMotion[i].cancel();tones[i]=target;updateTone(i);}
        }
        moveIndicator(enabled);
    }
    private void moveIndicator(boolean animate){
        if(selected<0||cells[selected].getWidth()==0)return;
        float left=cells[selected].getLeft(),width=cells[selected].getWidth();
        if(animate){leftMotion.animateToFinalPosition(left);widthMotion.animateToFinalPosition(width);}
        else {leftMotion.cancel();widthMotion.cancel();indicatorLeft=left;indicatorWidth=width;invalidate();}
    }
    @Override protected void onLayout(boolean changed,int left,int top,int right,int bottom){
        super.onLayout(changed,left,top,right,bottom);
        if(!laidOut||changed){moveIndicator(false);laidOut=true;}
    }
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);if(selected<0||indicatorWidth<=0)return;
        float x=getPaddingLeft()+indicatorLeft,y=getPaddingTop(),w=indicatorWidth,h=getHeight()-getPaddingTop()-getPaddingBottom();
        fill.setColor(style.selection);edge.setColor(style.ink);
        canvas.drawRoundRect(x,y,x+w,y+h,h/2,h/2,fill);
        float inset=edge.getStrokeWidth()/2;
        canvas.drawRoundRect(x+inset,y+inset,x+w-inset,y+h-inset,h/2,h/2,edge);
    }
    @Override protected void onDetachedFromWindow(){
        leftMotion.cancel();widthMotion.cancel();for(SpringAnimation animation:colorMotion)animation.cancel();
        moveIndicator(false);super.onDetachedFromWindow();
    }
    float indicatorPosition(){return indicatorLeft;}
    boolean indicatorMoving(){return leftMotion.isRunning()||widthMotion.isRunning();}
    int selectedTab(){return selected;}
}
