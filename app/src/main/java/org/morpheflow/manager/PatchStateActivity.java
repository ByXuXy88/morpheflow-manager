package org.morpheflow.manager;

import android.content.*;
import android.os.Bundle;
import android.view.WindowManager;
import android.widget.*;
import org.json.*;
import java.util.concurrent.*;

/** Separates actual installed evidence, cloud publication and current patch-source releases. */
public final class PatchStateActivity extends FlowPageActivity {
    private final ExecutorService worker=Executors.newSingleThreadExecutor();private TextView status;private LinearLayout result;private boolean busy;
    @Override public void onCreate(Bundle state){super.onCreate(state);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);createPage("Estado de parches");text("Se compara el APK instalado con la publicación de MorpheFlow. La versión de la app o una firma compatible, por sí solas, no demuestran qué parches lleva.");status=label("",15,false);add(page,status);button("Comprobar instalación y fuentes",this::check);result=column();add(page,result);button("Cómo mantener Morphe al día",()->TroubleshootingActivity.open(this,"updates"));check();}
    private void post(Runnable action){runOnUiThread(()->{if(!isFinishing()&&!isDestroyed())action.run();});}
    private void check(){if(busy)return;busy=true;status.setText("Comprobando publicación, firma, APK y fuentes…");String repo=AppCatalog.repository(this),file=getIntent().getStringExtra("file");
        worker.execute(()->{try{AutomationProfile.filename(file);String token=new PrivateAccess(this).read(repo);JSONObject profile=GitHubClient.profileFile(repo,file,token).getJSONObject("profile"),manifest=PublishedBuild.latest(repo,file,profile,token),installed=PublishedBuild.installed(this,profile,manifest);JSONArray patches=manifest.getJSONArray("patchSources"),checks=new JSONArray();
            for(int i=0;i<patches.length();i++){
                JSONObject source=patches.getJSONObject(i);
                String origin=source.getString("repository");
                JSONObject configured=PublishedBuild.configuredSource(profile,origin);
                boolean local=PublishedBuild.privateSource(source)||PublishedBuild.privateSource(configured);
                JSONObject row=new JSONObject().put("name",local?configured.optString("name","Fuente privada"):origin)
                    .put("privateBundle",local).put("installed",source.getString("version"));
                try{
                    JSONObject evidence=local
                        ?PublishedBuild.localSourceState(source,PrivatePatchBundle.verify(repo,token,configured))
                        :PublishedBuild.sourceState(source,PublicPatchRelease.latest(origin));
                    row.put("sourceState",evidence);
                }catch(Exception error){row.put("sourceState",new JSONObject().put("state","failed"));}
                checks.put(row);
            }
            post(()->{busy=false;result.removeAllViews();status.setText(installed.optString("label"));status.setTextColor(installed.optString("state").equals("same")?((getResources().getConfiguration().uiMode&48)==32?0xFFAFE2B1:0xFF216B2C):style.muted);
                add(result,label(profile.optString("name",profile.optString("package")),22,true));add(result,label("Publicación de MorpheFlow: "+manifest.optString("version")+"\nCreada: "+manifest.optString("createdAt")+"\nMotor: "+manifest.optString("engineVersion"),15,false));
                boolean same=installed.optString("state").equals("same");add(result,label(same?"Parches del APK instalado":"Parches de la publicación (sin atribuirlos al APK instalado)",18,true));
                for(int i=0;i<checks.length();i++){JSONObject row=checks.optJSONObject(i),sourceState=row.optJSONObject("sourceState");String available=sourceState.optString("version"),built=row.optString("installed"),verdict=sourceState.optString("state");String comparison=verdict.equals("same")?"✓ Versión y huellas coinciden con la fuente verificada":verdict.equals("version")?"○ La fuente configurada usa "+available+"; requiere comprobar compatibilidad y recompilar":verdict.equals("bytes")?"○ Las huellas de la fuente cambiaron aunque conserve el número de versión":verdict.equals("unknown")?"○ El informe no permite confirmar las huellas de la fuente":"○ No se pudo verificar la fuente ahora";add(result,label(row.optString("name")+"\nUsados: "+built+"\n"+comparison,15,false));}
                add(result,label("El historial de Morphe describe los parcheos hechos allí. Una compilación instalada desde Obtainium puede llevar parches más recientes aunque Morphe conserve su registro anterior.",15,false));button(result,"Comprobar en Obtainium",()->{try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("obtainium://refresh?id="+android.net.Uri.encode(profile.optString("package")))).setPackage("dev.imranr.obtainium").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));}catch(Exception e){TroubleshootingActivity.open(this,"install");}});
            });
        }catch(Exception e){post(()->{busy=false;result.removeAllViews();status.setText("○ No se ha podido confirmar el estado. "+(e instanceof IllegalArgumentException||e instanceof GitHubClient.GitHubFailure?e.getMessage():"Comprueba la conexión y vuelve a intentarlo."));button(result,"Ver solución",()->TroubleshootingActivity.open(this,TroubleshootingActivity.topic(e)));});}});
    }
    @Override protected void onDestroy(){worker.shutdownNow();super.onDestroy();}
}
