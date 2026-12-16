package org.morpheflow.manager;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.app.Activity;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.graphics.Insets;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.DynamicColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import org.json.JSONArray;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

public final class MainActivity extends AppCompatActivity {
    private static final int CARD_GAP_DP = 8;
    private static final String PREFS = "manager_state";
    private static final String SOURCES_KEY = "patch_sources";
    private static final String FEEDS_KEY = "update_feeds";
    private static final String MORPHE_PACKAGE = "app.morphe.manager";
    private static final String OBTAINIUM_PACKAGE = "dev.imranr.obtainium";
    private static final String SHIZUKU_PACKAGE = "af.shizuku.plus.api";
    private static final String SHIZUKU_OFFICIAL_PACKAGE = "moe.shizuku.privileged.api";
    private LinearLayout sourceList;
    private LinearLayout feedList;
    private SharedPreferences preferences;
    private FlowStyle design;
    private LinearLayout page;
    private TextView githubBadge,automationBadge,bridgeBadge;
    private final SharedPreferences.OnSharedPreferenceChangeListener bridgeChanged=(p,k)->{if("state".equals(k)||"choices".equals(k))runOnUiThread(this::refreshBridgeBadge);};
    private int tab = 1;
    private String section = "";
    private String filter = "";
    private boolean reverseSort;
    private FlowBackground screenRoot;
    private android.widget.FrameLayout pageContainer;
    private LinearLayout activePage;
    private FlowBottomNavigation bottomNavigation;
    private androidx.dynamicanimation.animation.SpringAnimation pageMotion;
    private TextView sourceCountHeader;
    private final SharedPreferences.OnSharedPreferenceChangeListener sourceCountChanged=(p,k)->{if("sources".equals(k)||"repository".equals(k))runOnUiThread(()->{if(sourceCountHeader!=null){int count=SourceCatalog.known(this).length();sourceCountHeader.setText(count+(count==1?" fuente automática":" fuentes automáticas"));}});};
    private int renderedTab=-1;
    private boolean renderedMain;
    private final androidx.activity.OnBackPressedCallback backHandler = new androidx.activity.OnBackPressedCallback(false) {
        @Override public void handleOnBackPressed() {
            if(!section.isEmpty())section="";else {tab=1;filter="";}
            render();
        }
    };


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        FlowStyle.apply(this);
        super.onCreate(savedInstanceState);
        PatchReviewStore.schedule(this);
        preferences = getSharedPreferences(PREFS, MODE_PRIVATE);
        MorpheBridge.prefs(this).registerOnSharedPreferenceChangeListener(bridgeChanged);SourceCatalog.prefs(this).registerOnSharedPreferenceChangeListener(sourceCountChanged);
        getOnBackPressedDispatcher().addCallback(this,backHandler);
        if (savedInstanceState != null) {
            tab = savedInstanceState.getInt("tab",1);
            section = savedInstanceState.getString("section","");
            filter = savedInstanceState.getString("filter","");
        }
        if(getIntent().getBooleanExtra("show_apps",false)){tab=1;section="";filter="";getIntent().removeExtra("show_apps");}
        render();
    }
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);if(intent.getBooleanExtra("show_apps",false)){tab=1;section="";filter="";intent.removeExtra("show_apps");render();}}

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putInt("tab",tab); state.putString("section",section); state.putString("filter",filter);
        super.onSaveInstanceState(state);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (preferences != null) { refreshSources(); refreshFeeds(); refreshGitHubBadge(); refreshAutomationBadge(); refreshBridgeBadge(); MorpheBridge.refreshInBackground(this); AppCatalog.refresh(this,false); }
    }

    private void render() {
        design = new FlowStyle(this);
        backHandler.setEnabled(!section.isEmpty() || tab != 1);
        sourceCountHeader=null;sourceList = null; feedList = null; githubBadge = null; automationBadge = null; bridgeBadge=null;
        if(screenRoot==null){
            screenRoot=new FlowBackground(this,design);
            WindowInsetsCompat currentInsets=ViewCompat.getRootWindowInsets(getWindow().getDecorView());
            if(currentInsets!=null){Insets bars=currentInsets.getInsets(WindowInsetsCompat.Type.systemBars()|WindowInsetsCompat.Type.displayCutout());screenRoot.setPadding(bars.left,bars.top,bars.right,bars.bottom);}
            ViewCompat.setOnApplyWindowInsetsListener(screenRoot,(v,insets)->{
                Insets bars=insets.getInsets(WindowInsetsCompat.Type.systemBars()|WindowInsetsCompat.Type.displayCutout());
                v.setPadding(bars.left,bars.top,bars.right,bars.bottom);return insets;
            });
            LinearLayout shell=column();screenRoot.addView(shell,new android.widget.FrameLayout.LayoutParams(-1,-1));
            pageContainer=new android.widget.FrameLayout(this);shell.addView(pageContainer,new LinearLayout.LayoutParams(-1,0,1));
            bottomNavigation=new FlowBottomNavigation(this,design,target->{
                if(target==tab&&section.isEmpty())return;
                tab=target;filter="";section="";render();
            });
            LinearLayout.LayoutParams pos=new LinearLayout.LayoutParams(-1,dp(64));
            int navMargin=dp(Math.min(60,Math.max(24,(getResources().getDisplayMetrics().widthPixels/getResources().getDisplayMetrics().density-300)/2)));
            pos.setMargins(navMargin,dp(10),navMargin,dp(12));shell.addView(bottomNavigation,pos);
            setContentView(screenRoot);screenRoot.post(()->ViewCompat.requestApplyInsets(screenRoot));
        }
        screenRoot.updateStyle(design);
        LinearLayout content=column();
        LinearLayout toolbar=new LinearLayout(this);toolbar.setGravity(Gravity.CENTER_VERTICAL);toolbar.setPadding(dp(16),dp(8),dp(16),dp(8));
        if(!section.isEmpty()) toolbar.addView(iconButton("back","Atrás",v->{section="";render();}),new LinearLayout.LayoutParams(dp(48),dp(48)));
        String title=!section.isEmpty()?section:tab==0?"Fuentes":tab==1?"MorpheFlow":"Ajustes";
        boolean sourcesHeader=tab==0&&section.isEmpty();
        TextView titleView=tab==1&&section.isEmpty()?new FlowWordmark(this):text(title,26,design.ink,true);titleView.setTextColor(design.ink);titleView.setMaxLines(1);
        androidx.core.widget.TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(titleView,18,26,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        if(sourcesHeader){
            toolbar.setPadding(dp(16),dp(16),dp(16),dp(16));LinearLayout titles=column();androidx.core.widget.TextViewCompat.setAutoSizeTextTypeWithDefaults(titleView,0);float sourceScale=getSharedPreferences("appearance",0).getFloat("scale",1);titleView.setTextSize(26*sourceScale);titleView.setIncludeFontPadding(false);titles.addView(titleView,new LinearLayout.LayoutParams(-1,dp(32*sourceScale)));int count=SourceCatalog.known(this).length();TextView countView=text(count+(count==1?" fuente automática":" fuentes automáticas"),14,design.muted,false);sourceCountHeader=countView;countView.setIncludeFontPadding(false);titles.addView(countView,new LinearLayout.LayoutParams(-1,dp(20*sourceScale)));toolbar.addView(titles,new LinearLayout.LayoutParams(0,-2,1));
        }else toolbar.addView(titleView,new LinearLayout.LayoutParams(0,dp(64),1));
        LinearLayout.LayoutParams searchParams=new LinearLayout.LayoutParams(dp(44),dp(44));searchParams.setMarginStart(dp(6));
        if(!sourcesHeader)toolbar.addView(iconButton("search",tab==2?"Buscar ajustes":"Buscar",v->search()),searchParams);
        if(tab<2 && section.isEmpty()) {
            LinearLayout.LayoutParams sortParams=new LinearLayout.LayoutParams(dp(sourcesHeader?40:44),dp(sourcesHeader?40:44));sortParams.setMarginStart(dp(sourcesHeader?8:6));
            toolbar.addView(iconButton("sort","Ordenar",v->{reverseSort=!reverseSort;render();}),sortParams);
            LinearLayout.LayoutParams addParams=new LinearLayout.LayoutParams(dp(sourcesHeader?40:44),dp(sourcesHeader?40:44));addParams.setMarginStart(dp(sourcesHeader?8:6));
            toolbar.addView(iconButton("add",tab==0?"Añadir fuente":"Añadir aplicación",v->{if(tab==0)showAddSourceDialog();else new MaterialAlertDialogBuilder(this).setTitle("Tus aplicaciones").setItems(new String[]{"Parchear en Morphe","Comprobar ahora","Configurar conexión con Morphe"},(d,w)->{if(w==0)openMorphe();else if(w==1){MorpheBridge.refreshInBackground(this);AppCatalog.refresh(this,true);}else startActivity(new Intent(this,MorpheBridgeActivity.class));}).show();}),addParams);
        }
        if(sourcesHeader){LinearLayout.LayoutParams searchLast=new LinearLayout.LayoutParams(dp(40),dp(40));searchLast.setMarginStart(dp(8));toolbar.addView(iconButton("search","Buscar fuentes y parches",v->search()),searchLast);}
        content.addView(toolbar);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setClipToPadding(false);scroll.setOnScrollChangeListener((v,x,y,oldX,oldY)->screenRoot.setScrollOffset(y));
        page=column();page.setPadding(dp(16),dp(8),dp(16),dp(24));scroll.addView(page);content.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        if(tab==0) sourcesPage(); else if(tab==1) appsPage(); else settingsPage();
        if(!filter.isEmpty()) { TextView active=text("Filtro: "+filter+" · toca para borrar",14,design.accent,false);active.setPadding(dp(8),dp(12),0,dp(12));active.setOnClickListener(v->{filter="";render();});page.addView(active,0); }
        boolean animate=renderedTab>=0&&renderedTab!=tab&&renderedMain&&section.isEmpty()&&android.animation.ValueAnimator.areAnimatorsEnabled();
        bottomNavigation.updateStyle(design);bottomNavigation.setVisibility(section.isEmpty()?View.VISIBLE:View.GONE);
        showPage(content,animate,Integer.compare(tab,renderedTab));
        if(!animate)bottomNavigation.select(tab,false);
        renderedTab=tab;renderedMain=section.isEmpty();
        refreshSources();refreshFeeds();
    }

    private void showPage(LinearLayout incoming,boolean animate,int direction){
        if(pageMotion!=null){pageMotion.cancel();pageMotion=null;}
        LinearLayout outgoing=activePage;
        pageContainer.removeAllViews();
        int width=pageContainer.getWidth();
        if(!animate||outgoing==null||width==0){
            incoming.setTranslationX(0);pageContainer.addView(incoming,new android.widget.FrameLayout.LayoutParams(-1,-1));activePage=incoming;return;
        }
        outgoing.setTranslationX(0);pageContainer.addView(outgoing,new android.widget.FrameLayout.LayoutParams(-1,-1));
        incoming.setTranslationX(direction*width);pageContainer.addView(incoming,new android.widget.FrameLayout.LayoutParams(-1,-1));activePage=incoming;
        final int target=tab;final boolean[] selected={false};
        pageMotion=new androidx.dynamicanimation.animation.SpringAnimation(incoming,androidx.dynamicanimation.animation.DynamicAnimation.TRANSLATION_X,0);
        pageMotion.setSpring(new androidx.dynamicanimation.animation.SpringForce(0).setStiffness(1500f).setDampingRatio(1f));
        pageMotion.addUpdateListener((a,value,velocity)->{
            outgoing.setTranslationX(value-direction*width);
            if(!selected[0]&&Math.abs(value)<=width/2f){selected[0]=true;bottomNavigation.select(target,true);}
        });
        pageMotion.addEndListener((a,canceled,value,velocity)->{
            pageContainer.removeView(outgoing);
            incoming.setTranslationX(0);
            if(!canceled&&!selected[0])bottomNavigation.select(target,true);
        });
        pageMotion.start();
    }

    @Override protected void onStop(){
        if(pageMotion!=null){pageMotion.cancel();pageMotion=null;}
        if(bottomNavigation!=null)bottomNavigation.select(tab,false);
        super.onStop();
    }

    private View iconButton(String icon,String label,View.OnClickListener action) {
        android.widget.ImageButton b=new android.widget.ImageButton(this);b.setImageDrawable(design.icon(icon,design.ink));b.setContentDescription(label);b.setPadding(dp(tab==0?8:10),dp(tab==0?8:10),dp(tab==0?8:10),dp(tab==0?8:10));if(tab==0&&section.isEmpty()&&icon.equals("add")){b.setImageDrawable(design.icon(icon,design.surface));b.setBackground(design.shape(design.selection,40,false));}else b.setBackground(design.shape(design.card,40,false));b.setOnClickListener(action);return b;
    }
    private void heading(String label,String icon) {
        if(!matches(label) && tab==2 && !filter.isEmpty())return;
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(16),dp(22),dp(8),dp(14));
        android.widget.ImageView image=new android.widget.ImageView(this);image.setImageDrawable(design.icon(icon,design.ink));row.addView(image,new LinearLayout.LayoutParams(dp(24),dp(24)));
        TextView t=text(label,16,design.muted,true);LinearLayout.LayoutParams titleParams=new LinearLayout.LayoutParams(0,-2,1);titleParams.setMarginStart(dp(12));row.addView(t,titleParams);page.addView(row);
    }
    private void setting(String label,String detail,String icon,Runnable action) {
        if(tab==2 && !filter.isEmpty() && !matches(label+" "+detail))return;
        MaterialCardView card=card();LinearLayout body=new LinearLayout(this);body.setGravity(Gravity.CENTER_VERTICAL);body.setMinimumHeight(dp(64));
        android.widget.ImageView image=new android.widget.ImageView(this);image.setImageDrawable(design.icon(icon,design.ink));body.addView(image,new LinearLayout.LayoutParams(dp(24),dp(24)));
        LinearLayout labels=column();labels.setPadding(dp(16),0,dp(8),0);labels.addView(text(label,16,design.ink,true));
        if(!detail.isEmpty())labels.addView(text(detail,14,design.muted,false),margin(0,6,0,0));
        if("Automatizar mis apps".equals(label)){automationBadge=text("",13,design.muted,false);labels.addView(automationBadge,margin(0,8,0,0));refreshAutomationBadge();}
        if("Conectar Morphe".equals(label)){bridgeBadge=text("",13,design.muted,false);labels.addView(bridgeBadge,margin(0,8,0,0));refreshBridgeBadge();}
        if("GitHub y compilaciones".equals(label)){githubBadge=text("",13,design.muted,false);labels.addView(githubBadge,margin(0,8,0,0));refreshGitHubBadge();}
        body.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
        android.widget.ImageView next=new android.widget.ImageView(this);next.setImageDrawable(design.icon("chevron",design.ink));body.addView(next,new LinearLayout.LayoutParams(dp(20),dp(20)));
        card.addView(body);card.setClickable(true);card.setFocusable(true);card.setOnClickListener(v->action.run());page.addView(card,cardSpacing());
    }
    private void refreshAutomationBadge(){
        if(automationBadge==null)return;
        String repo=preferences.getString("github_repository","");
        if(!repo.equals(preferences.getString("automation_snapshot_repository",""))||!preferences.contains("automation_snapshot_at")){automationBadge.setText("○ Consulta tus apps para verificar el estado");return;}
        boolean success=preferences.getBoolean("automation_snapshot_success",false);
        String date=java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT,java.text.DateFormat.SHORT).format(new java.util.Date(preferences.getLong("automation_snapshot_at",0)));
        automationBadge.setText(success?"✓ "+preferences.getInt("automation_snapshot_enabled",0)+" de "+preferences.getInt("automation_snapshot_total",0)+" apps seleccionadas\nÚltima consulta: "+date:"✕ No se pudo comprobar el estado\nÚltimo intento: "+date);
        boolean dark=(getResources().getConfiguration().uiMode & 48)==32;
        automationBadge.setTextColor(success?(dark?0xFFAFE2B1:0xFF216B2C):(dark?0xFFFFB4AB:0xFFB3261E));
    }
    private void refreshBridgeBadge(){if(bridgeBadge!=null){bridgeBadge.setText(MorpheBridge.label(this));bridgeBadge.setTextColor(MorpheBridge.color(this));}}
    @Override protected void onDestroy(){SourceCatalog.prefs(this).unregisterOnSharedPreferenceChangeListener(sourceCountChanged);MorpheBridge.prefs(this).unregisterOnSharedPreferenceChangeListener(bridgeChanged);super.onDestroy();}
    private void refreshGitHubBadge() {
        if(githubBadge==null)return;
        ConnectionState connection=new ConnectionState(this);
        String repository=preferences.getString("github_repository","");
        boolean dark=(getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)==android.content.res.Configuration.UI_MODE_NIGHT_YES;
        githubBadge.setText(connection.label(repository));githubBadge.setTextColor(connection.color(repository,dark));
    }
    private void toggle(String label,String detail,String key,boolean defaultValue) {
        if(tab==2 && !filter.isEmpty() && !matches(label+" "+detail))return;
        com.google.android.material.materialswitch.MaterialSwitch control=new com.google.android.material.materialswitch.MaterialSwitch(this);
        control.setText(label+"\n"+detail);control.setTextColor(design.ink);control.setTextSize(15);control.setPadding(dp(18),dp(16),dp(18),dp(16));control.setBackground(design.shape(design.card,20,true));
        control.setChecked(getSharedPreferences("appearance",0).getBoolean(key,defaultValue));control.setOnCheckedChangeListener((b,value)->{getSharedPreferences("appearance",0).edit().putBoolean(key,value).apply();if(key.equals("mono"))recreate();else render();});page.addView(control,cardSpacing());
    }
    private boolean matches(String value) {return filter.isEmpty()||value.toLowerCase(java.util.Locale.ROOT).contains(filter.toLowerCase(java.util.Locale.ROOT));}
    private void search() {
        TextInputEditText field=new TextInputEditText(this);field.setSingleLine(true);field.setText(filter);field.setHint(tab==2?"Nombre del ajuste":"Nombre o dirección");
        LinearLayout box=column();box.setPadding(dp(24),dp(8),dp(24),0);box.addView(field,matchWrap());
        new MaterialAlertDialogBuilder(this).setTitle("Buscar").setView(box).setNegativeButton("Cancelar",null).setNeutralButton("Borrar",(d,w)->{filter="";render();}).setPositiveButton("Buscar",(d,w)->{filter=field.getText()==null?"":field.getText().toString().trim();render();}).show();
    }
    private void sourcesPage() {
        page.addView(new SourcesDashboard(this,filter,reverseSort,this::openSourceInMorphe),matchWrap());
        if(!loadSources().isEmpty()){
            TextView saved=text("Fuentes guardadas a mano  ›",14,design.muted,true);saved.setPadding(dp(8),dp(12),dp(8),dp(12));LinearLayout manual=column();manual.setVisibility(View.GONE);sourceList=column();manual.addView(sourceList);saved.setOnClickListener(v->manual.setVisibility(manual.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE));page.addView(saved);page.addView(manual);
        }
    }
    private void appsPage() {
        if(preferences.getString("github_repository","").isEmpty())setting("Primeros pasos","Prepara tu automatización paso a paso","info",()->startActivity(new Intent(this,BootstrapActivity.class)));
        page.addView(new AppsDashboard(this,filter,reverseSort),matchWrap());
    }
    private void feedsPage(){
        heading("Enlaces de actualización","download");
        feedList=column();page.addView(feedList,margin(0,0,0,12));
        setting("Añadir enlace de actualización","Una publicación de MorpheFlow para Obtainium","add",()->showAddFeedDialog());
        setting("Importar configuración","Selecciona un archivo de MorpheFlow u Obtainium","download",()->pickFile(40));
    }
    private String appVersion(){try{return getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(PackageManager.NameNotFoundException e){return "sin información";}}
    private void submenu(String name) {section=name;filter="";render();}
    private void settingsPage() {
        switch(section) {
            case "Apariencia":
                heading("Pantalla","theme");
                setting("Escala de la interfaz",Math.round(getSharedPreferences("appearance",0).getFloat("scale",1f)*100)+"%","apps",()->new MaterialAlertDialogBuilder(this).setTitle("Escala de la interfaz").setItems(new String[]{"90%","100%","110%","120%"},(d,w)->{getSharedPreferences("appearance",0).edit().putFloat("scale",new float[]{.9f,1f,1.1f,1.2f}[w]).apply();render();}).show());
                heading("Tema","theme");
                int theme=getSharedPreferences("appearance",0).getInt("theme",0);
                setting("Modo del tema",new String[]{"Sistema","Claro","Oscuro"}[theme],"theme",()->new MaterialAlertDialogBuilder(this).setTitle("Modo del tema").setSingleChoiceItems(new String[]{"Sistema","Claro","Oscuro"},theme,(d,w)->{getSharedPreferences("appearance",0).edit().putInt("theme",w).apply();d.dismiss();FlowStyle.apply(this);recreate();}).setNegativeButton("Cancelar",null).show());
                toggle("Monocromático","Colores neutros en tarjetas y controles","mono",true);
                toggle("Negro puro","Fondo negro en el tema oscuro","black",false);
                heading("Efectos","theme");
                int background=getSharedPreferences("appearance",0).getInt("background_style",0);
                setting("Estilo del fondo",new String[]{"Círculos","Anillos","Sin formas"}[background],"theme",()->new MaterialAlertDialogBuilder(this).setTitle("Estilo del fondo").setSingleChoiceItems(new String[]{"Círculos","Anillos","Sin formas"},background,(d,w)->{getSharedPreferences("appearance",0).edit().putInt("background_style",w).apply();d.dismiss();render();}).setNegativeButton("Cancelar",null).show());
                setting("Velocidad del fondo","Movimiento suave y adaptable","theme",()->new MaterialAlertDialogBuilder(this).setTitle("Velocidad del fondo").setItems(new String[]{"Lenta","Normal","Rápida"},(d,w)->{getSharedPreferences("appearance",0).edit().putFloat("background_speed",new float[]{.5f,1f,1.5f}[w]).apply();render();}).show());
                setting("Intensidad del fondo","Ajusta la visibilidad de las formas","theme",()->new MaterialAlertDialogBuilder(this).setTitle("Intensidad del fondo").setItems(new String[]{"Sutil, como Morphe","Media","Marcada"},(d,w)->{getSharedPreferences("appearance",0).edit().putFloat("background_strength",new float[]{1f,1.6f,2.3f}[w]).apply();render();}).show());
                toggle("Contornos","Bordes visibles en las tarjetas","outlines",true);
                toggle("Fondo con formas","Círculos suaves detrás del contenido","circles",true);
                toggle("Movimiento del fondo","Animación suave de las formas","motion",true);
                toggle("Paralaje","Las formas siguen la inclinación y el desplazamiento","parallax",true);
                break;
            case "Notificaciones":
                heading("Notificaciones del sistema","info");
                setting("Revisión de actualizaciones","Consultar cambios de parches y gestionar los avisos","download",()->startActivity(new Intent(this,PatchReviewActivity.class)));
                setting("MorpheFlow Manager","Abrir ajustes de Android para esta app","settings",()->notificationSettings(getPackageName()));
                setting("Obtainium","Avisos de comprobación e instalación","apps",()->notificationSettings(OBTAINIUM_PACKAGE));
                setting("Shizuku","Avisos del servicio privilegiado","settings",()->notificationSettings(isInstalled(SHIZUKU_PACKAGE)?SHIZUKU_PACKAGE:SHIZUKU_OFFICIAL_PACKAGE));break;
            case "Instalación":
                heading("Gestores","download");
                setting("Obtainium oficial",isInstalled(OBTAINIUM_PACKAGE)?"Instalado · "+installedVersion(OBTAINIUM_PACKAGE):"No detectado","download",()->openObtainium());
                setting("Shizuku+ / Shizuku","Revisar el servicio y los permisos en su gestor","settings",()->openShizuku());
                setting("Ajustes de Obtainium en Android","Permisos y opciones de la aplicación","settings",()->appSettings(OBTAINIUM_PACKAGE));
                page.addView(text("La instalación y su autorización se gestionan desde Obtainium y Shizuku. Detectar el paquete no confirma que el servicio esté iniciado.",14,design.muted,false),margin(12,16,12,0));break;
            case "Parcheo":
                heading("Morphe Manager","sources");
                setting("Opciones de parches","Abre Morphe para revisar selecciones y compatibilidad","settings",()->openMorphe());
                setting("Fuentes de parches","Gestionar las fuentes guardadas en este gestor","sources",()->{tab=0;section="";render();});
                setting("Compilaciones de GitHub","Consultar el trabajo remoto","cloud",()->startActivity(new Intent(this,GitHubActivity.class)));break;
            case "Copias de seguridad":
                heading("Configuración local","download");
                setting("Exportar configuración","Fuentes, enlaces y selecciones; sin credenciales","download",()->{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("application/json");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_TITLE,"morpheflow-manager.json");startActivityForResult(i,41);});
                setting("Importar configuración","Combina fuentes y feeds sin borrar los actuales","sources",()->pickFile(42));break;
            case "Enlaces de actualización":feedsPage();break;
            case "Conexiones":
                heading("Morphe","sources");
                setting("Conectar Morphe","Una carpeta compartida; después se detectan las selecciones","sources",()->startActivity(new Intent(this,MorpheBridgeActivity.class)));
                setting("Importar selecciones manualmente","Alternativa si no utilizas la carpeta de copias","download",()->startActivity(new Intent(this,AutomationActivity.class)));
                heading("Automatización en la nube","cloud");
                setting("Comprobaciones automáticas","Respaldo desde el móvil si GitHub deja de iniciarlas","cloud",()->startActivity(new Intent(this,AutomaticChecksActivity.class)));
                setting("GitHub y compilaciones","Repositorio, acceso y resultados","cloud",()->startActivity(new Intent(this,GitHubActivity.class)));
                setting("Preparación inicial","Preparar el motor y la firma una sola vez","info",()->startActivity(new Intent(this,BootstrapActivity.class)));
                heading("Instalación","download");
                setting("Obtainium oficial","Recibir e instalar las publicaciones","download",()->openObtainium());
                setting("Shizuku+ / Shizuku","Consultar el servicio y sus permisos","settings",()->openShizuku());break;
            case "Acerca de":
                heading("MorpheFlow Manager","info");
                page.addView(text("Versión "+appVersion()+" · aplicación independiente de código abierto. Interfaz propia inspirada en la navegación de Morphe. Sin afiliación con Morphe, MorpheFlow, Obtainium ni Shizuku.",16,design.ink,false),margin(12,0,12,16));
                setting("Morphe Manager","Proyecto de referencia · GPL-3.0","sources",()->openWeb("https://github.com/MorpheApp/morphe-manager"));
                setting("MorpheFlow","Automatización de compilaciones","cloud",()->openWeb("https://github.com/wiwek13/morpheflow-portal"));
                setting("Obtainium","Actualizaciones desde las fuentes originales","download",()->openWeb("https://github.com/ImranR98/Obtainium"));break;
            default:
                heading("General","settings");
                setting("Apariencia","Cómo se ve MorpheFlow Manager","theme",()->submenu("Apariencia"));
                setting("Notificaciones","Cómo te mantienen informado los gestores","info",()->submenu("Notificaciones"));
                heading("Parcheo","sources");
                setting("Opciones de parches","Selecciones y fuentes en Morphe","settings",()->submenu("Parcheo"));
                setting("Instalación","Obtainium y Shizuku","download",()->submenu("Instalación"));
                heading("Actualizaciones","download");
                setting("Revisión de actualizaciones","Bandeja de candidatos con cambios de parches","download",()->startActivity(new Intent(this,PatchReviewActivity.class)));
                setting("Conexiones","Morphe, GitHub, Obtainium y firma","cloud",()->submenu("Conexiones"));
                setting("Cómo se sincroniza","Selecciones, parches e instalación al día","sources",()->TroubleshootingActivity.open(this,"updates"));
                setting("Problemas y soluciones","Ayuda paso a paso para conectar y automatizar","info",()->TroubleshootingActivity.open(this,null));
                heading("Datos","sources");
                setting("Copias de seguridad","Importar o exportar la configuración local","download",()->submenu("Copias de seguridad"));
                setting("Enlaces de actualización","Importación y enlaces avanzados de Obtainium","download",()->submenu("Enlaces de actualización"));
                setting("Acerca de","Versión, privacidad y proyectos relacionados","info",()->submenu("Acerca de"));
        }
    }
    private void pickFile(int code) {Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,code);}
    private void notificationSettings(String pkg) {try{startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,pkg));}catch(ActivityNotFoundException e){appSettings(pkg);}}
    private void appSettings(String pkg) {try{startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+pkg)));}catch(ActivityNotFoundException e){Toast.makeText(this,"Ajustes no disponibles",Toast.LENGTH_SHORT).show();}}

    private void addToolCard(LinearLayout parent, String name, String detail, String packageName, String buttonLabel, View.OnClickListener action) {
        MaterialCardView c = card();
        LinearLayout body = column();
        LinearLayout heading = new LinearLayout(this);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.addView(text(name, 17, 0xFF211F26, true), new LinearLayout.LayoutParams(0, -2, 1));
        boolean installed = isInstalled(packageName);
        TextView chip = text(installed ? "✓ Instalada" : "✕ No instalada", 11, installed ? ((getResources().getConfiguration().uiMode & 48)==32?0xFFAFE2B1:0xFF216B2C) : ((getResources().getConfiguration().uiMode & 48)==32?0xFFFFB4AB:0xFFB3261E), true);
        heading.addView(chip);
        body.addView(heading);
        body.addView(text(detail + (installed ? " · v" + installedVersion(packageName) : ""), 13, 0xFF625B71, false), margin(0, 5, 0, 8));
        Button button = new com.google.android.material.button.MaterialButton(this);
        button.setText(buttonLabel);
        button.setGravity(Gravity.CENTER); button.setMinHeight(dp(48)); button.setPadding(dp(12),dp(8),dp(12),dp(8));
        button.setEnabled(installed || packageName == null);
        button.setOnClickListener(action);
        body.addView(button, matchWrap());
        c.addView(body);
        parent.addView(c, cardSpacing());
    }

    private void showAddSourceDialog() {
        TextInputLayout inputLayout = new TextInputLayout(this);
        inputLayout.setHint("https://github.com/autor/repositorio");
        TextInputEditText input = new TextInputEditText(inputLayout.getContext());
        input.setSingleLine(true);
        inputLayout.addView(input);
        int inset = dp(24);
        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setPadding(inset, dp(8), inset, 0);
        wrapper.addView(inputLayout, matchWrap());
        new MaterialAlertDialogBuilder(this)
                .setTitle("Añadir fuente de parches")
                .setMessage("Acepta repositorios GitHub/GitLab o una URL directa a un manifiesto JSON.")
                .setView(wrapper)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Guardar", (dialog, which) -> {
                    String value = input.getText() == null ? "" : input.getText().toString().trim();
                    String normalized = normalizeSource(value);
                    if (normalized == null) {
                        Toast.makeText(this, "URL no válida. Usa GitHub, GitLab o un manifiesto .json", Toast.LENGTH_LONG).show();
                        return;
                    }
                    List<String> sources = loadSources();
                    if (sources.contains(normalized)) {
                        Toast.makeText(this, "Esa fuente ya está guardada", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    sources.add(normalized);
                    saveSources(sources);
                    refreshSources();
                    offerHandoff(normalized);
                }).show();
    }

    private void showAddFeedDialog() {
        TextInputLayout inputLayout = new TextInputLayout(this);
        inputLayout.setHint("https://github.com/usuario/app o obtainium://app/...");
        TextInputEditText input = new TextInputEditText(inputLayout.getContext());
        input.setSingleLine(true);
        inputLayout.addView(input);
        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setPadding(dp(24), dp(8), dp(24), 0);
        wrapper.addView(inputLayout, matchWrap());
        new MaterialAlertDialogBuilder(this)
                .setTitle("Añadir actualización a Obtainium")
                .setMessage("Pega un enlace de app o de configuración de Obtainium. Obtener el enlace del feed desde MorpheFlow y confirmarlo en Obtainium son pasos separados.")
                .setView(wrapper)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Guardar", (dialog, which) -> {
                    String value = input.getText() == null ? "" : input.getText().toString().trim();
                    String normalized = normalizeFeed(value);
                    if (normalized == null) {
                        Toast.makeText(this, "Usa un enlace HTTPS o un enlace obtainium://app, apps o add", Toast.LENGTH_LONG).show();
                        return;
                    }
                    List<String> feeds = loadFeeds();
                    if (feeds.contains(normalized)) {
                        Toast.makeText(this, "Ese enlace ya está guardado", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    feeds.add(normalized);
                    saveFeeds(feeds);
                    refreshFeeds();
                    openFeedInObtainium(normalized);
                }).show();
    }

    static String normalizeFeed(String raw) { return IntegrationLinks.normalizeFeed(raw); }

    private String feedLabel(String feed) {
        try {
            Uri uri = Uri.parse(feed);
            if ("obtainium".equalsIgnoreCase(uri.getScheme()) && "app".equals(uri.getHost())) {
                org.json.JSONObject app = new org.json.JSONObject(uri.getPath().substring(1));
                return app.optString("name", app.getString("id")) + "\n" + app.getString("id");
            }
            if ("obtainium".equalsIgnoreCase(uri.getScheme()) && "apps".equals(uri.getHost()))
                return "Configuración de " + new JSONArray(uri.getPath().substring(1)).length() + " apps";
            return feed;
        } catch (Exception e) { return "Configuración de Obtainium"; }
    }

    private void refreshFeeds() {
        if (feedList == null) return;
        feedList.removeAllViews();
        List<String> feeds = loadFeeds();
        if (feeds.isEmpty()) {
            feedList.addView(text("No has guardado enlaces de actualización.", 13, 0xFF79747E, false), margin(8, 12, 8, 24));
            return;
        }
        java.util.Collections.sort(feeds); if(reverseSort)java.util.Collections.reverse(feeds);
        for (String feed : feeds) {
            if(!matches(feedLabel(feed)))continue;
            MaterialCardView c = card();
            LinearLayout body = column();
            body.addView(text(feedLabel(feed), 15, 0xFF211F26, true));
            LinearLayout actions = new LinearLayout(this);
            Button open = new com.google.android.material.button.MaterialButton(this);
            open.setText("Abrir en Obtainium");
            open.setOnClickListener(v -> openFeedInObtainium(feed));
            actions.addView(open, new LinearLayout.LayoutParams(0, -2, 1));
            Button remove = new com.google.android.material.button.MaterialButton(this);
            remove.setText("Quitar");
            remove.setOnClickListener(v -> {
                List<String> updated = loadFeeds();
                updated.remove(feed);
                saveFeeds(updated);
                refreshFeeds();
            });
            actions.addView(remove, new LinearLayout.LayoutParams(0, -2, 1));
            body.addView(actions, margin(0, 4, 0, 0));
            c.addView(body);
            feedList.addView(c, cardSpacing());
        }
    }

    static String normalizeSource(String raw) { return IntegrationLinks.normalizeSource(raw); }

    private void offerHandoff(String source) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Fuente guardada")
                .setMessage("Añade solo fuentes en las que confíes: sus parches pueden cambiar el comportamiento de las aplicaciones. Morphe te pedirá confirmar antes de incorporar una fuente.")
                .setNegativeButton("Más tarde", null)
                .setPositiveButton("Abrir en Morphe", (d, w) -> openSourceInMorphe(source))
                .show();
    }

    private void refreshSources() {
        if (sourceList == null) return;
        sourceList.removeAllViews();
        List<String> sources = loadSources();
        if (sources.isEmpty()) {
            sourceList.addView(text("Todavía no hay fuentes guardadas.", 13, 0xFF79747E, false), margin(8, 12, 8, 24));
            return;
        }
        java.util.Collections.sort(sources); if(reverseSort)java.util.Collections.reverse(sources);
        for (String source : sources) {
            if(!matches(source))continue;
            MaterialCardView c = card();
            LinearLayout body = column();
            TextView address = text(source, 13, 0xFF211F26, true);
            body.addView(address);
            LinearLayout actions = new LinearLayout(this);
            Button morphe = new com.google.android.material.button.MaterialButton(this);
            morphe.setText("Morphe");
            morphe.setOnClickListener(v -> openSourceInMorphe(source));
            actions.addView(morphe, new LinearLayout.LayoutParams(0, -2, 1));
            Button remove = new com.google.android.material.button.MaterialButton(this);
            remove.setText("Quitar");
            remove.setOnClickListener(v -> {
                List<String> updated = loadSources();
                updated.remove(source);
                saveSources(updated);
                refreshSources();
            });
            actions.addView(remove, new LinearLayout.LayoutParams(0, -2, 1));
            body.addView(actions, margin(0, 4, 0, 0));
            c.addView(body);
            sourceList.addView(c, cardSpacing());
        }
    }

    private List<String> loadSources() {
        List<String> result = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(preferences.getString(SOURCES_KEY, "[]"));
            for (int i = 0; i < array.length(); i++) result.add(array.getString(i));
        } catch (Exception ignored) {}
        return result;
    }

    private void saveSources(List<String> sources) {
        JSONArray array = new JSONArray();
        for (String source : sources) array.put(source);
        preferences.edit().putString(SOURCES_KEY, array.toString()).apply();
    }

    private List<String> loadFeeds() {
        List<String> result = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(preferences.getString(FEEDS_KEY, "[]"));
            for (int i = 0; i < array.length(); i++) result.add(array.getString(i));
        } catch (Exception ignored) {}
        return result;
    }

    private void saveFeeds(List<String> feeds) {
        JSONArray array = new JSONArray();
        for (String feed : feeds) array.put(feed);
        preferences.edit().putString(FEEDS_KEY, array.toString()).apply();
    }

    private void openSourceInMorphe(String source) {
        Uri uri;
        if ("morphe.software".equals(Uri.parse(source).getHost()) && "/add-source".equals(Uri.parse(source).getPath())) {
            uri = Uri.parse(source);
        } else if (source.matches("https://(www\\.)?github\\.com/[^/]+/[^/]+/?")) {
            String[] parts = Uri.parse(source).getPath().replaceAll("^/|/$", "").split("/");
            uri = Uri.parse("https://morphe.software/add-source?github=" + Uri.encode(parts[0] + "/" + parts[1]));
        } else if (source.matches("https://(www\\.)?gitlab\\.com/.+")) {
            String path = Uri.parse(source).getPath().replaceAll("^/|/$", "");
            uri = Uri.parse("https://morphe.software/add-source?gitlab=" + Uri.encode(path));
        } else {
            shareSource(source);
            return;
        }
        launchUri(uri, MORPHE_PACKAGE, "No se pudo abrir Morphe; la fuente sigue guardada.");
    }

    private void shareSource(String source) {
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_TEXT, source);
        Intent chooser = Intent.createChooser(send, "Enviar fuente");
        try {
            startActivity(chooser);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "No hay una aplicación disponible para compartir la fuente", Toast.LENGTH_LONG).show();
        }
    }

    private void openMorphe() { launchPackage(MORPHE_PACKAGE); }
    private void openObtainium() { launchPackage(OBTAINIUM_PACKAGE); }
    private void openFeedInObtainium(String feed) {
        if (!isInstalled(OBTAINIUM_PACKAGE)) {
            Toast.makeText(this, "Obtainium no aparece instalado", Toast.LENGTH_LONG).show();
            return;
        }
        Uri uri;
        if ("obtainium".equalsIgnoreCase(Uri.parse(feed).getScheme())) {
            uri = Uri.parse(feed);
        } else {
            uri = Uri.parse("obtainium://add").buildUpon().appendQueryParameter("url", feed).build();
        }
        launchUri(uri, OBTAINIUM_PACKAGE, "No se pudo abrir el enlace en Obtainium.");
    }
    private void openShizuku() {
        String target = isInstalled(SHIZUKU_PACKAGE) ? SHIZUKU_PACKAGE : SHIZUKU_OFFICIAL_PACKAGE;
        launchPackage(target);
    }

    private void launchPackage(String packageName) {
        Intent launch = getPackageManager().getLaunchIntentForPackage(packageName);
        if (launch == null) {
            Toast.makeText(this, "La aplicación no tiene una pantalla de inicio disponible", Toast.LENGTH_SHORT).show();
            return;
        }
        try { startActivity(launch); }
        catch (ActivityNotFoundException e) { Toast.makeText(this, "No se pudo abrir la aplicación", Toast.LENGTH_SHORT).show(); }
    }

    private void launchUri(Uri uri, String preferredPackage, String error) {
        Intent view = new Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (isInstalled(preferredPackage)) view.setPackage(preferredPackage);
        try { startActivity(view); }
        catch (ActivityNotFoundException e) {
            Intent chooser = Intent.createChooser(new Intent(Intent.ACTION_VIEW, uri), "Abrir fuente de parches").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try { startActivity(chooser); }
            catch (ActivityNotFoundException ignored) { Toast.makeText(this, error, Toast.LENGTH_LONG).show(); }
        }
    }

    private void openWeb(String url) { launchUri(Uri.parse(url), null, "No se pudo abrir el enlace"); }

    private String installedVersion(String packageName) {
        try { return getPackageManager().getPackageInfo(packageName, 0).versionName; }
        catch (PackageManager.NameNotFoundException e) { return "?"; }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != Activity.RESULT_OK || data == null || data.getData() == null) return;
        if(requestCode==41) {
            try(java.io.OutputStream out=getContentResolver().openOutputStream(data.getData())) {
                org.json.JSONObject backup=new org.json.JSONObject();backup.put("automationChoices",new JSONArray(preferences.getString("morphe_automation_choices","[]")));backup.put("format","morpheflow-manager-v1");backup.put("sources",new JSONArray(loadSources()));backup.put("feeds",new JSONArray(loadFeeds()));backup.put("repository",preferences.getString("github_repository",""));
                if(out==null)throw new java.io.IOException();out.write(backup.toString(2).getBytes(StandardCharsets.UTF_8));Toast.makeText(this,"Configuración exportada sin credenciales",Toast.LENGTH_LONG).show();
            }catch(Exception e){Toast.makeText(this,"No se pudo exportar la configuración",Toast.LENGTH_LONG).show();}return;
        }
        if(requestCode!=40 && requestCode!=42)return;
        try (InputStream input = getContentResolver().openInputStream(data.getData());
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            if (input == null) throw new IllegalArgumentException();
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) {
                if (output.size() + count > 1048576) throw new IllegalArgumentException();
                output.write(buffer, 0, count);
            }
            if(requestCode==42) {
                org.json.JSONObject backup=new org.json.JSONObject(output.toString(StandardCharsets.UTF_8.name()));
                if(!"morpheflow-manager-v1".equals(backup.optString("format")))throw new IllegalArgumentException();
                JSONArray sources=backup.getJSONArray("sources"),feeds=backup.getJSONArray("feeds");
                JSONArray choices=AutomationProfile.mergeChoices(new JSONArray(preferences.getString("morphe_automation_choices","[]")),backup.optJSONArray("automationChoices")==null?new JSONArray():backup.getJSONArray("automationChoices"));
                if(sources.length()>200||feeds.length()>200)throw new IllegalArgumentException();
                List<String> incomingSources=new ArrayList<>(),incomingFeeds=new ArrayList<>();
                for(int i=0;i<sources.length();i++){String v=normalizeSource(sources.getString(i));if(v==null)throw new IllegalArgumentException();incomingSources.add(v);}
                for(int i=0;i<feeds.length();i++){String v=normalizeFeed(feeds.getString(i));if(v==null)throw new IllegalArgumentException();incomingFeeds.add(v);}
                new MaterialAlertDialogBuilder(this).setTitle("Combinar configuración")
                    .setMessage(incomingSources.size()+" fuentes y "+incomingFeeds.size()+" feeds y "+choices.length()+" selecciones pendientes. Se conservan el repositorio activo, las credenciales y los datos existentes.")
                    .setNegativeButton("Cancelar",null).setPositiveButton("Combinar",(d,w)->{List<String> saved=loadSources();for(String v:incomingSources)if(!saved.contains(v))saved.add(v);saveSources(saved);saved=loadFeeds();for(String v:incomingFeeds)if(!saved.contains(v))saved.add(v);saveFeeds(saved);preferences.edit().putString("morphe_automation_choices",choices.toString()).apply();render();}).show();return;
            }
            List<String> imported = IntegrationLinks.importFeeds(output.toString(StandardCharsets.UTF_8.name()));
            new MaterialAlertDialogBuilder(this)
                .setTitle("Importar " + imported.size() + " configuraciones")
                .setMessage("Se guardarán en este gestor conservando sus filtros y opciones. Después podrás abrir cada una en Obtainium y revisar allí las coincidencias antes de confirmar.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Guardar en el gestor", (dialog, which) -> {
                    List<String> feeds = loadFeeds();
                    int added = 0;
                    for (String feed : imported) if (!feeds.contains(feed)) { feeds.add(feed); added++; }
                    saveFeeds(feeds);
                    refreshFeeds();
                    Toast.makeText(this, added + " configuraciones añadidas", Toast.LENGTH_LONG).show();
                }).show();
        } catch (Exception e) {
            new MaterialAlertDialogBuilder(this).setTitle("No se pudo importar")
                .setMessage(e instanceof IntegrationLinks.SensitiveConfig?e.getMessage():requestCode==42?"Selecciona una copia de MorpheFlow Manager válida (máximo 1 MB y 200 elementos por sección). No se han cambiado los datos existentes.":"Selecciona un JSON de MorpheFlow u Obtainium válido, de una app o de varias (máximo 1 MB y 200 apps).")
                .setPositiveButton("Aceptar", null).show();
        }
    }

    private boolean isInstalled(String packageName) {
        if (packageName == null) return false;
        try {
            getPackageManager().getPackageInfo(packageName, 0);
            return true;
        } catch (PackageManager.NameNotFoundException ignored) { return false; }
    }

    private MaterialCardView card() {
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(dp(22));
        card.setCardElevation(0);
        card.setUseCompatPadding(false);
        card.setStrokeWidth(getSharedPreferences("appearance",0).getBoolean("outlines",true)?dp(1):0);
        card.setStrokeColor(design.outline);
        card.setCardBackgroundColor(design.card);
        card.setContentPadding(dp(18), dp(16), dp(18), dp(16));
        return card;
    }

    private LinearLayout column() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private TextView sectionTitle(String value) { return text(value, 20, 0xFF211F26, true); }
    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setTextSize(size * getSharedPreferences("appearance",0).getFloat("scale",1f));
        if(design!=null) {
            if(color==0xFF211F26)color=design.ink;
            else if(color==0xFF625B71||color==0xFF79747E)color=design.muted;
            else if(color==0xFF6750A4)color=design.accent;
        }
        t.setTextColor(color);
        if (bold) t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        return t;
    }
    private LinearLayout.LayoutParams margin(int left, int top, int right, int bottom) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.setMargins(dp(left), dp(top), dp(right), dp(bottom));
        return p;
    }
    private LinearLayout.LayoutParams cardSpacing() { return margin(0, 0, 0, CARD_GAP_DP); }
    private LinearLayout.LayoutParams matchWrap() { return new LinearLayout.LayoutParams(-1, -2); }
    private int dp(float value) { return (int) (value * getResources().getDisplayMetrics().density + 0.5f); }
}
