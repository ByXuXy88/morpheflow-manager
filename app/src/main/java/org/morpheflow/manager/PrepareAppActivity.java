package org.morpheflow.manager;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Guided setup using an existing private MorpheFlow signing identity. */
public final class PrepareAppActivity extends AppCompatActivity {
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private FlowStyle style;private LinearLayout page;private TextView status,selection,apkStatus,review,appTitle;
    private MaterialButton pick,save;private JSONObject choice,installed,plan;private String repository,certificate;private boolean busy,recheckAfterMorphe,requirementsReady;
    private com.google.android.material.materialswitch.MaterialSwitch followChoices;
    private android.net.Uri pendingOriginal;
    @Override public void onCreate(Bundle state){
        FlowStyle.apply(this);super.onCreate(state);style=new FlowStyle(this);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        repository=getSharedPreferences("manager_state",0).getString("github_repository","");
        String pkg=getIntent().getStringExtra("package");
        try{JSONArray saved=new JSONArray(getSharedPreferences("manager_state",0).getString("morphe_automation_choices","[]"));
            for(int i=0;i<saved.length();i++)if(saved.getJSONObject(i).optString("package").equals(pkg))choice=saved.getJSONObject(i);
        }catch(Exception ignored){}
        if(choice!=null&&(choice.optString("name").isEmpty()||choice.optString("name").equals(choice.optString("package"))))try{choice.put("name",getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(choice.getString("package"),0)).toString());}catch(Exception ignored){}
        FlowBackground root=new FlowBackground(this,style);LinearLayout shell=column();root.addView(shell,new FrameLayout.LayoutParams(-1,-1));
        ViewCompat.setOnApplyWindowInsetsListener(shell,(view,insets)->{Insets bars=insets.getInsets(WindowInsetsCompat.Type.systemBars()|WindowInsetsCompat.Type.displayCutout());view.setPadding(bars.left,bars.top,bars.right,bars.bottom);return insets;});
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);header.setPadding(dp(16),dp(8),dp(16),dp(8));
        ImageButton back=new ImageButton(this);back.setContentDescription("Atrás");back.setImageDrawable(style.icon("back",style.ink));back.setBackground(style.shape(style.card,30,false));back.setOnClickListener(v->finish());header.addView(back,new LinearLayout.LayoutParams(dp(44),dp(44)));
        TextView title=label("Preparar automatización",24,true);title.setMaxLines(1);androidx.core.widget.TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(title,18,24,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        LinearLayout.LayoutParams titleParams=new LinearLayout.LayoutParams(0,dp(64),1);titleParams.setMarginStart(dp(16));header.addView(title,titleParams);shell.addView(header);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setOnScrollChangeListener((v,x,y,ox,oy)->root.setScrollOffset(y));page=column();page.setPadding(dp(16),dp(8),dp(16),dp(24));scroll.addView(page);shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        appTitle=label(choice==null?"Selección no encontrada":choice.optString("name",choice.optString("package")),24,true);add(appTitle);
        status=label("Comprobando los requisitos…",15,false);add(status);
        add(label("1 · Tus selecciones de Morphe",18,true));selection=label("Se conserva lo que has elegido: fuente, parches y opciones.",15,false);add(selection);
        add(label("2 · Comprobar el original",18,true));add(label("Selecciona un APK original de esta app, obtenido de una fuente en la que confíes. Se lee su identidad para fijar la firma correcta. MorpheFlow buscará después los originales compatibles más recientes.",15,false));
        pick=action("Seleccionar APK original",()->{Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT);intent.addCategory(Intent.CATEGORY_OPENABLE);intent.setType("*/*");startActivityForResult(intent,81);});pick.setEnabled(false);
        apkStatus=label("○ Original sin comprobar",14,false);add(apkStatus);
        add(label("3 · Revisar y automatizar",18,true));review=label("Primero se comprobarán el repositorio y las firmas.",15,false);add(review);
        try{JSONObject incoming=choice==null?null:MorpheFollow.choice(this,choice.optString("package"));if(incoming!=null&&MorpheBridge.connected(this)&&AppCatalog.fingerprint(NewAppPlan.sourcePlans(incoming)).equals(AppCatalog.fingerprint(NewAppPlan.sourcePlans(choice)))){followChoices=new com.google.android.material.materialswitch.MaterialSwitch(this);followChoices.setText("Seguir mis cambios en Morphe");followChoices.setTextColor(style.ink);followChoices.setChecked(true);add(followChoices);add(label("Después de esta preparación, también se copiarán tus próximos cambios de parches y opciones. Puedes desactivarlo aquí o desde la ficha de la app.",14,false));}}catch(Exception ignored){}
        save=action("Automatizar esta app",()->confirm());save.setEnabled(false);
        action("Problemas y soluciones",()->TroubleshootingActivity.open(this,"write"));
        action("Abrir Morphe",()->{Intent intent=getPackageManager().getLaunchIntentForPackage("app.morphe.manager");if(intent!=null){recheckAfterMorphe=true;startActivity(intent);}});
        add(label("El APK seleccionado se revisa temporalmente en este móvil. En tu repositorio privado se guardan las selecciones, sus opciones y las firmas públicas; la clave privada y el archivo APK no se envían desde este asistente.",14,false));
        setContentView(root);shell.post(()->ViewCompat.requestApplyInsets(shell));requirements();
    }
    private int dp(int n){return style.dp(n);}
    private LinearLayout column(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);return v;}
    private TextView label(String value,int size,boolean bold){TextView view=new TextView(this);view.setText(value);view.setTextSize(size*getSharedPreferences("appearance",0).getFloat("scale",1f));view.setTextColor(bold?style.ink:style.muted);view.setGravity(Gravity.CENTER_VERTICAL);if(bold)view.setTypeface(view.getTypeface(),android.graphics.Typeface.BOLD);return view;}
    private void add(android.view.View view){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,dp(8),0,dp(8));page.addView(view,p);}
    private MaterialButton action(String text,Runnable run){MaterialButton button=new MaterialButton(this);button.setText(text);button.setAllCaps(false);button.setMinHeight(dp(52));button.setGravity(Gravity.CENTER);button.setOnClickListener(v->{if(!busy)run.run();});add(button);return button;}
    private void post(Runnable update){runOnUiThread(()->{if(!isFinishing()&&!isDestroyed())update.run();});}
    private int green(){return (getResources().getConfiguration().uiMode&48)==32?0xFFAFE2B1:0xFF216B2C;}
    private int red(){return (getResources().getConfiguration().uiMode&48)==32?0xFFFFB4AB:0xFFB3261E;}
    private String message(Exception e){return e instanceof IllegalArgumentException||e instanceof GitHubClient.GitHubFailure?e.getMessage():"No se pudo completar la comprobación. Revisa la conexión y el archivo seleccionado.";}
    private void requirements(){
        requirementsReady=false;certificate=null;installed=null;plan=null;pick.setEnabled(false);save.setEnabled(false);
        if(choice==null){status.setText("Importa primero tus selecciones desde Morphe.");return;}
        if(GitHubClient.repository(repository)==null){status.setText("Conecta primero tu repositorio en GitHub.");return;}busy=true;
        worker.execute(()->{try{
            choice=PatchSourceResolver.resolveChoice(this,choice);JSONArray sources=NewAppPlan.sourcePlans(choice);String token=new PrivateAccess(this).read(repository);JSONArray profiles=GitHubClient.automationProfiles(repository,token);
            for(int i=0;i<profiles.length();i++)if(choice.getString("package").equals(profiles.getJSONObject(i).getJSONObject("profile").optString("package")))throw new IllegalArgumentException("Esta app ya tiene un perfil. Vuelve a la ficha de esta app para consultar su estado.");
            String signing=GitHubClient.personalCertificate(repository,profiles,token);JSONObject existing=OriginalApkInfo.installed(this,choice.getString("package"));
            if(existing!=null&&!signing.equalsIgnoreCase(existing.optString("certificateSha256")))throw new IllegalArgumentException("La app instalada tiene otra firma. Primero prepara su instalación con tu firma de Morphe para poder actualizarla conservando su identidad.");
            StringBuilder summary=new StringBuilder();for(int i=0;i<sources.length();i++){JSONObject entry=sources.getJSONObject(i);if(i>0)summary.append("\n\n");summary.append(entry.getString("repository")).append(" · ").append(GitHubClient.stablePatchBundle(entry.getString("repository"))).append("\n").append(entry.getJSONArray("selectedPatches").length()).append(entry.getJSONArray("selectedPatches").length()==1?" parche elegido":" parches elegidos");}String source=summary.toString(),patchVersion="";
            post(()->requirementsSucceeded(source,patchVersion,signing,existing));
        }catch(Exception e){post(()->requirementsFailed(e));}});
    }
    private void requirementsSucceeded(String source,String patchVersion,String signing,JSONObject existing){
        certificate=signing;installed=existing;requirementsReady=true;busy=false;pick.setEnabled(true);
        int count=choice.optJSONArray("sources").optJSONObject(0).optJSONArray("patches").length();
        selection.setText(patchVersion.isEmpty()?source:source+" · "+patchVersion+"\n"+count+(count==1?" parche elegido":" parches elegidos"));
        status.setTextColor(green());status.setText(existing==null?"✓ Firma de MorpheFlow identificada. Esta app todavía no se detecta instalada.":"✓ La instalación utiliza tu firma de MorpheFlow.");
        review.setText("Repositorio: "+repository+"\nLa automatización usará tus selecciones y la firma de instalación ya configurada.");
        if(pendingOriginal!=null)inspectPendingOriginal();
    }
    private void requirementsFailed(Exception error){
        requirementsReady=false;certificate=null;installed=null;plan=null;pendingOriginal=null;busy=false;
        pick.setEnabled(false);save.setEnabled(false);status.setTextColor(red());status.setText("✕ "+message(error));
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);if(request!=81||result!=Activity.RESULT_OK||data==null||data.getData()==null)return;
        pendingOriginal=data.getData();
        // A recreated activity may receive the picker result before its new network check completes.
        if(!requirementsReady){save.setEnabled(false);apkStatus.setTextColor(style.muted);apkStatus.setText("Esperando la comprobación del repositorio y las firmas…");return;}
        if(!busy)inspectPendingOriginal();
    }
    private void inspectPendingOriginal(){
        if(!requirementsReady||pendingOriginal==null||busy)return;
        final android.net.Uri selected=pendingOriginal;pendingOriginal=null;
        busy=true;pick.setEnabled(false);save.setEnabled(false);plan=null;apkStatus.setTextColor(style.muted);apkStatus.setText("Leyendo la identidad del APK…");
        worker.execute(()->{try{
            JSONObject original=OriginalApkInfo.inspect(this,selected);JSONObject prepared=NewAppPlan.build(choice,original,installed,certificate);
            post(()->{plan=prepared;appTitle.setText(prepared.optJSONObject("profile").optString("name"));busy=false;pick.setEnabled(true);save.setEnabled(true);apkStatus.setTextColor(green());apkStatus.setText("✓ Identidad del APK original leída\nVersión del archivo: "+original.optString("versionName"));review.setText("Repositorio: "+repository+"\nSe conservan los parches y opciones elegidos. MorpheFlow no bajará de la versión de referencia verificada.");status.setTextColor(style.muted);status.setText("Revisa tu selección antes de guardar el perfil en GitHub.");});
        }catch(Exception e){post(()->{busy=false;pick.setEnabled(true);save.setEnabled(false);apkStatus.setTextColor(red());apkStatus.setText("✕ "+message(e));});}});
    }
    private void confirm(){
        if(plan==null||busy)return;
        JSONObject profile=plan.optJSONObject("profile");StringBuilder patches=new StringBuilder();try{JSONArray sources=NewAppPlan.sourcePlans(choice);for(int i=0;i<sources.length();i++){JSONObject entry=sources.getJSONObject(i);patches.append("\n\n").append(entry.getString("repository"));JSONArray selected=entry.getJSONArray("selectedPatches");for(int n=0;n<selected.length();n++)patches.append("\n• ").append(selected.getString(n));}}catch(Exception e){return;}
        new MaterialAlertDialogBuilder(this).setTitle("Automatizar "+profile.optString("name"))
            .setMessage("Se guardará un perfil nuevo en "+repository+" con esta selección:"+patches+"\n\nSe incluyen las opciones exportadas de Morphe y las firmas públicas leídas. La nube verificará el original, buscará los parches estables y el original compatible más reciente en su próxima comprobación. El archivo original y la clave privada no se envían."+(followChoices!=null&&followChoices.isChecked()?"\n\nTambién se seguirán automáticamente tus próximos cambios en Morphe para esta app, conservando las pausas y pidiendo revisión si cambian las fuentes o la firma.":""))
            .setNegativeButton("Cancelar",null).setPositiveButton("Guardar y automatizar",(d,w)->save()).show();
    }
    private void save(){
        if(busy||plan==null)return;busy=true;save.setEnabled(false);pick.setEnabled(false);status.setTextColor(style.muted);status.setText("Guardando el perfil en GitHub…");
        final boolean followWanted=followChoices!=null&&followChoices.isChecked();worker.execute(()->{try{
            if(!repository.equals(AppCatalog.repository(this)))throw new IllegalArgumentException("El repositorio cambió. Vuelve a preparar esta app con la conexión actual.");
            GitHubClient.createAutomation(repository,plan,new PrivateAccess(this).read(repository));
            boolean following=false;if(followWanted)try{MorpheFollow.enable(this,repository,new JSONObject().put("file",plan.getString("file")).put("profile",plan.getJSONObject("profile")),choice);following=true;}catch(Exception ignored){}final boolean followReady=following;AppCatalog.refresh(this,true);
            post(()->{busy=false;status.setTextColor(green());status.setText("✓ Perfil guardado. Esperando la primera comprobación de MorpheFlow.");
                new MaterialAlertDialogBuilder(this).setTitle("Automatización preparada").setMessage("La app se incluye en la próxima comprobación de tu repositorio. Cuando exista su primera publicación, podrás conectar las actualizaciones con Obtainium desde su ficha."+(followReady?" También se seguirán tus próximos cambios de Morphe.":followWanted?" El perfil está guardado, pero el seguimiento necesita revisar la copia actual de Morphe; puedes activarlo desde la ficha.":"")).setPositiveButton("Ver app",(d,w)->finish()).show();});
        }catch(Exception e){post(()->{busy=false;pick.setEnabled(true);save.setEnabled(false);status.setTextColor(red());status.setText("✕ No se ha confirmado el alta. "+message(e));new MaterialAlertDialogBuilder(this).setTitle("Consulta el estado antes de repetir").setMessage(message(e)+"\n\nVuelve a consultar el estado antes de repetir. La selección local se conserva.").setPositiveButton("Ver solución",(d,w)->TroubleshootingActivity.open(this,TroubleshootingActivity.topic(e))).setNegativeButton("Ver mis apps",(d,w)->finish()).show();});}});
    }
    @Override protected void onDestroy(){worker.shutdownNow();super.onDestroy();}
    @Override protected void onResume(){super.onResume();if(recheckAfterMorphe&&!busy){recheckAfterMorphe=false;plan=null;pick.setEnabled(false);save.setEnabled(false);apkStatus.setText("○ Original sin comprobar");status.setTextColor(style.muted);status.setText("Comprobando de nuevo los requisitos…");requirements();}}
}
