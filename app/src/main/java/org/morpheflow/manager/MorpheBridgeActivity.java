package org.morpheflow.manager;

import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.view.WindowManager;
import android.widget.*;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import org.json.*;
import java.util.*;
import java.util.concurrent.*;

/** One-time guided folder connection, followed by explicit per-app review. */
public final class MorpheBridgeActivity extends FlowPageActivity {
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private TextView status;private LinearLayout candidates,setup;private boolean showSetup;private boolean busy,loaded,rescan;private JSONArray profiles=new JSONArray();private String repository="",githubProblem="",githubTopic="repository",focusPackage="";
    @Override public void onCreate(Bundle saved){super.onCreate(saved);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);createPage("Conectar Morphe");
        focusPackage=getIntent().getStringExtra("package");if(focusPackage==null)focusPackage="";
        text(focusPackage.isEmpty()?"Tus selecciones de Morphe también aparecen directamente en Aplicaciones. Aquí puedes revisar su conexión y sus propuestas.":"Revisa la selección de esta app antes de guardarla en MorpheFlow.");
        status=label("",15,false);add(page,status);button("Comprobar ahora",this::refresh);
        candidates=column();add(page,candidates);
        showSetup=!MorpheBridge.connected(this);button("Configurar la conexión",()->{showSetup=!showSetup;setup.setVisibility(showSetup?android.view.View.VISIBLE:android.view.View.GONE);});
        setup=column();add(page,setup);
        add(setup,label("1 · Activa las copias en Morphe",18,true));
        add(setup,label("En Morphe: Ajustes → Ajustes de Morphe → Respaldar automáticamente. Elige una carpeta del teléfono, por ejemplo Documentos/MorpheFlow, y selecciona Cada hora en su frecuencia. Para esta conexión no actives la copia de la clave de firma. Si ya tienes una carpeta de copias, puedes utilizar esa misma.",15,false));
        button(setup,"Abrir Morphe",()->{Intent intent=getPackageManager().getLaunchIntentForPackage("app.morphe.manager");if(intent!=null)startActivity(intent);else TroubleshootingActivity.open(this,"folder");});
        add(setup,label("2 · Elige la misma carpeta",18,true));
        add(setup,label("MorpheFlow solo necesita leer las copias. No tienes que conectar cuentas entre las dos apps.",15,false));
        button(setup,"Elegir carpeta de Morphe",()->{Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION|Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);String folder=MorpheBridge.prefs(this).getString("folder","");intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI,folder.isEmpty()?DocumentsContract.buildDocumentUri("com.android.externalstorage.documents","primary:Documents/MorpheFlow"):Uri.parse(folder));startActivityForResult(intent,91);});
        add(setup,label("Después de conectar, las apps nuevas se preparan una vez, comprobando el original y la firma. Los cambios de parches conservan el estado activo o pausado de cada automatización.",15,false));
        text("Descartar una propuesta mantiene tu configuración actual. Puedes recuperarla desde Apps descartadas.");
        button("Apps descartadas",this::showIgnored);
        button("Problemas y soluciones",()->TroubleshootingActivity.open(this,"folder"));
        button("Desconectar carpeta",()->{if(!MorpheBridge.connected(this))return;new MaterialAlertDialogBuilder(this).setTitle("Desconectar Morphe").setMessage("MorpheFlow dejará de leer esta carpeta. Tus automatizaciones de GitHub, las apps instaladas y las copias de Morphe se conservan.").setNegativeButton("Cancelar",null).setPositiveButton("Desconectar",(d,w)->{MorpheBridge.disconnect(this);showSetup=true;render();}).show();});
        text("Morphe crea las copias al salir de su app, según su intervalo. Para recoger un cambio inmediatamente, pulsa Respaldar ahora en Morphe y Comprobar ahora aquí. Android puede retrasar las comprobaciones de fondo. Las claves, las credenciales y la copia completa no se suben a GitHub.");render();
    }
    @Override protected void onResume(){super.onResume();if(status!=null)refresh();}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request!=91||result!=Activity.RESULT_OK||data==null||data.getData()==null)return;try{MorpheBridge.connect(this,data.getData());showSetup=false;setup.setVisibility(android.view.View.GONE);refresh();}catch(Exception e){status.setText("✕ No se pudo conservar el acceso. Elige una carpeta y acepta el permiso de lectura.");}}
    private void post(Runnable action){runOnUiThread(()->{if(!isFinishing()&&!isDestroyed())action.run();});}
    private void refresh(){if(busy){rescan=true;return;}busy=true;status.setText("Comprobando la carpeta y tus automatizaciones…");final String repo=getSharedPreferences("manager_state",0).getString("github_repository","");
        worker.execute(()->{MorpheBridge.scan(this);MorpheFollow.sync(this);JSONArray current=new JSONArray();boolean verified=false;String problem="Conecta un repositorio privado para preparar tus apps.",topic="repository";try{if(GitHubClient.repository(repo)!=null){current=GitHubClient.automationProfiles(repo,new PrivateAccess(this).read(repo));AppCatalog.store(this,repo,current);verified=true;}}catch(Exception error){problem=error instanceof GitHubClient.GitHubFailure?error.getMessage():"No se pudo consultar GitHub. Comprueba Internet y el acceso guardado.";topic=TroubleshootingActivity.topic(error);}
            final JSONArray read=current;final boolean ready=verified;final String failure=problem,helpTopic=topic;post(()->{profiles=read;loaded=ready;repository=repo;githubProblem=failure;githubTopic=helpTopic;if(GitHubClient.repository(repo)!=null&&repo.equals(getSharedPreferences("manager_state",0).getString("github_repository","")))new ConnectionState(this).record(repo,ready);busy=false;render();if(rescan){rescan=false;refresh();}});});
    }
    private String appName(String pkg){try{return getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pkg,0)).toString();}catch(Exception ignored){return pkg;}}
    private void render(){if(status==null)return;setup.setVisibility(showSetup?android.view.View.VISIBLE:android.view.View.GONE);status.setText(MorpheBridge.label(this));status.setTextColor(MorpheBridge.color(this));long checked=MorpheBridge.prefs(this).getLong("last_check",0);if(checked>0)status.append("\nÚltima comprobación: "+java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT,java.text.DateFormat.SHORT).format(new Date(checked)));candidates.removeAllViews();
        Set<String> ignored=MorpheBridge.prefs(this).getStringSet("ignored",Collections.emptySet());JSONArray incoming=MorpheBridge.choices(this);int shown=0,current=0;
        for(int i=0;i<incoming.length();i++){try{JSONObject choice=incoming.getJSONObject(i);String pkg=choice.getString("package");if(ignored.contains(pkg)||!focusPackage.isEmpty()&&!focusPackage.equals(pkg))continue;JSONObject known=null;
            for(int n=0;n<profiles.length();n++){JSONObject item=profiles.getJSONObject(n);if(pkg.equals(item.getJSONObject("profile").optString("package"))){known=item;break;}}
            if(known!=null&&BridgeSelections.matches(known.getJSONObject("profile"),choice)){current++;continue;}
            String name=known==null?appName(pkg):known.getJSONObject("profile").optString("name",appName(pkg));choice.put("name",name);final JSONObject candidate=new JSONObject(choice.toString()),existing=known;shown++;
            LinearLayout card=column();card.setPadding(dp(18),dp(12),dp(18),dp(12));card.setBackground(style.shape(style.card,22,true));add(card,label(name,18,true));
            add(card,label(!loaded?"○ Pendiente de comparar con GitHub":known==null?"Nueva selección detectada en Morphe":"Cambios de parches para revisar"+(AutomationProfile.enabled(known.getJSONObject("profile"))?"":" · automatización pausada"),14,false));
            JSONArray sources=NewAppPlan.sourcePlans(choice);StringBuilder summary=new StringBuilder();for(int n=0;n<sources.length();n++){JSONObject source=sources.getJSONObject(n);summary.append(source.getString("repository")).append(" · ").append(source.getJSONArray("selectedPatches").length()).append(" parches\n");}add(card,label(summary.toString().trim(),14,false));
            button(card,known==null?"Preparar esta app":"Revisar cambios",()->review(candidate,existing)).setEnabled(loaded&&!busy);
            button(card,"Descartar propuesta",()->{if(busy)return;MorpheBridge.ignore(this,pkg,true);android.widget.Toast.makeText(this,"Propuesta descartada. Tu automatización actual se conserva.",android.widget.Toast.LENGTH_SHORT).show();render();}).setEnabled(!busy);add(candidates,card);
        }catch(Exception ignoredError){add(candidates,label("Hay una selección que necesita revisión. Consulta Problemas y soluciones.",14,false));}}
        if(shown==0)add(candidates,label(current>0?"✓ "+current+" apps ya coinciden con tus automatizaciones. No hay selecciones nuevas para revisar.":"Las selecciones nuevas aparecerán aquí cuando Morphe guarde una copia.",15,false));
        JSONArray issues=MorpheBridge.issues(this);for(int i=0;i<issues.length();i++){JSONObject issue=issues.optJSONObject(i);if(issue==null)continue;String pkg=issue.optString("package");if(ignored.contains(pkg))continue;LinearLayout issueCard=column();issueCard.setPadding(dp(18),dp(12),dp(18),dp(12));issueCard.setBackground(style.shape(style.card,22,true));add(issueCard,label(appName(pkg),18,true));add(issueCard,label(issue.optString("problem").equals("sensitive")?"Las opciones contienen datos sensibles. Esta app necesita una revisión manual.":"Una fuente u opción de esta app todavía no es compatible con la conexión automática.",14,false));button(issueCard,"Ver solución",()->TroubleshootingActivity.open(this,"folder"));button(issueCard,"Descartar propuesta",()->{MorpheBridge.ignore(this,pkg,true);render();});add(candidates,issueCard);}
        if(!loaded){add(candidates,label("✕ GitHub: "+githubProblem+" Las propuestas locales se conservan.",14,false));button(candidates,"Solucionar conexión con GitHub",()->TroubleshootingActivity.open(this,githubTopic));}
    }
    private void review(JSONObject choice,JSONObject entry){if(busy)return;try{JSONArray sources=NewAppPlan.sourcePlans(choice);StringBuilder details=new StringBuilder();for(int i=0;i<sources.length();i++){JSONObject source=sources.getJSONObject(i);details.append(source.getString("repository")).append("\n");JSONArray patches=source.getJSONArray("selectedPatches");for(int n=0;n<patches.length();n++)details.append("• ").append(patches.getString(n)).append("\n");JSONObject options=source.getJSONObject("optionOverrides");if(options.length()>0)details.append("Opciones:\n").append(options.toString(2)).append("\n");details.append("\n");}
        if(entry==null){details.append("Se comprobarán el APK original y las firmas antes de darla de alta. Una selección guardada no demuestra por sí sola qué APK tienes instalado.");new MaterialAlertDialogBuilder(this).setTitle("Preparar "+choice.optString("name")).setMessage(details.toString()).setNegativeButton("Cancelar",null).setPositiveButton("Comprobar original",(d,w)->{
            try{synchronized(MorpheBridge.class){android.content.SharedPreferences p=getSharedPreferences("manager_state",0);JSONArray merged=AutomationProfile.mergeChoices(new JSONArray(p.getString("morphe_automation_choices","[]")),new JSONArray().put(choice));p.edit().putString("morphe_automation_choices",merged.toString()).commit();}startActivity(new Intent(this,PrepareAppActivity.class).putExtra("package",choice.optString("package")));}catch(Exception e){TroubleshootingActivity.open(this,"folder");}
        }).show();}
        else{JSONObject old=entry.getJSONObject("profile");details.append("Se actualizarán los parches y opciones del perfil. Se conservan la firma, las versiones de referencia, el APK de publicación y ").append(AutomationProfile.enabled(old)?"su estado activo.":"su pausa; no se reactivará.");new MaterialAlertDialogBuilder(this).setTitle("Actualizar selección de "+old.optString("name")).setMessage(details.toString()).setNegativeButton("Cancelar",null).setPositiveButton("Guardar selección",(d,w)->save(choice,entry)).show();}
    }catch(Exception e){TroubleshootingActivity.open(this,"folder");}}
    private void save(JSONObject choice,JSONObject entry){if(busy)return;busy=true;render();status.setText("Guardando la selección revisada en GitHub…");final String repo=repository;
        worker.execute(()->{try{JSONObject reviewed=PatchSourceResolver.resolveChoice(this,choice);GitHubClient.updateSelection(repo,entry.getString("file"),entry.getString("sha"),reviewed,new PrivateAccess(this).read(repo));MorpheFollow.reviewed(this,repo,entry,reviewed);
            try{synchronized(MorpheBridge.class){android.content.SharedPreferences p=getSharedPreferences("manager_state",0);JSONArray merged=AutomationProfile.mergeChoices(new JSONArray(p.getString("morphe_automation_choices","[]")),new JSONArray().put(reviewed));p.edit().putString("morphe_automation_choices",merged.toString()).commit();}}catch(Exception ignored){}
            final boolean paused=!AutomationProfile.enabled(entry.getJSONObject("profile"));post(()->{busy=false;new MaterialAlertDialogBuilder(this).setTitle("Selección guardada").setMessage(paused?"Los parches y opciones se han guardado. Esta app sigue pausada: actívala desde su ficha cuando quieras que vuelva a actualizarse.":"La próxima comprobación utilizará estos parches y opciones. La firma y el estado activo se conservan.").setPositiveButton("Aceptar",null).show();refresh();});}catch(Exception e){post(()->{busy=false;status.setText("✕ No se ha confirmado el cambio. Vuelve a comprobar el estado antes de repetir.");TroubleshootingActivity.open(this,TroubleshootingActivity.topic(e));});}});
    }
    private void showIgnored(){Set<String> ignored=MorpheBridge.prefs(this).getStringSet("ignored",Collections.emptySet());if(ignored.isEmpty()){new MaterialAlertDialogBuilder(this).setMessage("No has descartado ninguna app de esta conexión.").setPositiveButton("Aceptar",null).show();return;}String[] packages=ignored.toArray(new String[0]),names=new String[packages.length];for(int i=0;i<names.length;i++)names[i]=appName(packages[i]);new MaterialAlertDialogBuilder(this).setTitle("Volver a mostrar una app").setItems(names,(d,w)->{MorpheBridge.ignore(this,packages[w],false);render();}).setNegativeButton("Cerrar",null).show();}
    @Override protected void onDestroy(){worker.shutdownNow();super.onDestroy();}
}
