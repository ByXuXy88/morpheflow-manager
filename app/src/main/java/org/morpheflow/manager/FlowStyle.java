package org.morpheflow.manager;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import androidx.appcompat.app.AppCompatDelegate;

/** Original View-based design, following the navigation of the companion tools. */
final class FlowStyle {
    final int surface, card, ink, muted, outline, accent, selection;
    final Context context;
    FlowStyle(Context context) {
        this.context=context;
        boolean dark=(context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
        boolean black=context.getSharedPreferences("appearance",0).getBoolean("black",false);
        surface=dark?(black?Color.BLACK:0xFF121212):0xFFF9F9FB;
        card=dark?0xFF252525:0xFFEEEEF2;
        ink=dark?0xFFE7E7E7:0xFF202024;
        muted=dark?0xFFBEBEBE:0xFF5D5D66;
        outline=dark?0xFF555555:0xFFC7C7CF;
        boolean mono=context.getSharedPreferences("appearance",0).getBoolean("mono",true);
        accent=mono?(dark?0xFFD0D0D0:0xFF494950):(dark?0xFFCBB9FF:0xFF6750A4);
        selection=mono?(dark?0xFF909090:0xFFD2D2D9):(dark?0xFF6750A4:0xFFE9DDFF);
    }
    static void apply(Context c) {
        int mode=c.getSharedPreferences("appearance",0).getInt("theme",0);
        AppCompatDelegate.setDefaultNightMode(mode==1?AppCompatDelegate.MODE_NIGHT_NO:mode==2?AppCompatDelegate.MODE_NIGHT_YES:AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        if(c instanceof android.app.Activity)c.setTheme(c.getSharedPreferences("appearance",0).getBoolean("mono",true)?R.style.AppThemeMonochrome:R.style.AppTheme);
    }
    int dp(float n) { return (int)(n*context.getResources().getDisplayMetrics().density+0.5f); }
    GradientDrawable shape(int color,float radius,boolean border) {
        GradientDrawable g=new GradientDrawable(); g.setColor(color); g.setCornerRadius(dp(radius));
        if(border && context.getSharedPreferences("appearance",0).getBoolean("outlines",true)) g.setStroke(dp(1),outline);
        return g;
    }
    Drawable background() {
        if(!context.getSharedPreferences("appearance",0).getBoolean("circles",true)) return shape(surface,0,false);
        return new Drawable() {
            private final Paint p=new Paint(3);
            public void draw(Canvas canvas) {
                canvas.drawColor(surface); p.setColor(card); p.setAlpha(90);
                float w=getBounds().width(),h=getBounds().height();
                canvas.drawCircle(w*.12f,h*.21f,w*.43f,p);
                canvas.drawCircle(w*.99f,h*.20f,w*.32f,p);
                canvas.drawCircle(w*.70f,h*.76f,w*.35f,p);
            }
            public void setAlpha(int a) {} public void setColorFilter(ColorFilter f) {} public int getOpacity(){return PixelFormat.OPAQUE;}
        };
    }
    Drawable icon(String name,int color) { return new Glyph(name,color,dp(24)); }
    private static final class Glyph extends Drawable {
        final String name; final Paint p=new Paint(3); final int size;
        Glyph(String name,int color,int size){this.name=name;this.size=size;p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.8f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);}
        public int getIntrinsicWidth(){return size;} public int getIntrinsicHeight(){return size;}
        public void draw(Canvas c){
            c.save(); c.translate(getBounds().left,getBounds().top); c.scale(getBounds().width()/24f,getBounds().height()/24f);
            switch(name){
                case "apps": for(int x=5;x<=19;x+=7)for(int y=5;y<=19;y+=7)c.drawCircle(x,y,1,p); break;
                case "sources": c.drawRoundRect(3,6,21,20,2,2,p);c.drawLine(3,6,3,3,p);c.drawLine(3,3,10,3,p);c.drawLine(10,3,13,6,p); break;
                case "settings": c.drawCircle(12,12,6,p);c.drawCircle(12,12,2,p);for(int n=0;n<8;n++){double a=n*Math.PI/4;c.drawLine(12+(float)Math.cos(a)*6,12+(float)Math.sin(a)*6,12+(float)Math.cos(a)*9,12+(float)Math.sin(a)*9,p);}break;
                case "search":c.drawCircle(10,10,6,p);c.drawLine(15,15,21,21,p);break;
                case "back": c.drawLine(18,12,5,12,p);c.drawLine(5,12,11,6,p);c.drawLine(5,12,11,18,p);break;
                case "add":c.drawLine(12,5,12,19,p);c.drawLine(5,12,19,12,p);break;
                case "sort":c.drawLine(4,6,20,6,p);c.drawLine(4,12,15,12,p);c.drawLine(4,18,10,18,p);break;
                case "cloud":Path cloud=new Path();cloud.moveTo(6,19);cloud.cubicTo(-1,19,-1,10,5,10);cloud.cubicTo(5,2,16,2,17,9);cloud.cubicTo(24,8,25,19,18,19);cloud.close();c.drawPath(cloud,p);break;
                case "theme":c.drawCircle(12,12,9,p);c.drawCircle(8,8,1,p);c.drawCircle(15,7,1,p);c.drawCircle(18,12,1,p);c.drawCircle(7,15,1,p);break;
                case "info":c.drawCircle(12,12,9,p);c.drawLine(12,11,12,17,p);c.drawCircle(12,7,.5f,p);break;
                case "expand":c.drawLine(6,9,12,15,p);c.drawLine(12,15,18,9,p);break;
                case "globe":c.drawCircle(12,12,9,p);c.drawOval(8,3,16,21,p);c.drawLine(3,12,21,12,p);break;
                case "verified":Path seal=new Path();for(int n=0;n<24;n++){double a=n*Math.PI/12;float r=n%2==0?10:8;if(n==0)seal.moveTo(12+(float)Math.cos(a)*r,12+(float)Math.sin(a)*r);else seal.lineTo(12+(float)Math.cos(a)*r,12+(float)Math.sin(a)*r);}seal.close();c.drawPath(seal,p);c.drawLine(7,12,10,15,p);c.drawLine(10,15,17,8,p);break;
                case "refresh":case "history":c.drawArc(4,4,20,20,30,290,false,p);c.drawLine(20,4,20,10,p);c.drawLine(14,10,20,10,p);break;
                case "open":c.drawLine(13,3,21,3,p);c.drawLine(21,3,21,11,p);c.drawLine(21,3,10,14,p);c.drawLine(16,21,3,21,p);c.drawLine(3,21,3,8,p);c.drawLine(3,8,9,8,p);break;
                case "chevron":c.drawLine(9,6,15,12,p);c.drawLine(15,12,9,18,p);break;
                case "download":c.drawLine(12,3,12,16,p);c.drawLine(7,11,12,16,p);c.drawLine(12,16,17,11,p);c.drawLine(4,20,20,20,p);break;
                default:c.drawRoundRect(5,3,19,21,3,3,p);c.drawLine(9,17,15,17,p);
            } c.restore();
        }
        public void setAlpha(int a){p.setAlpha(a);}public void setColorFilter(ColorFilter f){p.setColorFilter(f);}public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
}
