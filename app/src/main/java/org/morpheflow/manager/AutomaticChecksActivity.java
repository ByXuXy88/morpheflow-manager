package org.morpheflow.manager;
import android.content.*;
import android.os.Bundle;
import android.widget.*;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import java.util.concurrent.*;

public final class AutomaticChecksActivity extends FlowPageActivity {
    private final ExecutorService worker=Executors.newSingleThreadExecutor();private TextView status;private MaterialSwitch toggle;private boolean changing;
    private final SharedPreferences.OnSharedPreferenceChangeListener changed=(p,k)->runOnUiThread(this::refresh);
    public void onCreate(Bundle b){super.onCreate(b);createPage("Comprobaciones automáticas");text("GitHub comprueba tus apps cada seis horas. Si pasan siete horas sin que inicie una comprobación automática, Flow puede solicitar una desde el móvil. No necesita el PC ni otra cuenta.");
        text("Android puede retrasar el trabajo de fondo. Se utiliza la carpeta de Morphe conectada y el acceso actual a GitHub. No cambia tus parches elegidos ni instala apps por sí solo.");
        toggle=new MaterialSwitch(this);toggle.setText("Respaldar las comprobaciones desde el móvil");toggle.setTextColor(style.ink);add(page,toggle);status=label("",15,false);add(page,status);
        toggle.setOnCheckedChangeListener((v,on)->{if(changing)return;if(!on){try{AutomaticChecks.enable(this,AppCatalog.repository(this),false);}catch(IllegalArgumentException ignored){}refresh();return;}new MaterialAlertDialogBuilder(this).setTitle("Activar respaldo automático").setMessage("Si falta una comprobación automática de GitHub, Flow guardará una pequeña solicitud en tu repositorio privado. Puede iniciar una compilación y consumir minutos de GitHub. Se evitan solicitudes repetidas y se respeta un workflow pausado. Prepararlo necesita Contents y Workflows de escritura una vez; después usa Contents de escritura y Actions de lectura.").setPositiveButton("Preparar y activar",(d,w)->prepare()).setNegativeButton("Cancelar",(d,w)->refresh()).setOnCancelListener(d->refresh()).show();});
        button("GitHub y compilaciones",()->startActivity(new Intent(this,GitHubActivity.class)));button("Conectar carpeta de Morphe",()->startActivity(new Intent(this,MorpheBridgeActivity.class)));button("Problemas y soluciones",()->TroubleshootingActivity.open(this,"updates"));AutomaticChecks.prefs(this).registerOnSharedPreferenceChangeListener(changed);refresh();
    }
    private void refresh(){if(status==null||isDestroyed())return;changing=true;toggle.setChecked(AutomaticChecks.enabled(this,AppCatalog.repository(this)));changing=false;status.setText(AutomaticChecks.label(this));}
    private void prepare(){String repo=AppCatalog.repository(this);toggle.setEnabled(false);status.setText("Preparando el respaldo sin modificar tus apps ni tu firma…");worker.execute(()->{try{if(!MorpheBridge.connected(this))throw new IllegalArgumentException("Conecta primero la carpeta de Morphe.");String token=new PrivateAccess(this).read(repo);if(token.isEmpty())throw new IllegalArgumentException("Conecta primero GitHub.");AutomaticChecks.prepare((method,path,body)->new org.json.JSONObject(GitHubClient.api(repo,path,token,method,body)));if(!repo.equals(AppCatalog.repository(this)))throw new IllegalArgumentException("El repositorio cambió; vuelve a revisarlo.");AutomaticChecks.enable(this,repo,true);runOnUiThread(()->{toggle.setEnabled(true);refresh();});}catch(Exception e){runOnUiThread(()->{toggle.setEnabled(true);refresh();status.setText("No se ha activado. "+(e instanceof IllegalArgumentException?e.getMessage():"Revisa Contents y Workflows de escritura para preparar el respaldo. La configuración actual se conserva."));});}});}
    protected void onResume(){super.onResume();refresh();}
    protected void onDestroy(){AutomaticChecks.prefs(this).unregisterOnSharedPreferenceChangeListener(changed);worker.shutdownNow();super.onDestroy();}
}
