package org.morpheflow.manager;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.*;
import androidx.core.graphics.Insets;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.*;
import java.util.*;
import java.util.concurrent.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.*;

/** Native onboarding, including user-authorized import of an exported signing identity. */
public final class BootstrapActivity extends AppCompatActivity {
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private FlowStyle style;private LinearLayout page;private TextView status,repositoryView,keyView,progress,next;private ScrollView setupScroll;private final View[] steps=new View[4];private BootstrapService.SetupState checked;private String checkedRepo="";private SigningImport key;private boolean busy;
    @Override public void onCreate(Bundle saved){
        FlowStyle.apply(this);super.onCreate(saved);style=new FlowStyle(this);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        FlowBackground background=new FlowBackground(this,style);LinearLayout shell=column();background.addView(shell,new FrameLayout.LayoutParams(-1,-1));
        ViewCompat.setOnApplyWindowInsetsListener(shell,(v,insets)->{Insets bars=insets.getInsets(WindowInsetsCompat.Type.systemBars()|WindowInsetsCompat.Type.displayCutout());v.setPadding(bars.left,bars.top,bars.right,bars.bottom);return insets;});
        LinearLayout toolbar=new LinearLayout(this);toolbar.setGravity(Gravity.CENTER_VERTICAL);toolbar.setPadding(dp(16),dp(8),dp(16),dp(8));ImageButton back=new ImageButton(this);back.setContentDescription("Atrás");back.setImageDrawable(style.icon("back",style.ink));back.setBackground(style.shape(style.card,30,false));back.setOnClickListener(v->finish());toolbar.addView(back,new LinearLayout.LayoutParams(dp(44),dp(44)));
        TextView title=label("Primeros pasos",24,true);LinearLayout.LayoutParams heading=new LinearLayout.LayoutParams(0,dp(64),1);heading.setMarginStart(dp(16));toolbar.addView(title,heading);shell.addView(toolbar);
        ScrollView scroll=new ScrollView(this);setupScroll=scroll;scroll.setFillViewport(true);scroll.setOnScrollChangeListener((v,x,y,ox,oy)->background.setScrollOffset(y));page=column();page.setPadding(dp(16),dp(8),dp(16),dp(24));scroll.addView(page);shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        add(label("Tu automatización, paso a paso",24,true));add(label("Cada persona usa su propio repositorio privado y su propia firma. Si ya tienes MorpheFlow funcionando, comprueba su estado y pasa al último paso.",16,false));
        add(label("Tu siguiente paso",20,true));progress=label("",15,false);add(progress);next=label("",16,true);add(next);
        action("Continuar con el siguiente paso",this::continueSetup);
        status=label("○ Pendiente de comprobar. Los pasos se marcan solo después de comprobar el repositorio.",15,false);add(status);showProgress(null);
        add(label("1 · Tu espacio privado",20,true));add(label("Crea un repositorio privado vacío en GitHub. Puedes incluir un README. No necesitas escribir código. Después conecta usuario/repositorio y un acceso personal limitado a ese repositorio.",15,false));
        steps[0]=page.getChildAt(page.getChildCount()-2);
        action("Crear repositorio en GitHub",()->open("https://github.com/new?visibility=private"));
        action("Crear acceso limitado en GitHub",()->open("https://github.com/settings/personal-access-tokens/new"));
        action("Conectar mi repositorio",()->startActivity(new Intent(this,GitHubActivity.class).putExtra("configure_now",true)));
        repositoryView=label("",15,true);add(repositoryView);
        add(label("Para esta preparación: Contents, Workflows y Secrets con lectura y escritura; Actions con lectura. Tras completarla puedes retirar Workflows y Secrets. Para elegir y pausar apps conserva Contents de escritura y Actions de lectura. Nunca compartas el acceso por el chat.",14,false));
        action("Comprobar estado",()->perform(false));
        add(label("2 · Preparar el motor",20,true));add(label("Se añadirán el motor y las comprobaciones cada seis horas. GitHub Actions utiliza la cuota de tu cuenta. Solo se admite un repositorio vacío o con README, LICENSE y .gitignore. Un proyecto o una automatización existente se conservan.",15,false));
        steps[1]=page.getChildAt(page.getChildCount()-2);
        action("Preparar mi automatización",()->new MaterialAlertDialogBuilder(this).setTitle("Preparar "+repository()).setMessage("Se añadirá el motor a tu repositorio privado. No se añaden apps ni se cambia una firma existente. Revisa el repositorio antes de continuar.").setNegativeButton("Cancelar",null).setPositiveButton("Preparar",(d,w)->perform(true)).show());
        add(label("3 · Tu firma de Morphe",20,true));add(label("En Morphe abre Ajustes → Archivos → Clave de firma (según la versión, dentro de Sistema) y exporta tu clave (.p12). Selecciona ese archivo y escribe su contraseña aquí. Se reutiliza la misma clave: no se crea otra identidad. Si ya hay apps configuradas, este paso queda bloqueado para conservar su firma.",15,false));
        steps[2]=page.getChildAt(page.getChildCount()-2);
        action("Abrir Morphe",()->{Intent launch=getPackageManager().getLaunchIntentForPackage("app.morphe.manager");if(launch!=null)startActivity(launch);else status.setText("○ Instala Morphe desde su proyecto oficial para exportar tu clave.");});
        action("Seleccionar clave exportada (.p12)",()->{Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");startActivityForResult(pick,91);});
        keyView=label("○ Ninguna clave seleccionada",14,false);add(keyView);
        action("Guardar firma cifrada en GitHub",this::confirmSigning);
        add(label("La clave se cifra en este dispositivo para GitHub y solo se envía como secretos de Actions. Su contraseña y el archivo no se guardan en la configuración local ni en copias de seguridad. La firma pública sí se guarda en el repositorio. GitHub Actions necesitará descifrar el secreto para firmar tus compilaciones.",14,false));
        add(label("4 · Elige tus apps",20,true));add(label("Conecta una vez la carpeta de copias de Morphe. Tus selecciones aparecerán automáticamente en Aplicaciones. Abre la ficha de cada app que quieras automatizar y comprueba su original y firma una sola vez. Después de la primera compilación podrás conectarla con Obtainium oficial.",15,false));
        action("Conectar Morphe",()->startActivity(new Intent(this,MorpheBridgeActivity.class)));
        action("Ver mis aplicaciones",()->startActivity(new Intent(this,MainActivity.class).putExtra("show_apps",true).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP)));
        // The last section's existing action remains at the bottom; errors stay near the top.
        for(int i=0;i<page.getChildCount();i++){View v=page.getChildAt(i);if(v instanceof TextView && "4 · Elige tus apps".contentEquals(((TextView)v).getText()))steps[3]=v;}
        setContentView(background);shell.post(()->ViewCompat.requestApplyInsets(shell));
    }
    private int dp(int n){return style.dp(n);}private LinearLayout column(){LinearLayout result=new LinearLayout(this);result.setOrientation(LinearLayout.VERTICAL);return result;}
    private TextView label(String text,int size,boolean bold){TextView view=new TextView(this);view.setText(text);view.setTextSize(size*getSharedPreferences("appearance",0).getFloat("scale",1f));view.setTextColor(bold?style.ink:style.muted);view.setGravity(Gravity.CENTER_VERTICAL);if(bold)view.setTypeface(view.getTypeface(),android.graphics.Typeface.BOLD);return view;}
    private void add(View view){LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);params.setMargins(0,dp(8),0,dp(8));page.addView(view,params);}
    private void action(String text,Runnable callback){MaterialButton button=new MaterialButton(this);button.setText(text);button.setAllCaps(false);button.setMinHeight(dp(52));button.setGravity(Gravity.CENTER);button.setOnClickListener(v->{if(!busy)callback.run();});add(button);}
    private String repository(){return getSharedPreferences("manager_state",0).getString("github_repository","");}
    private void showProgress(BootstrapService.SetupState state){checked=state;checkedRepo=repository();progress.setText(state==null?"○ 1 · Repositorio privado\n○ 2 · Motor de automatización\n○ 3 · Firma de Morphe\n○ 4 · Tus apps":state.checklist());next.setText(state==null?(GitHubClient.repository(repository())==null?"Empieza conectando tu repositorio en el paso 1.":"Comprueba tu repositorio para saber qué pasos ya tienes terminados."):state.nextAction());}
    private void continueSetup(){if(GitHubClient.repository(repository())==null){startActivity(new Intent(this,GitHubActivity.class).putExtra("configure_now",true));return;}if(checked==null||!repository().equals(checkedRepo)){perform(false);return;}View anchor=steps[checked.nextStep()-1];if(anchor!=null)setupScroll.smoothScrollTo(0,anchor.getTop());}
    private void post(Runnable run){runOnUiThread(()->{if(!isDestroyed()&&!isFinishing())run.run();});}
    private void working(String text){busy=true;showProgress(null);status.setTextColor(style.muted);status.setText(text);}
    private void done(String text,boolean success){busy=false;status.setTextColor(success?((getResources().getConfiguration().uiMode&48)==32?0xFFAFE2B1:0xFF216B2C):((getResources().getConfiguration().uiMode&48)==32?0xFFFFB4AB:0xFFB3261E));status.setText((success?"":"✕ ")+text+"\n"+java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT,java.text.DateFormat.SHORT).format(new Date()));}
    private String error(Exception e){return e instanceof IllegalArgumentException||e instanceof GitHubClient.GitHubFailure?e.getMessage():"No se pudo completar. Comprueba la conexión y los permisos antes de reintentar.";}
    static Map<String,String> template(android.content.Context context) throws Exception {
        Map<String,String> files=new LinkedHashMap<>();int total=0;
        try(ZipInputStream zip=new ZipInputStream(context.getAssets().open("engine-starter.zip"))){ZipEntry entry;while((entry=zip.getNextEntry())!=null){String name=entry.getName();if(entry.isDirectory()||name.startsWith("/")||name.contains("..")||name.contains("\\")||files.size()>=100)throw new IllegalArgumentException("El paquete del motor no es válido.");ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;while((n=zip.read(buf))!=-1){total+=n;if(total>2097152)throw new IllegalArgumentException("El paquete del motor supera su límite.");out.write(buf,0,n);}if(files.put(name,out.toString("UTF-8"))!=null)throw new IllegalArgumentException("Archivo repetido en el motor.");}}
        if(!files.containsKey(".morpheflow/engine.json")||!files.containsKey(".github/workflows/reddit.yml"))throw new IllegalArgumentException("El paquete del motor está incompleto.");return files;
    }
    private void perform(boolean prepare){
        String repo=repository();if(GitHubClient.repository(repo)==null){done("Conecta primero tu repositorio privado en el paso 1.",false);return;}
        showProgress(null);working(prepare?"Preparando el motor…":"Comprobando el repositorio…");worker.execute(()->{try{String token=new PrivateAccess(this).read(repo);BootstrapService service=BootstrapService.github(repo,token);if(prepare)service.prepare(template(this));BootstrapService.SetupState result=service.inspectState();post(()->{if(!repo.equals(repository())){showProgress(null);done("El repositorio ha cambiado. Comprueba el nuevo antes de continuar.",false);return;}showProgress(result);done(result.summary+"\nLa consulta no comprueba permisos de escritura ni la instalación de tus apps.",true);});}catch(Exception e){post(()->{showProgress(null);done(error(e),false);});}});
    }
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request!=91||result!=Activity.RESULT_OK||data==null||data.getData()==null)return;Uri uri=data.getData();
        TextInputLayout box=new TextInputLayout(this);box.setHint("Contraseña de la clave exportada");box.setPadding(dp(24),dp(8),dp(24),0);TextInputEditText password=new TextInputEditText(this);password.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);password.setSaveEnabled(false);password.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);box.addView(password);
        androidx.appcompat.app.AlertDialog dialog=new MaterialAlertDialogBuilder(this).setTitle("Abrir tu clave de Morphe").setMessage("La contraseña solo se usa para abrir el archivo que has seleccionado.").setView(box).setNegativeButton("Cancelar",null).setPositiveButton("Abrir",(d,w)->{char[] chars=new char[password.length()];password.getText().getChars(0,password.length(),chars,0);password.setText("");working("Comprobando la clave exportada…");worker.execute(()->{try(InputStream input=getContentResolver().openInputStream(uri)){SigningImport imported=SigningImport.read(input,chars);runOnUiThread(()->{if(isDestroyed()||isFinishing()){imported.close();return;}if(key!=null)key.close();key=imported;keyView.setText("✓ Clave leída · certificado SHA-256\n"+key.certificate);done("Clave leída. Revisa el repositorio antes de enviarla cifrada.",true);});}catch(Exception e){post(()->done(error(e),false));}finally{Arrays.fill(chars,'\0');}});}).create();dialog.setOnDismissListener(d->password.setText(""));dialog.show();
    }
    private void confirmSigning(){String repo=repository();if(key==null){done("Selecciona primero la clave exportada.",false);return;}if(GitHubClient.repository(repo)==null){done("Conecta primero tu repositorio privado.",false);return;}
        new MaterialAlertDialogBuilder(this).setTitle("Guardar tu firma en "+repo).setMessage("Se enviará cifrada tu clave exportada a los secretos de GitHub Actions de este repositorio privado. Se conserva su certificado:\n"+key.certificate+"\n\nAutoriza solo si este es tu repositorio y aceptas usar GitHub Actions para firmar. Una firma ya preparada o con apps configuradas no se sustituirá.").setNegativeButton("Cancelar",null).setPositiveButton("Cifrar y guardar",(d,w)->upload(repo)).show();
    }
    private void upload(String repo){SigningImport selected=key;if(selected==null)return;key=null;String session=getSharedPreferences("bootstrap_state",0).getString("session_"+repo,"");if(session.isEmpty()){session=UUID.randomUUID().toString();getSharedPreferences("bootstrap_state",0).edit().putString("session_"+repo,session).apply();}final String setupId=session;
        working("Cifrando y preparando tu firma en GitHub…");worker.execute(()->{try{BootstrapService.github(repo,new PrivateAccess(this).read(repo)).signing(selected,setupId);post(()->{keyView.setText("✓ Firma preparada en GitHub. Clave local descartada.");done("✓ Motor y firma preparados. Ya puedes importar tus selecciones y elegir las apps.",true);});}catch(Exception e){post(()->{keyView.setText("○ Clave local descartada. Si quedó pendiente, vuelve a seleccionar la misma clave para reintentar desde este dispositivo.");done(error(e),false);});}finally{selected.close();}});
    }
    private void open(String url){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(android.content.ActivityNotFoundException e){done("No hay un navegador disponible.",false);}}
    @Override protected void onResume(){super.onResume();if(repositoryView!=null)repositoryView.setText(repository().isEmpty()?"○ Repositorio sin conectar":repository());if(progress!=null&&!repository().equals(checkedRepo)){showProgress(null);status.setText("○ Repositorio cambiado. Vuelve a comprobar su estado.");}}
    @Override protected void onDestroy(){if(key!=null)key.close();worker.shutdownNow();super.onDestroy();}
}
