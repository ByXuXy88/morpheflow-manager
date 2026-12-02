package org.morpheflow.manager;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class GitHubActivity extends AppCompatActivity {
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private LinearLayout page, runsView;
    private TextView repositoryView, status, connectionBadge;
    private ConnectionState connection;
    private Button refresh, configs;
    private boolean busy;
    private String repository;
    private PrivateAccess access;
    private FlowStyle design;

    @Override public void onCreate(Bundle state) {
        FlowStyle.apply(this);
        super.onCreate(state);
        design = new FlowStyle(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        access = new PrivateAccess(this);
        connection = new ConnectionState(this);
        repository = getSharedPreferences("manager_state", 0).getString("github_repository", "");
        FlowBackground backdrop=new FlowBackground(this,design);
        LinearLayout shell=new LinearLayout(this);shell.setOrientation(LinearLayout.VERTICAL);backdrop.addView(shell,new android.widget.FrameLayout.LayoutParams(-1,-1));
        LinearLayout toolbar=new LinearLayout(this);toolbar.setGravity(android.view.Gravity.CENTER_VERTICAL);toolbar.setPadding(dp(16),dp(8),dp(16),dp(8));
        android.widget.ImageButton back=new android.widget.ImageButton(this);back.setContentDescription("Atrás");back.setImageDrawable(design.icon("back",design.ink));back.setBackground(design.shape(design.card,30,false));back.setOnClickListener(v->finish());toolbar.addView(back,new LinearLayout.LayoutParams(dp(44),dp(44)));
        TextView title=new TextView(this);title.setText("GitHub y compilaciones");title.setTextColor(design.ink);title.setTextSize(24);title.setMaxLines(1);title.setTypeface(title.getTypeface(),android.graphics.Typeface.BOLD);title.setGravity(android.view.Gravity.CENTER_VERTICAL);
        androidx.core.widget.TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(title,18,24,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        LinearLayout.LayoutParams titleParams=new LinearLayout.LayoutParams(0,dp(64),1);titleParams.setMarginStart(dp(16));toolbar.addView(title,titleParams);shell.addView(toolbar);
        ScrollView scroll = new ScrollView(this);scroll.setFillViewport(true);scroll.setOnScrollChangeListener((v,x,y,oldX,oldY)->backdrop.setScrollOffset(y));
        page = new LinearLayout(this); page.setOrientation(LinearLayout.VERTICAL); page.setPadding(dp(20), dp(8), dp(20), dp(24));

        scroll.addView(page);
        ViewCompat.setOnApplyWindowInsetsListener(shell, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom); return insets;
        });
        text("Consulta tu automatización desde la app.", 16);
        repositoryView = text(repository.isEmpty() ? "Repositorio sin configurar" : repository, 18);
        connectionBadge = text(connection.label(repository), 14);
        refreshConnectionBadge();
        button("Configurar repositorio", v -> configure());
        button("Ayuda para conectar", v -> showConnectionHelp());
        button("Preparación inicial",v->startActivity(new Intent(this,BootstrapActivity.class)));
        button("Problemas y soluciones", v -> TroubleshootingActivity.open(this,null));
        refresh = button("Consultar compilaciones", v -> loadRuns());
        configs = button("Buscar configuraciones de Obtainium", v -> loadConfigs());
        button("Abrir GitHub Actions", v -> openActions());
        button("Quitar acceso guardado", v -> new MaterialAlertDialogBuilder(this)
            .setTitle("Quitar acceso de este gestor")
            .setMessage("Se borrará la credencial guardada en esta app. El acceso de Obtainium y la automatización de GitHub se conservan.")
            .setNegativeButton("Cancelar", null).setPositiveButton("Quitar", (d,w) -> {
                access.clear(); connection.reset(); refreshConnectionBadge(); runsView.removeAllViews(); status.setText("Acceso local retirado. La credencial no se ha revocado en GitHub.");
            }).show());
        status = text("Pulsa Consultar para obtener datos actuales. No se han consultado compilaciones todavía.", 16);
        runsView = new LinearLayout(this); runsView.setOrientation(LinearLayout.VERTICAL); page.addView(runsView);
        text("El acceso es opcional para repositorios públicos. Para uno privado, usa una credencial limitada al repositorio con Actions de lectura y Contents de lectura. Para guardar la elección de apps, Contents requiere escritura. Se cifra con Android Keystore y solo se envía a api.github.com. La clave de firma solo se selecciona, si tú lo decides, en Preparación inicial. No se extrae el acceso de Obtainium.", 14);
        shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(backdrop);shell.post(()->ViewCompat.requestApplyInsets(shell));
        if(getIntent().getBooleanExtra("configure_now",false))shell.post(this::configure);
        if(getIntent().getBooleanExtra("show_help",false))shell.post(this::showConnectionHelp);
    }

    private int dp(int value) { return (int)(value * getResources().getDisplayMetrics().density + 0.5f); }
    private TextView text(String value, int size) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size * getSharedPreferences("appearance",0).getFloat("scale",1f)); t.setTextColor(design.ink); t.setPadding(0,dp(10),0,dp(10)); page.addView(t); return t;
    }
    private Button button(String value, View.OnClickListener action) {
        com.google.android.material.button.MaterialButton b = new com.google.android.material.button.MaterialButton(this); b.setText(value); b.setAllCaps(false); b.setCornerRadius(dp(24)); b.setOnClickListener(action); b.setGravity(android.view.Gravity.CENTER); b.setMinHeight(dp(52)); b.setPadding(dp(16),dp(8),dp(16),dp(8)); LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);params.setMargins(0,dp(4),0,dp(4));page.addView(b,params); return b;
    }
    private boolean ready() {
        if (busy) return false;
        if (GitHubClient.repository(repository) == null) { configure(); return false; }
        return true;
    }
    private void showConnectionHelp(){
        new MaterialAlertDialogBuilder(this).setTitle("Conectar paso a paso")
            .setMessage("1 · Tu espacio de automatización\nUsa tu propio repositorio privado de MorpheFlow. Para consultar uno existente, debe tener el motor y la firma preparados. Si todavía no lo tienes, abre Preparación inicial: podrás preparar un repositorio privado vacío e importar la clave que tú exportes de Morphe.\n\n"
                +"2 · Un acceso solo para ese repositorio\nEn GitHub, crea un acceso personal de permisos detallados y elige únicamente ese repositorio. Acciones (Actions): lectura. Contenidos (Contents): lectura para consultar; lectura y escritura si quieres guardar qué apps automatizar.\n\n"
                +"3 · Conecta desde este gestor\nEn Configurar repositorio, introduce usuario/repositorio y pega el acceso en su campo protegido. No lo envíes por el chat ni lo incluyas en una copia de configuración. La clave de firma no se introduce aquí.\n\n"
                +"4 · Comprueba y elige tus apps\nPulsa Consultar compilaciones. El estado y la fecha muestran la última comprobación; un estado verde de consulta no confirma permiso de escritura. Después conecta la carpeta de copias de Morphe desde Ajustes → Conexiones. Las selecciones aparecerán en Aplicaciones; abre la ficha de cada app que quieras preparar. Solo se automatizará lo que elijas y confirmes.\n\n"
                +"Si GitHub rechaza guardar, revisa Contenidos: lectura y escritura. No hacen falta permisos de administración ni acceso a otros repositorios.")
            .setNegativeButton("Cerrar",null).setPositiveButton("Configurar",(d,w)->configure())
            .setNeutralButton("Abrir GitHub",(d,w)->{
                String normalized=GitHubClient.repository(repository);
                try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(normalized==null?"https://github.com/":"https://github.com/"+normalized)));}
                catch(android.content.ActivityNotFoundException e){status.setText("Abre GitHub en tu navegador para revisar el repositorio y sus permisos.");}
            }).show();
    }
    private void configure() {
        if (busy) return;
        LinearLayout form = new LinearLayout(this); form.setOrientation(LinearLayout.VERTICAL); form.setPadding(dp(24),dp(8),dp(24),0);
        TextInputLayout repoBox = new TextInputLayout(this); repoBox.setHint("usuario/repositorio");
        TextInputEditText repo = new TextInputEditText(this); repo.setSingleLine(true); repo.setText(repository); repoBox.addView(repo); form.addView(repoBox);
        TextInputLayout tokenBox = new TextInputLayout(this); tokenBox.setHint("Acceso de GitHub (opcional)");
        TextInputEditText token = new TextInputEditText(this); token.setSingleLine(true); token.setSaveEnabled(false);
        token.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        token.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD); tokenBox.addView(token); form.addView(tokenBox);
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this).setTitle("Conectar GitHub")
            .setMessage("Pega aquí el acceso para conectar tu repositorio privado. Si dejas el campo vacío, se conserva el acceso guardado para ese mismo repositorio. No lo envíes por el chat.")
            .setView(form).setNegativeButton("Cancelar", null).setPositiveButton("Guardar", null).create();
        dialog.setOnShowListener(d -> {
            dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            dialog.getButton(-1).setOnClickListener(v -> {
                String normalized = GitHubClient.repository(repo.getText() == null ? "" : repo.getText().toString());
                if (normalized == null) { repoBox.setError("Usa usuario/repositorio o su URL de GitHub."); return; }
                String value = token.getText() == null ? "" : token.getText().toString().trim();
                try {
                    if (!value.isEmpty()) access.save(value, normalized);
                    else if (!normalized.equals(repository)) access.clear();
                    if(!value.isEmpty() || !normalized.equals(repository)) connection.reset();
                    repository = normalized;
                    refreshConnectionBadge();
                    getSharedPreferences("manager_state",0).edit().putString("github_repository",repository).apply();
                    repositoryView.setText(repository); token.setText(""); runsView.removeAllViews();
                    status.setText("Configuración guardada. Pulsa Consultar para verificar el acceso."); dialog.dismiss();
                } catch (Exception e) { tokenBox.setError("No se pudo guardar de forma segura. Revisa el acceso e inténtalo de nuevo."); }
            });
        });
        dialog.setOnDismissListener(d -> token.setText("")); dialog.show();
    }
    private boolean dark() {return (getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)==android.content.res.Configuration.UI_MODE_NIGHT_YES;}
    private void refreshConnectionBadge() {if(connectionBadge!=null){connectionBadge.setText(connection.label(repository));connectionBadge.setTextColor(connection.color(repository,dark()));}}
    private void verified() {connection.record(repository,true);refreshConnectionBadge();}
    private void working(String message) {
        busy = true; refresh.setEnabled(false); configs.setEnabled(false); status.setText(message);
    }
    private void complete(Runnable update) {
        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) return;
            busy = false; refresh.setEnabled(true); configs.setEnabled(true); update.run();
        });
    }
    private void failure(Exception e) {
        final String message = e instanceof GitHubClient.GitHubFailure || e instanceof IntegrationLinks.SensitiveConfig ? e.getMessage() : "No se pudo consultar GitHub. Comprueba la conexión y el acceso guardado.";
        complete(() -> { connection.record(repository,false); refreshConnectionBadge(); runsView.removeAllViews(); status.setText(message + " No hay un estado actualizado verificado."); new MaterialAlertDialogBuilder(this).setTitle("No se pudo completar la consulta").setMessage(message).setNegativeButton("Cerrar",null).setPositiveButton("Ver solución",(d,w)->TroubleshootingActivity.open(this,TroubleshootingActivity.topic(e))).show(); });
    }
    private void loadRuns() {
        if (!ready()) return;
        working("Consultando GitHub…");
        worker.execute(() -> {
            try {
                JSONArray runs = GitHubClient.runs(repository, access.read(repository));
                complete(() -> {
                    verified();
                    runsView.removeAllViews();
                    status.setText(runs.length() == 0 ? "Consulta completada: no hay ejecuciones visibles." : "Consulta completada ahora · últimas " + runs.length() + " ejecuciones");
                    for (int i = 0; i < runs.length(); i++) {
                        JSONObject run = runs.optJSONObject(i); if (run == null) continue;
                        TextView row = new TextView(this); row.setTextSize(16); row.setTextColor(design.ink); row.setBackground(design.shape(design.card,20,true)); row.setPadding(dp(16),dp(14),dp(16),dp(14));
                        String value = run.optString("conclusion");
                        if (value.equals("null") || value.isEmpty()) value = run.optString("status");
                        row.setText(("success".equals(value)?"✓ ":"failure".equals(value)||"timed_out".equals(value)?"✕ ":"○ ")+run.optString("name") + " · #" + run.optInt("run_number") + "\n" + translate(value) + "\n" + displayDate(run.optString("updated_at")));
                        row.setTextColor("success".equals(value)?(dark()?0xFFAFE2B1:0xFF216B2C):"failure".equals(value)||"timed_out".equals(value)?(dark()?0xFFFFB4AB:0xFFB3261E):design.ink);
                        row.setOnClickListener(v->loadJobs(run.optLong("id"),run.optInt("run_number")));
                        row.setContentDescription(row.getText()+". Ver resultado por aplicación");
                        LinearLayout.LayoutParams rowParams=new LinearLayout.LayoutParams(-1,-2);rowParams.setMargins(0,0,0,dp(8));runsView.addView(row,rowParams);
                    }
                });
            } catch (Exception e) { failure(e); }
        });
    }
    private void loadJobs(long runId,int number){
        if(!ready())return;working("Leyendo el resultado por aplicación…");
        worker.execute(()->{try{
            JSONArray jobs=GitHubClient.jobs(repository,runId,access.read(repository));
            complete(()->{verified();StringBuilder result=new StringBuilder();
                for(int i=0;i<jobs.length();i++){JSONObject job=jobs.optJSONObject(i);if(job==null)continue;
                    String value=job.optString("conclusion");if(value.isEmpty()||value.equals("null"))value=job.optString("status");
                    result.append(value.equals("success")?"✓ ":value.equals("failure")||value.equals("timed_out")?"✕ ":"○ ").append(job.optString("name")).append("\n").append(translate(value)).append("\n\n");
                }
                status.setText("Resultado de la comprobación #"+number+" consultado ahora.");
                new MaterialAlertDialogBuilder(this).setTitle("Comprobación #"+number).setMessage(result.length()==0?"Todavía no hay trabajos visibles.":result.toString()).setPositiveButton("Cerrar",null).show();
            });
        }catch(Exception e){failure(e);}});
    }
    private static String displayDate(String raw){try{return java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT,java.text.DateFormat.SHORT).format(java.util.Date.from(java.time.Instant.parse(raw)));}catch(Exception ignored){return "Fecha sin verificar";}}
    static String translate(String state) {
        switch(state) {
            case "success": return "Completada correctamente";
            case "failure": return "Ha fallado";
            case "in_progress": return "En ejecución";
            case "queued": case "waiting": case "pending": return "En cola";
            case "completed": return "Completada";
            case "action_required": return "Requiere atención";
            case "neutral": return "Completada sin resultado concluyente";
            case "cancelled": return "Cancelada";
            case "skipped": return "Omitida";
            case "timed_out": return "Tiempo agotado";
            default: return state;
        }
    }
    private void loadConfigs() {
        if (!ready()) return;
        working("Buscando en la carpeta client de tu repositorio…");
        worker.execute(() -> {
            try {
                JSONArray files = GitHubClient.configs(repository, access.read(repository));
                complete(() -> {
                    verified();
                    status.setText(files.length() + " configuraciones de Obtainium encontradas.");
                    if (files.length() == 0) return;
                    String[] names = new String[files.length()];
                    for (int i=0;i<names.length;i++) names[i]=files.optJSONObject(i).optString("name");
                    new MaterialAlertDialogBuilder(this).setTitle("Selecciona una configuración")
                        .setItems(names,(d,w) -> downloadConfig(names[w])).setNegativeButton("Cancelar",null).show();
                });
            } catch (Exception e) { failure(e); }
        });
    }
    private void downloadConfig(String name) {
        if (!ready()) return;
        working("Leyendo y validando la configuración…");
        worker.execute(() -> {
            try {
                List<String> links = IntegrationLinks.importFeeds(GitHubClient.config(repository,name,access.read(repository)));
                complete(() -> { verified(); new MaterialAlertDialogBuilder(this).setTitle("Guardar " + links.size() + " configuraciones")
                    .setMessage("Se guardarán en este gestor conservando filtros y opciones. No se modifica Obtainium ni se instala ninguna app.")
                    .setNegativeButton("Cancelar",null).setPositiveButton("Guardar",(d,w) -> {
                        android.content.SharedPreferences prefs = getSharedPreferences("manager_state",0);
                        try {
                            JSONArray feeds = new JSONArray(prefs.getString("update_feeds","[]"));
                            java.util.LinkedHashSet<String> unique = new java.util.LinkedHashSet<>();
                            for(int i=0;i<feeds.length();i++) unique.add(feeds.getString(i));
                            int before = unique.size(); unique.addAll(links);
                            prefs.edit().putString("update_feeds",new JSONArray(unique).toString()).apply();
                            status.setText((unique.size()-before) + " configuraciones añadidas. Vuelve a la pantalla principal para abrirlas en Obtainium.");
                        } catch(Exception e) { status.setText("No se pudo guardar. No se han modificado las configuraciones existentes."); }
                    }).show(); });
            } catch (Exception e) { failure(e); }
        });
    }
    private void openActions() {
        if (GitHubClient.repository(repository)==null) { configure(); return; }
        try { startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://github.com/"+repository+"/actions"))); }
        catch (android.content.ActivityNotFoundException e) { status.setText("No hay un navegador disponible para abrir GitHub."); }
    }
    @Override protected void onDestroy() { worker.shutdownNow(); super.onDestroy(); }
}

