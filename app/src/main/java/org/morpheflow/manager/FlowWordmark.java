package org.morpheflow.manager;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ReplacementSpan;
import android.view.Gravity;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.core.content.res.ResourcesCompat;

/** One accessible name, using the exact launcher mark, including its reflection. */
final class FlowWordmark extends AppCompatTextView {
    FlowWordmark(Context context) {
        super(context);
        setTypeface(ResourcesCompat.getFont(context,R.font.quicksand));
        setFontVariationSettings("'wght' 400");
        setLetterSpacing(0);
        setIncludeFontPadding(false);
        setGravity(Gravity.CENTER_VERTICAL);
        setMaxLines(1);
        SpannableString name=new SpannableString("MorpheFlow");
        name.setSpan(new Wordmark(context),0,name.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        setText(name);
    }
    private static final class Wordmark extends ReplacementSpan {
        private final Drawable logo;
        private final android.graphics.Typeface face;
        private final RectF crop;
        Wordmark(Context context){
            logo=androidx.appcompat.content.res.AppCompatResources.getDrawable(context,R.drawable.ic_flow_foreground).mutate();
            crop=visibleMark(logo);
            face=android.graphics.Typeface.create(ResourcesCompat.getFont(context,R.font.quicksand),android.graphics.Typeface.NORMAL);
        }
        private static RectF visibleMark(Drawable logo){
            // Measure transparent launcher padding once; drawing remains vector based at every size.
            int size=432;Bitmap bitmap=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);
            logo.setBounds(0,0,size,size);logo.draw(new Canvas(bitmap));
            int[] pixels=new int[size*size];bitmap.getPixels(pixels,0,size,0,0,size,size);bitmap.recycle();
            int left=size,top=size,right=0,bottom=0;
            for(int y=0;y<size;y++)for(int x=0;x<size;x++)if((pixels[y*size+x]>>>24)>0){left=Math.min(left,x);top=Math.min(top,y);right=Math.max(right,x+1);bottom=Math.max(bottom,y+1);}
            if(left>=right||top>=bottom)throw new IllegalStateException("Empty MorpheFlow mark");
            return new RectF(left/4f,top/4f,right/4f,bottom/4f);
        }
        private Paint lettering(Paint source){Paint paint=new Paint(source);paint.setTypeface(face);paint.setFakeBoldText(false);paint.setFontVariationSettings("'wght' 400");return paint;}
        private int height(Paint paint){Rect cap=new Rect();paint.getTextBounds("M",0,1,cap);return Math.max(1,cap.height());}
        @Override public int getSize(Paint paint,CharSequence text,int start,int end,Paint.FontMetricsInt metrics){
            Paint lettering=lettering(paint);float cap=height(lettering),markHeight=cap*1.18f;
            if(metrics!=null){lettering.getFontMetricsInt(metrics);metrics.descent=Math.max(metrics.descent,(int)Math.ceil(markHeight-cap));metrics.bottom=Math.max(metrics.bottom,metrics.descent);}
            return (int)Math.ceil(markHeight*crop.width()/crop.height()+paint.getTextSize()*.06f+lettering.measureText("orpheFlow"));
        }
        @Override public void draw(Canvas canvas,CharSequence text,int start,int end,float x,int top,int baseline,int bottom,Paint paint){
            Paint lettering=lettering(paint);float cap=height(lettering),markHeight=cap*1.18f,width=markHeight*crop.width()/crop.height();
            logo.setBounds(0,0,108,108);
            int saved=canvas.save();canvas.translate(x,baseline-cap);canvas.scale(markHeight/crop.height(),markHeight/crop.height());canvas.translate(-crop.left,-crop.top);logo.draw(canvas);canvas.restoreToCount(saved);
            canvas.drawText("orpheFlow",x+width+paint.getTextSize()*.06f,baseline,lettering);
        }
    }
}
