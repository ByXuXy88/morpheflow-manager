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
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

public final class AutomationActivity extends AppCompatActivity {
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private FlowStyle style;
    private LinearLayout page,rows;
    private TextView status;
    private MaterialButton reload;
    private JSONArray profiles=new JSONArray();
    private String repository;
    private String focusPackage="";
    private boolean busy;
    private String loadedRepository="";
    private boolean reloadAfterPreparation;
    private boolean dark(){return (getResources().getConfiguration().uiMode & 48)==32;}
    private int successColor(){return dark()?0xFFAFE2B1:0xFF216B2C;}
    private int errorColor(){return dark()?0xFFFFB4AB:0xFFB3261E;}
    @Override protected void onResume(){super.onResume();String current=getSharedPreferences("manager_state",0).getString("github_repository","");if(!busy&&(!repository.equals(current)||reloadAfterPreparation||!focusPackage.isEmpty())){if(!repository.equals(current))profiles=new JSONArray();repository=current;reloadAfterPreparation=false;load();}}
    @Override public void onCreate(Bundle state) {
        FlowStyle.apply(this);super.onCreate(state);style=new FlowStyle(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        repository=getSharedPreferences("manager_state",0).getString("github_repository","");
        focusPackage=getIntent().getStringExtra("package");if(focusPackage==null)focusPackage="";
        FlowBackground root=new FlowBackground(this,style);LinearLayout shell=column();root.addView(shell,new FrameLayout.LayoutParams(-1,-1));
        ViewCompat.setOnApplyWindowInsetsListener(shell,(v,insets)->{Insets bars=insets.getInsets(WindowInsetsCompat.Type.systemBars()|WindowInsetsCompat.Type.displayCutout());v.setPadding(bars.left,bars.top,bars.right,bars.bottom);return insets;});
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);header.setPadding(dp(16),dp(8),dp(16),dp(8));
        ImageButton back=new ImageButton(this);back.setContentDescription("Atrás");back.setImageDrawable(style.icon("back",style.ink));back.setBackground(style.shape(style.card,30,false));back.setOnClickListener(v->finish());header.addView(back,new LinearLayout.LayoutParams(dp(44),dp(44)));
        String titleText="Automatizar mis apps";if(!focusPackage.isEmpty()){try{JSONObject cached=AppCatalog.find(this,focusPackage);String installed=cached==null?focusPackage:AutomationProfile.installedPackage(cached);titleText=getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(installed,0)).toString();}catch(Exception e){JSONObject cached=AppCatalog.find(this,focusPackage);titleText=cached==null?focusPackage:cached.optString("name",focusPackage);}}
        TextView title=label(titleText,24,true);title.setMaxLines(1);androidx.core.widget.TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(title,18,24,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        LinearLayout.LayoutParams titleParams=new LinearLayout.LayoutParams(0,dp(64),1);titleParams.setMarginStart(dp(16));header.addView(title,titleParams);shell.addView(header);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setOnScrollChangeListener((v,x,y,ox,oy)->root.setScrollOffset(y));
        page=column();page.setPadding(dp(16),dp(8),dp(16),dp(24));scroll.addView(page);shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        if(focusPackage.isEmpty()){
        page.addView(label("Tú eliges qué apps mantiene MorpheFlow. Se conservan las fuentes, los parches, las opciones y la firma configurados para cada app.",16,false),spacing(0,0,0,16));
        action("Conectar Morphe",()->startActivity(new Intent(this,MorpheBridgeActivity.class)));
        action("Importar mis apps de Morphe",()->new MaterialAlertDialogBuilder(this).setTitle("Tus selecciones de Morphe")
            .setMessage("Confirma primero el parcheo en Morphe para que guarde tus elecciones. Después exporta la sección Selecciones de parches desde sus ajustes y selecciona ese archivo aquí. Verás tus apps y podrás elegir cuáles automatizar.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Seleccionar archivo",(d,w)->{Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT);pick.addCategory(Intent.CATEGORY_OPENABLE);pick.setType("*/*");startActivityForResult(pick,70);}).show());
        }
        reload=action("Actualizar estado de MorpheFlow",()->load());
        if(focusPackage.isEmpty()){
        action("Conexión con GitHub",()->startActivity(new Intent(this,GitHubActivity.class)));
        action("Problemas y soluciones",()->TroubleshootingActivity.open(this,"write"));
        }
        status=label("",14,false);page.addView(status,spacing(4,12,4,16));
        rows=column();page.addView(rows);
        if(focusPackage.isEmpty())page.addView(label("Las consultas funcionan con acceso de lectura. Para guardar interruptores, autoriza Contents de lectura y escritura solo en tu repositorio; no se necesita acceso a claves ni permisos de administración.",14,false),spacing(8,16,8,0));
        page.addView(label("MorpheFlow revisa los parches estables y los originales compatibles según el horario de tu repositorio. Desactivar una app detiene sus próximas comprobaciones en la nube; no cancela trabajos que ya hayan comenzado ni elimina la app o sus datos.",14,false),spacing(8,16,8,0));
        if(!focusPackage.isEmpty())action("Cómo se sincroniza",()->TroubleshootingActivity.open(this,"updates"));
        setContentView(root);shell.post(()->ViewCompat.requestApplyInsets(shell));load();
    }
    private int dp(int x){return style.dp(x);}
    private LinearLayout column(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);return v;}
    private LinearLayout.LayoutParams spacing(int l,int t,int r,int b){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(dp(l),dp(t),dp(r),dp(b));return p;}
    private TextView label(String value,int size,boolean bold){TextView v=new TextView(this);v.setText(value);v.setTextSize(size*getSharedPreferences("appearance",0).getFloat("scale",1));v.setTextColor(bold?style.ink:style.muted);v.setGravity(Gravity.CENTER_VERTICAL);if(bold)v.setTypeface(v.getTypeface(),android.graphics.Typeface.BOLD);return v;}
    private MaterialButton action(String name,Runnable run){MaterialButton b=new MaterialButton(this);b.setText(name);b.setAllCaps(false);b.setMinHeight(dp(52));b.setGravity(Gravity.CENTER);b.setOnClickListener(v->{if(!busy)run.run();});page.addView(b,spacing(0,0,0,8));return b;}
    private void post(Runnable run){runOnUiThread(()->{if(!isFinishing()&&!isDestroyed())run.run();});}
    private void load(){
        if(busy)return;
        if(GitHubClient.repository(repository)==null){status.setText("Conecta tu repositorio en GitHub para consultar las automatizaciones.");renderRows();return;}
        busy=true;reload.setEnabled(false);renderRows();status.setTextColor(style.muted);status.setText("Leyendo tus apps de MorpheFlow…");
        final String requestedRepository=repository;
        worker.execute(()->{
            try{String token=new PrivateAccess(this).read(requestedRepository);JSONArray loaded=GitHubClient.automationProfiles(requestedRepository,token);AppCatalog.store(this,requestedRepository,loaded);PrivatePresets.refresh(this,requestedRepository,token);
                post(()->{String selected=AppCatalog.repository(this);if(!requestedRepository.equals(selected)){profiles=new JSONArray();repository=selected;busy=false;load();return;}profiles=loaded;loadedRepository=requestedRepository;recordSummary(requestedRepository,true,loaded);busy=false;reload.setEnabled(true);new ConnectionState(this).record(repository,true);status.setTextColor(successColor());status.setText("✓ Configuración consultada en GitHub"+(focusPackage.isEmpty()?" · "+loaded.length()+" apps":"")+"\n"+java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT,java.text.DateFormat.SHORT).format(new java.util.Date()));renderRows();});
            }catch(Exception e){post(()->{profiles=new JSONArray();loadedRepository="";busy=false;reload.setEnabled(true);recordSummary(requestedRepository,false,new JSONArray());new ConnectionState(this).record(requestedRepository,false);status.setTextColor(errorColor());status.setText("✕ "+safeMessage(e));renderRows();});}
        });
    }
    private void recordSummary(String repo,boolean success,JSONArray entries){
        int enabled=0;for(int i=0;i<entries.length();i++){JSONObject entry=entries.optJSONObject(i);if(entry!=null&&entry.optJSONObject("profile")!=null&&AutomationProfile.enabled(entry.optJSONObject("profile")))enabled++;}
        getSharedPreferences("manager_state",0).edit().putString("automation_snapshot_repository",repo).putBoolean("automation_snapshot_success",success).putInt("automation_snapshot_total",entries.length()).putInt("automation_snapshot_enabled",enabled).putLong("automation_snapshot_at",System.currentTimeMillis()).apply();
    }
    private String safeMessage(Exception e){return e instanceof GitHubClient.GitHubFailure||e instanceof IllegalArgumentException?e.getMessage():"No se pudo completar la consulta. Comprueba la conexión; no se ha confirmado ningún cambio.";}
    private void renderRows(){
        rows.removeAllViews();java.util.HashSet<String> known=new java.util.HashSet<>();
        if(busy&&profiles.length()==0){rows.addView(label("Comprobando automatización y firma…",15,false));return;}
        if(!focusPackage.isEmpty()&&!busy&&!repository.equals(loadedRepository)){rows.addView(label("Comprueba la conexión con GitHub antes de preparar o modificar esta app.",15,false));detailButton(rows,"Solucionar conexión",()->TroubleshootingActivity.open(this,"repository"));return;}
        for(int i=0;i<profiles.length();i++){
            JSONObject entry=profiles.optJSONObject(i),profile=entry.optJSONObject("profile");if(profile==null)continue;
            if(!focusPackage.isEmpty()&&!focusPackage.equals(profile.optString("package")))continue;
            known.add(profile.optString("package"));boolean enabled=AutomationProfile.enabled(profile);String problem=AutomationProfile.activationProblem(profile,entry.optString("file"),repository);
            MaterialCardView card=new MaterialCardView(this);card.setCardBackgroundColor(style.card);card.setStrokeColor(style.outline);card.setStrokeWidth(dp(1));card.setRadius(dp(22));card.setCardElevation(0);card.setContentPadding(dp(18),dp(16),dp(18),dp(16));
            LinearLayout body=column();MaterialSwitch toggle=new MaterialSwitch(this);toggle.setText(profile.optString("name",profile.optString("package")));toggle.setTextColor(style.ink);toggle.setTextSize(17);toggle.setChecked(enabled);toggle.setEnabled(!busy && (enabled || problem==null));body.addView(toggle);
            TextView state=label(problem!=null?"○ Pendiente de preparar":enabled?"✓ Automatizada en MorpheFlow":"○ Automatización desactivada",14,true);state.setTextColor(problem==null&&enabled?successColor():style.muted);body.addView(state,spacing(0,6,0,6));
            JSONArray patches=profile.optJSONArray("selectedPatches");int sourceCount=profile.has("patchSources")?profile.optJSONArray("patchSources").length():0;body.addView(label((profile.has("patchSources")?sourceCount+(sourceCount==1?" fuente":" fuentes"):profile.optString("patchRepository"))+" · "+(patches==null?0:patches.length())+(patches!=null&&patches.length()==1?" parche guardado":" parches guardados"),14,false));
            if(problem!=null)body.addView(label(problem,14,false),spacing(0,6,0,0));
            InstalledAppState installation=InstalledAppState.inspect(this,profile);
            TextView installed=label(installation.label,14,false);installed.setTextColor(installation.state==1?successColor():installation.state==-1?errorColor():style.muted);body.addView(installed,spacing(0,10,0,0));
            MaterialButton details=new MaterialButton(this);details.setText("Ver parches y opciones");details.setAllCaps(false);details.setGravity(Gravity.CENTER);details.setMinHeight(dp(48));details.setOnClickListener(v->showDetails(profile));body.addView(details,spacing(0,10,0,0));
            MaterialButton updates=new MaterialButton(this);updates.setText("Conectar con Obtainium");updates.setAllCaps(false);updates.setMinHeight(dp(48));updates.setGravity(Gravity.CENTER);updates.setEnabled(!busy);updates.setOnClickListener(v->connectUpdates(entry));body.addView(updates,spacing(0,4,0,0));
            if(!focusPackage.isEmpty()){
                detailButton(body,"Estado real de los parches",()->startActivity(new Intent(this,PatchStateActivity.class).putExtra("file",entry.optString("file"))));
                detailButton(body,"Comprobar en Obtainium",()->{try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("obtainium://refresh?id="+android.net.Uri.encode(profile.optString("package")))).setPackage("dev.imranr.obtainium").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));}catch(Exception e){TroubleshootingActivity.open(this,"install");}});
                JSONObject incoming=MorpheFollow.choice(this,focusPackage);if(PrivatePatchBundle.has(profile.optJSONArray("patchSources"))){
                    String notice=AutomationProfile.privatePublicationNotice(profile);
                    if(!notice.isEmpty())body.addView(label(notice,14,false),spacing(0,12,0,0));
                    body.addView(label("Revisa manualmente los cambios de esta fuente privada en tu repositorio.",14,false),spacing(0,12,0,0));
                }else if(incoming!=null){
                    MaterialSwitch follow=new MaterialSwitch(this);follow.setText("Seguir mis cambios en Morphe");follow.setTextColor(style.ink);follow.setTextSize(15);follow.setChecked(MorpheFollow.enabled(this,focusPackage));follow.setEnabled(!busy);body.addView(follow,spacing(0,16,0,0));body.addView(label(MorpheFollow.label(this,focusPackage),14,false),spacing(0,6,0,8));follow.setOnCheckedChangeListener((b,wanted)->{renderRows();confirmFollow(entry,incoming,wanted);});
                    try{if(!BridgeSelections.matches(profile,incoming))detailButton(body,"Revisar selección distinta de Morphe",()->{reloadAfterPreparation=true;startActivity(new Intent(this,MorpheBridgeActivity.class).putExtra("package",focusPackage));});}catch(Exception ignored){}
                }else body.addView(label("Conecta la carpeta de Morphe para seguir también los cambios que hagas en sus selecciones.",14,false),spacing(0,12,0,0));
            }
            toggle.setOnCheckedChangeListener((b,wanted)->{renderRows();if(!busy)confirm(entry,wanted);});
            card.addView(body);rows.addView(card,spacing(0,0,0,8));
        }
        try{
            JSONArray pending=PrivatePresets.choices(this);
            java.util.Set<String> ignored=MorpheBridge.prefs(this).getStringSet("ignored",java.util.Collections.emptySet());
            for(int i=0;i<pending.length();i++){JSONObject app=pending.getJSONObject(i);String pkg=app.getString("package");boolean preset=app.has("presetId");if(known.contains(pkg)||ignored.contains(pkg)&&!preset||!focusPackage.isEmpty()&&!focusPackage.equals(pkg))continue;
                if(!focusPackage.isEmpty()){rows.addView(label(preset?"Selección privada preparada. Comprueba el APK original y tu firma personal.":"Detectada en Morphe. Comprueba el original y la firma una sola vez para automatizar esta app.",16,false),spacing(0,12,0,12));detailButton(rows,"Preparar automatización",()->prepare(app));continue;}
                TextView row=label("○ "+app.optString("name",pkg)+"\nPendiente de preparar en MorpheFlow · "+(preset?"selección privada":"selección de Morphe conservada"),16,false);row.setPadding(dp(18),dp(16),dp(18),dp(16));row.setBackground(style.shape(style.card,22,true));row.setClickable(true);row.setFocusable(true);row.setOnClickListener(v->showPending(app));rows.addView(row,spacing(0,0,0,8));}
        }catch(Exception ignored){}
        if(!focusPackage.isEmpty()&&rows.getChildCount()==0&&!busy){rows.addView(label("No hay una selección compatible disponible para esta app. Revisa la copia o la fuente de Morphe.",16,false));detailButton(rows,"Conectar Morphe",()->startActivity(new Intent(this,MorpheBridgeActivity.class).putExtra("package",focusPackage)));detailButton(rows,"Ver solución",()->TroubleshootingActivity.open(this,"folder"));}
    }
    private void detailButton(LinearLayout target,String text,Runnable run){MaterialButton b=new MaterialButton(this);b.setText(text);b.setAllCaps(false);b.setMinHeight(dp(48));b.setGravity(Gravity.CENTER);b.setEnabled(!busy);b.setOnClickListener(v->{if(!busy)run.run();});target.addView(b,spacing(0,8,0,0));}
    private void prepare(JSONObject app){
        if(app.has("presetId")){
            reloadAfterPreparation=true;
            startActivity(new Intent(this,PrepareAppActivity.class).putExtra("package",app.optString("package"))
                .putExtra("presetId",app.optString("presetId")).putExtra("repository",repository));
            return;
        }
        try{android.content.SharedPreferences p=getSharedPreferences("manager_state",0);JSONArray merged=AutomationProfile.mergeChoices(new JSONArray(p.getString("morphe_automation_choices","[]")),new JSONArray().put(app));p.edit().putString("morphe_automation_choices",merged.toString()).commit();reloadAfterPreparation=true;startActivity(new Intent(this,PrepareAppActivity.class).putExtra("package",app.optString("package")));}catch(Exception e){TroubleshootingActivity.open(this,"folder");}}
    private void confirmFollow(JSONObject entry,JSONObject incoming,boolean enable){if(busy)return;new MaterialAlertDialogBuilder(this).setTitle(enable?"Seguir mis cambios de Morphe":"Dejar de seguir selecciones")
        .setMessage(enable?"A partir de la próxima copia con cambios, MorpheFlow guardará automáticamente los parches y opciones que elijas en Morphe para esta app. No sobrescribe ahora la selección de la nube. Conserva la firma y las pausas; cambiar de fuente o modificar también la selección en GitHub exige revisión. La compilación sigue el horario de tu repositorio.":"Las próximas selecciones dejarán de copiarse automáticamente. La automatización de versiones sigue como esté configurada arriba; un guardado que ya haya comenzado puede terminar.")
        .setNegativeButton("Cancelar",null).setPositiveButton(enable?"Activar seguimiento":"Desactivar seguimiento",(d,w)->{try{if(enable)MorpheFollow.enable(this,repository,entry,incoming);else MorpheFollow.disable(this,incoming.optString("package"));renderRows();}catch(Exception e){new MaterialAlertDialogBuilder(this).setMessage(e.getMessage()).setPositiveButton("Aceptar",null).show();}}).show();}
    private void connectUpdates(JSONObject entry){
        if(busy)return;busy=true;reload.setEnabled(false);renderRows();status.setTextColor(style.muted);status.setText("Buscando una publicación para esta app…");
        worker.execute(()->{try{
            boolean published=GitHubClient.hasRelease(repository,entry.getString("file"),new PrivateAccess(this).read(repository));
            JSONObject profile=new JSONObject(entry.getJSONObject("profile").toString());
            if(!profile.has("assetName")&&entry.getString("file").equals("reddit.json"))profile.put("assetName","Reddit.apk");
            String link=NewAppPlan.obtainium(repository,profile);
            post(()->{busy=false;reload.setEnabled(true);renderRows();
                if(!published){status.setText("○ No se ha encontrado una publicación compatible para conectar todavía. Consulta el resultado de la primera comprobación en GitHub y vuelve a intentarlo cuando termine.");return;}
                new MaterialAlertDialogBuilder(this).setTitle("Conectar "+profile.optString("name")+" con Obtainium")
                    .setMessage("Se preparará el enlace con los filtros y la firma de esta app. Obtainium mostrará su propia revisión antes de añadirlo. Para un repositorio privado necesita su acceso configurado; este gestor no le entrega tu credencial de GitHub.")
                    .setNegativeButton("Cancelar",null).setPositiveButton("Abrir Obtainium",(d,w)->{
                        try{java.util.LinkedHashSet<String> saved=new java.util.LinkedHashSet<>();JSONArray feeds=new JSONArray(getSharedPreferences("manager_state",0).getString("update_feeds","[]"));for(int i=0;i<feeds.length();i++)saved.add(feeds.getString(i));saved.add(link);getSharedPreferences("manager_state",0).edit().putString("update_feeds",new JSONArray(saved).toString()).apply();
                            startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(link)).setPackage("dev.imranr.obtainium").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                        }catch(Exception error){new MaterialAlertDialogBuilder(this).setTitle("Abrir Obtainium").setMessage("El enlace queda guardado en este gestor. Comprueba que Obtainium oficial esté instalado y vuelve a abrirlo desde Aplicaciones.").setPositiveButton("Aceptar",null).show();}
                    }).show();
                status.setText("✓ Publicación encontrada. Revisa la conexión con Obtainium.");status.setTextColor(successColor());
            });
        }catch(Exception e){post(()->{busy=false;reload.setEnabled(true);renderRows();status.setTextColor(errorColor());status.setText("✕ "+safeMessage(e));});}});
    }
    private void showPending(JSONObject app){
        StringBuilder value=new StringBuilder("La selección está guardada en este móvil. El asistente te ayudará a comprobar el original, la firma y preparar el perfil de automatización.\n\n");
        JSONArray sources=app.optJSONArray("sources");
        if(sources!=null)for(int i=0;i<sources.length();i++){JSONObject source=sources.optJSONObject(i);if(source==null)continue;value.append(source.optString("name","Fuente de Morphe")).append("\n");JSONArray patches=source.optJSONArray("patches");if(patches!=null)for(int n=0;n<patches.length();n++)value.append("• ").append(patches.optString(n)).append("\n");value.append("\n");}
        new MaterialAlertDialogBuilder(this).setTitle(app.optString("name",app.optString("package"))).setMessage(value.toString())
            .setNegativeButton("Cerrar",null).setPositiveButton("Preparar",(d,w)->{reloadAfterPreparation=true;startActivity(new Intent(this,PrepareAppActivity.class).putExtra("package",app.optString("package")));}).setNeutralButton("Quitar selección",(d,w)->{
                try{JSONArray saved=new JSONArray(getSharedPreferences("manager_state",0).getString("morphe_automation_choices","[]")),kept=new JSONArray();
                    for(int i=0;i<saved.length();i++)if(!app.optString("package").equals(saved.getJSONObject(i).optString("package")))kept.put(saved.getJSONObject(i));
                    getSharedPreferences("manager_state",0).edit().putString("morphe_automation_choices",kept.toString()).apply();renderRows();status.setTextColor(style.muted);status.setText("Selección pendiente retirada de este gestor. Morphe y la nube se conservan.");
                }catch(Exception ignored){status.setText("No se pudo quitar la selección pendiente.");}
            }).show();
    }
    private void showDetails(JSONObject profile){
        StringBuilder value=new StringBuilder();
        JSONArray sources=profile.optJSONArray("patchSources");
        if(sources!=null){for(int i=0;i<sources.length();i++){JSONObject source=sources.optJSONObject(i);if(source!=null)value.append(source.optString("name",source.optString("repository"))).append("\n").append(source.optJSONArray("selectedPatches")).append("\nOpciones: ").append(source.optJSONObject("optionOverrides")).append("\n\n");}}
        else value.append("Fuente: ").append(profile.optString("patchRepository")).append("\n\nParches elegidos:");
        JSONArray patches=profile.optJSONArray("selectedPatches");if(patches!=null)for(int i=0;i<patches.length();i++)value.append("\n• ").append(patches.optString(i));
        JSONArray compatibility=profile.optJSONArray("additionalCompatibilityPatches");if(compatibility!=null&&compatibility.length()>0){value.append("\n\nCompatibilidad configurada:");for(int i=0;i<compatibility.length();i++)value.append("\n• ").append(compatibility.optString(i));}
        JSONObject options=profile.optJSONObject("optionOverrides");
        if(options!=null&&options.length()>0){try{value.append("\n\nOpciones guardadas:\n").append(options.toString(2));}catch(Exception ignored){}}
        value.append("\n\nSe mantienen las elecciones guardadas. Actualizar los parches no selecciona otros nuevos por sí solo.");
        new MaterialAlertDialogBuilder(this).setTitle(profile.optString("name",profile.optString("package"))).setMessage(value.toString()).setPositiveButton("Cerrar",null).show();
    }
    private void confirm(JSONObject entry,boolean enable){
        JSONObject profile=entry.optJSONObject("profile");
        String notice=AutomationProfile.privatePublicationNotice(profile);
        String enableMessage=notice.isEmpty()?"MorpheFlow incluirá esta app en sus próximas comprobaciones de parches y originales compatibles. Se conserva tu selección, opciones y firma. Este cambio se guarda en tu repositorio privado."
            :"Se guardará la activación del perfil en tu repositorio privado. "+notice+" El motor bloquea la publicación hasta que conste la verificación.";
        new MaterialAlertDialogBuilder(this).setTitle((enable?"Automatizar ":"Desactivar automatización de ")+profile.optString("name"))
            .setMessage(enable?enableMessage:"MorpheFlow dejará de incluir esta app en sus próximas comprobaciones. Se mantienen la instalación, los datos y los parches guardados. Obtainium puede seguir recibiendo publicaciones que ya existan; no se cancelan trabajos iniciados.")
            .setNegativeButton("Cancelar",null).setPositiveButton(enable?"Activar":"Desactivar",(d,w)->save(entry,enable)).show();
    }
    private void save(JSONObject entry,boolean enable){
        if(busy||!repository.equals(loadedRepository))return;busy=true;reload.setEnabled(false);renderRows();status.setTextColor(style.muted);status.setText("Guardando tu elección en GitHub…");
        worker.execute(()->{
            try{GitHubClient.setAutomation(repository,entry.getString("file"),entry.getString("sha"),enable,new PrivateAccess(this).read(repository));
                post(()->{busy=false;new MaterialAlertDialogBuilder(this).setTitle("Elección guardada").setMessage(enable&&!AutomationProfile.privatePublicationNotice(entry.optJSONObject("profile")).isEmpty()?AutomationProfile.privatePublicationNotice(entry.optJSONObject("profile")):"La nube usará esta elección en la próxima comprobación programada.").setPositiveButton("Aceptar",null).show();load();});
            }catch(Exception e){post(()->{busy=false;reload.setEnabled(true);new MaterialAlertDialogBuilder(this).setTitle("No se ha confirmado el cambio").setMessage(safeMessage(e)+" Se volverá a leer el estado real antes de intentar otro cambio.").setPositiveButton("Ver solución",(d,w)->TroubleshootingActivity.open(this,TroubleshootingActivity.topic(e))).setNeutralButton("Actualizar estado",(d,w)->load()).show();load();});}
        });
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);if(request!=70||result!=Activity.RESULT_OK||data==null||data.getData()==null)return;
        busy=true;reload.setEnabled(false);renderRows();status.setText("Leyendo las selecciones de Morphe…");
        worker.execute(()->{
            try(InputStream input=getContentResolver().openInputStream(data.getData());ByteArrayOutputStream output=new ByteArrayOutputStream()){
                if(input==null)throw new IllegalArgumentException("No se pudo abrir el archivo.");byte[] bytes=new byte[8192];int read;
                while((read=input.read(bytes))!=-1){if(output.size()+read>1048576)throw new IllegalArgumentException("La exportación supera 1 MB.");output.write(bytes,0,read);}
                List<JSONObject> apps=AutomationProfile.fromMorphe(output.toString(StandardCharsets.UTF_8.name()));
                post(()->{busy=false;reload.setEnabled(true);renderRows();status.setTextColor(successColor());status.setText("✓ Selecciones de Morphe leídas · "+apps.size()+" apps. Elige cuáles quieres preparar.");chooseImported(apps);});
            }catch(Exception e){post(()->{busy=false;reload.setEnabled(true);renderRows();status.setTextColor(errorColor());status.setText("✕ "+safeMessage(e));});}
        });
    }
    private void chooseImported(List<JSONObject> apps){
        String[] names=new String[apps.size()];boolean[] selected=new boolean[apps.size()];
        for(int i=0;i<apps.size();i++){JSONObject app=apps.get(i);String pkg=app.optString("package"),name=pkg;
            try{name=getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pkg,0)).toString();}catch(Exception ignored){}
            for(int n=0;n<profiles.length();n++){JSONObject p=profiles.optJSONObject(n).optJSONObject("profile");if(pkg.equals(p.optString("package")))name=p.optString("name",name);}
            try{app.put("name",name);}catch(Exception ignored){}int sourceCount=app.optJSONArray("sources").length();names[i]=name+" · "+sourceCount+(sourceCount==1?" fuente":" fuentes");
        }
        new MaterialAlertDialogBuilder(this).setTitle("Elige qué apps preparar")
            .setMultiChoiceItems(names,selected,(d,w,value)->selected[w]=value).setNegativeButton("Cancelar",null)
            .setPositiveButton("Guardar selección",(d,w)->{
                try{
                    // Importing selections is never presented as remote activation.
                    JSONArray saved=new JSONArray(getSharedPreferences("manager_state",0).getString("morphe_automation_choices","[]"));
                    java.util.LinkedHashMap<String,JSONObject> merged=new java.util.LinkedHashMap<>();for(int i=0;i<saved.length();i++)merged.put(saved.getJSONObject(i).getString("package"),saved.getJSONObject(i));
                    int count=0;for(int i=0;i<apps.size();i++)if(selected[i]){merged.put(apps.get(i).getString("package"),apps.get(i));count++;}
                    getSharedPreferences("manager_state",0).edit().putString("morphe_automation_choices",AutomationProfile.mergeChoices(new JSONArray(),new JSONArray(merged.values())).toString()).apply();renderRows();
                    status.setText(count+(count==1?" app seleccionada":" apps seleccionadas")+" para preparar. Las apps nuevas siguen pendientes de validar y dar de alta; no se ha activado ninguna en la nube al importar.");
                }catch(Exception e){status.setText("No se pudo guardar la selección local.");}
            }).show();
    }
    @Override protected void onDestroy(){worker.shutdownNow();super.onDestroy();}
}
