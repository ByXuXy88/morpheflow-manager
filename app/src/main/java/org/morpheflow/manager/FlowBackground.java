package org.morpheflow.manager;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.content.SharedPreferences;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.widget.FrameLayout;

/** Independent native floating forms; sensors run only in the focused window. */
final class FlowBackground extends FrameLayout implements SensorEventListener {
    private FlowStyle style;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final SharedPreferences prefs;
    private final SensorManager sensors;
    private final Sensor gravity;
    private boolean listening;
    private float scrollOffset,tiltX,tiltY;
    private static final float[][] FORMS={
        {.18f,.22f,130,.045f,.82f}, {.86f,.18f,94,.032f,.58f},
        {.72f,.44f,66,.038f,.42f}, {.82f,.78f,106,.033f,.72f},
        {.23f,.76f,61,.039f,.5f}, {.52f,.90f,74,.037f,.62f}
    };
    FlowBackground(Context context,FlowStyle style) {
        super(context);this.style=style;prefs=context.getSharedPreferences("appearance",0);
        sensors=(SensorManager)context.getSystemService(Context.SENSOR_SERVICE);
        gravity=sensors==null?null:sensors.getDefaultSensor(Sensor.TYPE_GRAVITY);
        setWillNotDraw(false);
    }
    void setScrollOffset(int y){scrollOffset=Math.min(1f,Math.max(0f,y/1600f));invalidate();}
    void updateStyle(FlowStyle value){style=value;updateSensors();invalidate();}
    private boolean motion(){return prefs.getBoolean("motion",true)&&ValueAnimator.areAnimatorsEnabled();}
    private boolean forms(){return prefs.getBoolean("circles",true)&&prefs.getInt("background_style",0)!=2;}
    private void updateSensors(){
        boolean wanted=isAttachedToWindow()&&getWindowVisibility()==VISIBLE&&hasWindowFocus()&&forms()&&motion()&&prefs.getBoolean("parallax",true)&&gravity!=null;
        if(wanted&&!listening)listening=sensors.registerListener(this,gravity,SensorManager.SENSOR_DELAY_UI);
        else if(!wanted&&listening){sensors.unregisterListener(this);listening=false;}
    }
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();updateSensors();}
    @Override protected void onDetachedFromWindow(){if(listening){sensors.unregisterListener(this);listening=false;}super.onDetachedFromWindow();}
    @Override protected void onWindowVisibilityChanged(int visibility){super.onWindowVisibilityChanged(visibility);if(prefs!=null){updateSensors();invalidate();}}
    @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(prefs!=null){updateSensors();invalidate();}}
    @Override public void onSensorChanged(SensorEvent event){
        float x=Math.max(-1f,Math.min(1f,event.values[0]/8f)),y=Math.max(-1f,Math.min(1f,(event.values[1]-4f)/8f));
        tiltX+=(x-tiltX)*.13f;tiltY+=(y-tiltY)*.13f;invalidate();
    }
    @Override public void onAccuracyChanged(Sensor sensor,int accuracy){}
    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);canvas.drawColor(style.surface);if(!forms())return;
        boolean animate=motion();
        double seconds=animate?SystemClock.uptimeMillis()/1000d*prefs.getFloat("background_speed",1f):0;
        boolean parallax=animate&&prefs.getBoolean("parallax",true);
        int type=prefs.getInt("background_style",0);float strength=prefs.getFloat("background_strength",1f);
        paint.setStyle(type==1?Paint.Style.STROKE:Paint.Style.FILL);paint.setStrokeWidth(style.dp(1.3f));
        for(int i=0;i<FORMS.length;i++){
            float[] f=FORMS[i];
            float x=(float)(f[0]+(animate?Math.sin(seconds*.66+i*.8)*.035:0));
            float y=(float)(f[1]+(animate?Math.sin(seconds*.79+i*.6)*.025:0));
            float depth=style.dp(17)*f[4];
            paint.setColor(i%3==0?style.ink:i%3==1?style.muted:style.accent);
            paint.setAlpha(Math.min(80,(int)(255*f[3]*strength*(type==1?2.2f:1))));
            canvas.drawCircle(getWidth()*x+(parallax?tiltX*depth:0),getHeight()*y+(parallax?tiltY*depth-scrollOffset*depth:0),style.dp(f[2]),paint);
        }
        if(animate&&isAttachedToWindow()&&getWindowVisibility()==VISIBLE&&hasWindowFocus())postInvalidateDelayed(33);
    }
}
