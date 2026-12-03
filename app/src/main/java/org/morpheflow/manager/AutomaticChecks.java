package org.morpheflow.manager;

import android.content.*;
import org.json.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicBoolean;

/** Opt-in, repository-bound recovery of missing automatic cloud checks. Never edits profiles. */
final class AutomaticChecks {
    static final String PATH=".morpheflow/check-request.json",MESSAGE="MorpheFlow automatic check";
    static final long HOUR=3600000L,STALE=7*HOUR,COOLDOWN=6*HOUR;
    static final int STARTUP_JOB=60202;
    private static final AtomicBoolean running=new AtomicBoolean();
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("automatic_checks",0);}
    static boolean enabled(Context c,String repo){return !repo.isEmpty()&&repo.equals(prefs(c).getString("enabled_repository",""));}
    static void enable(Context c,String repo,boolean value){
        if(GitHubClient.repository(repo)==null||!repo.equals(AppCatalog.repository(c)))throw new IllegalArgumentException("Conecta primero el repositorio correcto.");
        if(value&&!MorpheBridge.connected(c))throw new IllegalArgumentException("Conecta primero la carpeta de Morphe para las comprobaciones de fondo.");
        if(value){boolean first=!enabled(c,repo);prefs(c).edit().putString("enabled_repository",repo).putString("state","waiting").remove("attempt").commit();MorpheBridge.schedule(c);if(first)c.getSystemService(android.app.job.JobScheduler.class).schedule(new android.app.job.JobInfo.Builder(STARTUP_JOB,new ComponentName(c,AutomaticChecksJob.class)).setMinimumLatency(30000).setOverrideDeadline(120000).setRequiredNetworkType(android.app.job.JobInfo.NETWORK_TYPE_ANY).build());}
        else if(enabled(c,repo)){prefs(c).edit().remove("enabled_repository").putString("state","off").commit();c.getSystemService(android.app.job.JobScheduler.class).cancel(STARTUP_JOB);}
    }
    static long timestamp(String value)throws Exception {return Instant.parse(value).toEpochMilli();}
    static String decision(long now,JSONArray runs,String branch,JSONObject request)throws Exception{
        if(request!=null){if(request.optInt("schemaVersion")!=1||!"morpheflow-manager".equals(request.optString("source")))return "review";long at=timestamp(request.getString("requestedAt"));if(at>now+5*60000L)return "clock";if(now-at<COOLDOWN)return "pending";}
        for(int i=0;i<runs.length();i++){
            JSONObject run=runs.getJSONObject(i);if(!branch.equals(run.optString("head_branch")))continue;
            long at=timestamp(run.getString("created_at"));if(at>now+5*60000L)return "clock";
            if(!"completed".equals(run.optString("status")))return "busy";
            boolean automatic="schedule".equals(run.optString("event"))||("push".equals(run.optString("event"))&&run.optJSONObject("head_commit")!=null&&run.getJSONObject("head_commit").optString("message").startsWith(MESSAGE));
            if(automatic&&now-at<STALE)return "recent";
        }
        return "request";
    }
    static String decode(JSONObject file)throws Exception{
        if(!"base64".equals(file.optString("encoding"))||file.optLong("size",0)>65536)throw new IllegalArgumentException("La preparación necesita revisión.");
        return StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(android.util.Base64.decode(file.getString("content"),android.util.Base64.DEFAULT))).toString();
    }
    static String supportedWorkflow(String workflow,String branch){
        String s=workflow.replace("\r\n","\n");
        String header="on:\n  push:\n    branches: [main]\n    paths:\n      - '"+PATH+"'\n  workflow_dispatch:";
        if(branch.equals("main")&&s.contains(header))return s;
        if(!branch.equals("main")||!s.contains("on:\n  workflow_dispatch:")||java.util.regex.Pattern.compile("(?m)^  push:").matcher(s).find())throw new IllegalArgumentException("El workflow está personalizado. Se conserva sin modificarlo; necesita revisión para añadir el respaldo.");
        return s.replace("on:\n  workflow_dispatch:","on:\n  push:\n    branches: [main]\n    paths:\n      - '"+PATH+"'\n  workflow_dispatch:");
    }
    static void prepare(BootstrapService.Api api)throws Exception{
        JSONObject metadata=api.call("GET","",null);if(!metadata.optBoolean("private"))throw new IllegalArgumentException("El repositorio debe ser privado.");String branch=BootstrapService.branch(metadata);
        String parent=api.call("GET","/git/ref/heads/"+branch,null).getJSONObject("object").getString("sha");JSONObject commit=api.call("GET","/git/commits/"+parent,null);
        JSONObject marker=new JSONObject(decode(api.call("GET","/contents/.morpheflow/engine.json?ref="+parent,null)));if(marker.optInt("schemaVersion")!=2)throw new IllegalArgumentException("Prepara primero un motor compatible.");
        String old=decode(api.call("GET","/contents/.github/workflows/reddit.yml?ref="+parent,null)),updated=supportedWorkflow(old,branch);if(marker.optBoolean("automaticCheckRequests")&&old.equals(updated))return;
        marker.put("automaticCheckRequests",true);JSONArray files=new JSONArray().put(new JSONObject().put("path",".github/workflows/reddit.yml").put("mode","100644").put("type","blob").put("content",updated)).put(new JSONObject().put("path",".morpheflow/engine.json").put("mode","100644").put("type","blob").put("content",marker.toString()+"\n"));
        JSONObject tree=api.call("POST","/git/trees",new JSONObject().put("base_tree",commit.getJSONObject("tree").getString("sha")).put("tree",files));
        JSONObject next=api.call("POST","/git/commits",new JSONObject().put("message","Enable opt-in automatic check recovery").put("tree",tree.getString("sha")).put("parents",new JSONArray().put(parent)));
        api.call("PATCH","/git/refs/heads/"+branch,new JSONObject().put("sha",next.getString("sha")).put("force",false));
    }
    static void check(Context context){
        Context c=context.getApplicationContext();String repo=AppCatalog.repository(c);SharedPreferences p=prefs(c);long now=System.currentTimeMillis();if(!enabled(c,repo)||!MorpheBridge.connected(c)||now-p.getLong("attempt",0)<15*60000L||!running.compareAndSet(false,true))return;
        p.edit().putString("repository",repo).putLong("attempt",now).commit();
        try{
            String token=new PrivateAccess(c).read(repo);if(token.isEmpty())throw new GitHubClient.GitHubFailure("Revisa el acceso a GitHub.");
            JSONObject info=new JSONObject(GitHubClient.read(repo,"",token));if(!info.optBoolean("private"))throw new IllegalArgumentException("El repositorio debe seguir siendo privado.");String branch=BootstrapService.branch(info);
            if(!GitHubClient.contentObject(repo,".morpheflow/engine.json",token).optBoolean("automaticCheckRequests")){record(c,repo,"engine");return;}
            if(!"active".equals(new JSONObject(GitHubClient.read(repo,"/actions/workflows/reddit.yml",token)).optString("state"))){record(c,repo,"paused");return;}
            if(AppCatalog.hasSnapshot(c)){JSONArray apps=AppCatalog.known(c);int active=0;for(int i=0;i<apps.length();i++)if(apps.getJSONObject(i).optBoolean("enabled"))active++;if(active==0){record(c,repo,"no_apps");return;}}
            JSONObject file=null,request=null;
            try{file=new JSONObject(GitHubClient.read(repo,"/contents/"+PATH,token));request=new JSONObject(decode(file));}catch(GitHubClient.GitHubFailure error){if(error.code!=404)throw error;}
            JSONArray runs=new JSONObject(GitHubClient.read(repo,"/actions/workflows/reddit.yml/runs?per_page=30",token)).getJSONArray("workflow_runs");String choice=decision(now,runs,branch,request);if(!choice.equals("request")){record(c,repo,choice);return;}
            if(!enabled(c,repo)||!repo.equals(AppCatalog.repository(c))||Thread.currentThread().isInterrupted())return;
            JSONObject document=new JSONObject().put("schemaVersion",1).put("source","morpheflow-manager").put("requestedAt",Instant.ofEpochMilli(now).toString()).put("requestId",java.util.UUID.randomUUID().toString());
            JSONObject body=BootstrapService.content(MESSAGE,document.toString()+"\n",file==null?null:file.getString("sha")).put("branch",branch);
            GitHubClient.api(repo,"/contents/"+PATH,token,"PUT",body);if(repo.equals(AppCatalog.repository(c)))p.edit().putLong("requested",now).commit();record(c,repo,"requested");
        }catch(Exception error){if(repo.equals(AppCatalog.repository(c)))p.edit().putString("topic",TroubleshootingActivity.topic(error)).apply();record(c,repo,"error");}
        finally{running.set(false);}
    }
    private static void record(Context c,String repo,String state){if(repo.equals(AppCatalog.repository(c)))prefs(c).edit().putString("repository",repo).putString("state",state).putLong("checked",System.currentTimeMillis()).commit();}
    static String label(Context c){String repo=AppCatalog.repository(c);if(!enabled(c,repo))return "Desactivado para este repositorio";String state=prefs(c).getString("state","waiting");
        switch(state){case "recent":return "GitHub ha iniciado una comprobación automática recientemente";case "pending":return "Hay una solicitud reciente; no se enviará otra repetida";case "busy":return "Hay una compilación en curso; se espera a que termine";case "requested":return "Solicitud enviada a GitHub; consulta la compilación para conocer su resultado";case "engine":return "Falta preparar el respaldo en este repositorio";case "paused":return "El workflow está pausado en GitHub; se respeta esa pausa";case "no_apps":return "No hay apps activas para comprobar";case "review":return "La solicitud existente necesita revisión; no se sobrescribe";case "clock":return "Las fechas necesitan revisión; no se envía otra solicitud";case "error":return "No se pudo confirmar la solicitud. Revisa la conexión y los permisos";default:return "Activado. Esperando la comprobación de Android";}
    }
}
