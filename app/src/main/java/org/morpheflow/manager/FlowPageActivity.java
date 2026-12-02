package org.morpheflow.manager;

import android.os.Bundle;
import android.view.Gravity;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.*;
import com.google.android.material.button.MaterialButton;

/** Shared spacing and system insets for guided support screens. */
abstract class FlowPageActivity extends AppCompatActivity {
    protected FlowStyle style;protected LinearLayout page;
    @Override public void onCreate(Bundle state){FlowStyle.apply(this);super.onCreate(state);style=new FlowStyle(this);}
    protected void createPage(String title){
        FlowBackground root=new FlowBackground(this,style);LinearLayout shell=column();root.addView(shell,new FrameLayout.LayoutParams(-1,-1));
        ViewCompat.setOnApplyWindowInsetsListener(shell,(view,insets)->{Insets bars=insets.getInsets(WindowInsetsCompat.Type.systemBars()|WindowInsetsCompat.Type.displayCutout());view.setPadding(bars.left,bars.top,bars.right,bars.bottom);return insets;});
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);header.setPadding(dp(16),dp(8),dp(16),dp(8));
        ImageButton back=new ImageButton(this);back.setContentDescription("Atrás");back.setImageDrawable(style.icon("back",style.ink));back.setBackground(style.shape(style.card,30,false));back.setOnClickListener(v->getOnBackPressedDispatcher().onBackPressed());header.addView(back,new LinearLayout.LayoutParams(dp(44),dp(44)));
        TextView heading=label(title,24,true);heading.setMaxLines(1);androidx.core.widget.TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(heading,17,24,1,android.util.TypedValue.COMPLEX_UNIT_SP);LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(0,dp(64),1);hp.setMarginStart(dp(16));header.addView(heading,hp);shell.addView(header);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setOnScrollChangeListener((v,x,y,ox,oy)->root.setScrollOffset(y));page=column();page.setPadding(dp(16),dp(8),dp(16),dp(24));scroll.addView(page);shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);shell.post(()->ViewCompat.requestApplyInsets(shell));
    }
    protected int dp(int n){return style.dp(n);}
    protected LinearLayout column(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);return v;}
    protected TextView label(String text,int size,boolean bold){TextView v=new TextView(this);v.setText(text);v.setTextColor(bold?style.ink:style.muted);v.setTextSize(size*getSharedPreferences("appearance",0).getFloat("scale",1f));v.setGravity(Gravity.CENTER_VERTICAL);if(bold)v.setTypeface(v.getTypeface(),android.graphics.Typeface.BOLD);return v;}
    protected void add(LinearLayout target,android.view.View view){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,dp(6),0,dp(6));target.addView(view,p);}
    protected void text(String text){add(page,label(text,15,false));}
    protected MaterialButton button(LinearLayout target,String text,Runnable run){MaterialButton b=new MaterialButton(this);b.setText(text);b.setAllCaps(false);b.setGravity(Gravity.CENTER);b.setMinHeight(dp(52));b.setOnClickListener(v->run.run());add(target,b);return b;}
    protected MaterialButton button(String text,Runnable run){return button(page,text,run);}
}
