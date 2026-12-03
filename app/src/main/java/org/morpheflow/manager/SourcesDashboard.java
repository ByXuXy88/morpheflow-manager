package org.morpheflow.manager;

import android.content.*;
import android.view.*;
import android.widget.*;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import org.json.*;
import java.util.*;

/** Groups approved sources and explains evidence without changing patch selections. */
final class SourcesDashboard extends LinearLayout {
    private final FlowStyle style;private final String filter;private final boolean reverse;private final java.util.function.Consumer<String> handoff;private boolean attached;
    private final Runnable redraw=()->{if(attached)render();};
    private final SharedPreferences.OnSharedPreferenceChangeListener changed=(p,k)->{removeCallbacks(redraw);postDelayed(redraw,150);};
    SourcesDashboard(Context c,String filter,boolean reverse,java.util.function.Consumer<String> handoff){super(c);this.filter=filter.toLowerCase(Locale.ROOT);this.reverse=reverse;this.handoff=handoff;style=new FlowStyle(c);setOrientation(VERTICAL);render();}
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();attached=true;SourceCatalog.prefs(getContext()).registerOnSharedPreferenceChangeListener(changed);SourceCatalog.refresh(getContext(),false);render();}
    @Override protected void onDetachedFromWindow(){attached=false;removeCallbacks(redraw);SourceCatalog.prefs(getContext()).unregisterOnSharedPreferenceChangeListener(changed);super.onDetachedFromWindow();}
    private TextView text(String value,int size,boolean bold){TextView v=new TextView(getContext());v.setText(value);v.setTextSize(size*getContext().getSharedPreferences("appearance",0).getFloat("scale",1));v.setTextColor(bold?style.ink:style.muted);if(bold)v.setTypeface(v.getTypeface(),android.graphics.Typeface.BOLD);return v;}
    private void add(LinearLayout parent,View view,int top,int bottom){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,style.dp(top),0,style.dp(bottom));parent.addView(view,p);}
    private Button button(String label,Runnable action){Button b=new com.google.android.material.button.MaterialButton(getContext());b.setText(label);b.setGravity(Gravity.CENTER);b.setMinHeight(style.dp(48));b.setOnClickListener(v->action.run());return b;}
    static String verdict(JSONObject app){String state=app.optString("state");return state.equals("same")?"Versión y huella verificadas":state.equals("version")?"Hay otra versión estable de la fuente":state.equals("bytes")?"Cambió el archivo de parches":state.equals("unknown")?"Versión igual; huella pública no disponible":state.equals("pending")?"Detectada en Morphe · Por preparar":"Publicación o fuente sin verificar";}
    private void render(){
        ScrollView scroll=null;for(android.view.ViewParent p=getParent();p!=null;p=p.getParent())if(p instanceof ScrollView){scroll=(ScrollView)p;break;}final ScrollView owner=scroll;final int y=scroll==null?0:scroll.getScrollY();removeAllViews();
        SharedPreferences p=SourceCatalog.prefs(getContext());String repo=AppCatalog.repository(getContext());boolean current=repo.equals(p.getString("repository","")),running=SourceCatalog.running(getContext());
        add(this,text("Solo las apps automatizadas. Las fuentes y tus parches elegidos se agrupan automáticamente, sin añadir otros nuevos.",14,false),0,12);
        Button check=button(running?"Comprobando fuentes…":"Comprobar fuentes",()->SourceCatalog.refresh(getContext(),true));check.setEnabled(!running);add(this,check,0,8);
        if(current&&p.contains("checked")){String date=java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT,java.text.DateFormat.SHORT).format(new Date(p.getLong("checked",0)));add(this,text("Última consulta: "+date+" · Puede haber cambios posteriores.",13,false),0,8);}
        if(current&&!p.getBoolean("success",true)){add(this,text("No se pudo completar la última consulta. Los datos anteriores pueden estar desactualizados.",14,false),0,8);add(this,button("Resolver conexión",()->TroubleshootingActivity.open(getContext(),p.getString("problem_topic","github"))),0,8);}
        if(!current||!p.getBoolean("connected",false))add(this,text("Conecta GitHub para consultar también las fuentes de tus automatizaciones.",14,false),0,8);
        try{
            JSONArray known=SourceCatalog.known(getContext());List<JSONObject> sources=new ArrayList<>();for(int i=0;i<known.length();i++)sources.add(known.getJSONObject(i));sources.sort((a,b)->{int order=a.optString("repository").compareToIgnoreCase(b.optString("repository"));return reverse?-order:order;});int shown=0;
            for(JSONObject source:sources){
                String address=source.getString("repository");JSONArray apps=source.getJSONArray("apps");StringBuilder searchable=new StringBuilder(address);for(int i=0;i<apps.length();i++)searchable.append(' ').append(apps.getJSONObject(i).optString("name")).append(' ').append(apps.getJSONObject(i).optString("package"));if(!filter.isEmpty()&&!searchable.toString().toLowerCase(Locale.ROOT).contains(filter))continue;shown++;
                MaterialCardView card=new MaterialCardView(getContext());card.setRadius(style.dp(24));card.setCardElevation(0);card.setCardBackgroundColor(style.card);card.setStrokeWidth(0);card.setContentPadding(style.dp(16),style.dp(16),style.dp(16),style.dp(12));LinearLayout body=new LinearLayout(getContext());body.setOrientation(VERTICAL);add(body,text(address,17,true),0,8);
                String latest=source.optString("latest");add(body,text(latest.isEmpty()?"Última estable: no se pudo comprobar":"Última estable: "+latest,15,false),0,8);
                int count=0;Set<String> versions=new LinkedHashSet<>();for(int i=0;i<apps.length();i++){JSONObject app=apps.getJSONObject(i);count+=app.getJSONArray("patches").length();JSONObject built=app.optJSONObject("built");if(built!=null&&!built.optString("version").isEmpty())versions.add(built.getString("version"));}
                add(body,text(apps.length()+(apps.length()==1?" app automática":" apps automáticas")+" · "+count+(count==1?" parche elegido":" parches elegidos"),13,false),0,8);
                if(!versions.isEmpty())add(body,text("En publicaciones: "+android.text.TextUtils.join(", ",versions),14,false),0,8);
                if(source.optInt("changed")>0)add(body,text(source.optInt("changed")+" publicaciones usan otra versión o archivo. El motor comprueba si cambia el APK.",14,false),0,8);
                if(source.optInt("unverified")>0)add(body,text(source.optInt("unverified")+" publicaciones sin verificación completa.",14,false),0,8);
                if(source.optInt("changed")==0&&source.optInt("unverified")==0)add(body,text("✓ Versiones y huellas de publicaciones verificadas",13,false),0,8);
                add(body,text("Ver parches y apps  ›",14,true),4,0);card.addView(body);card.setClickable(true);card.setFocusable(true);card.setContentDescription(address+", "+apps.length()+" apps, "+count+" parches elegidos");card.setOnClickListener(v->showApps(address,apps));add(this,card,0,8);
            }
            if(shown==0)add(this,text(filter.isEmpty()?"Cuando automatices una app, sus fuentes y parches elegidos aparecerán aquí. Las apps pausadas o por preparar quedan fuera.":"No hay fuentes con este filtro.",14,false),8,12);
        }catch(Exception unavailable){add(this,text("No se pudo mostrar el inventario. Vuelve a comprobar las fuentes.",14,false),8,8);}
        add(this,text("Se comparan las publicaciones de Flow. Comprueba el APK desde la ficha de cada app para confirmar lo instalado. Una fuente nueva puede producir el mismo APK. Esta consulta no compila ni actualiza la copia interna de Morphe.",13,false),4,16);
        if(owner!=null)post(()->owner.scrollTo(0,y));
    }
    private void showApps(String source,JSONArray apps){
        String[] labels=new String[apps.length()];for(int i=0;i<apps.length();i++){JSONObject app=apps.optJSONObject(i);JSONObject built=app.optJSONObject("built");labels[i]=app.optString("name",app.optString("package"))+"\n"+(built==null?"":built.optString("version")+" · ")+verdict(app);}
        new MaterialAlertDialogBuilder(getContext()).setTitle(source).setItems(labels,(d,which)->showPatches(source,apps.optJSONObject(which))).setNeutralButton("Abrir en Morphe",(d,w)->handoff.accept("https://github.com/"+source)).setNegativeButton("Cerrar",null).show();
    }
    private void showPatches(String source,JSONObject app){
        StringBuilder message=new StringBuilder("Selección guardada para la automatización. No es una lectura de los parches del APK instalado.\n\n");JSONObject built=app.optJSONObject("built");if(built!=null)message.append("Fuente en la publicación: ").append(built.optString("version")).append('\n');message.append(verdict(app)).append("\n\nParches elegidos:\n");JSONArray patches=app.optJSONArray("patches");for(int i=0;i<patches.length();i++)message.append("✓ ").append(patches.optString(i)).append('\n');
        new MaterialAlertDialogBuilder(getContext()).setTitle(app.optString("name",app.optString("package"))).setMessage(message.toString()).setPositiveButton("Estado real del APK",(d,w)->getContext().startActivity(new Intent(getContext(),PatchStateActivity.class).putExtra("file",app.optString("file")))).setNegativeButton("Cerrar",null).show();
    }

}
