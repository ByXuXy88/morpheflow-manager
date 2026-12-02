package org.morpheflow.manager;

import org.json.*;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Explicit initial setup only: refuses existing projects and never rotates an active signing key. */
final class BootstrapService {
    interface Api {JSONObject call(String method,String suffix,JSONObject body) throws Exception;}
    final Api api;
    BootstrapService(Api api){this.api=api;}
    static BootstrapService github(String repository,String token){return new BootstrapService((method,suffix,body)->new JSONObject(GitHubClient.api(repository,suffix,token,method,body)));}
    static String branch(JSONObject metadata) throws Exception {String branch=metadata.getString("default_branch");if(!branch.matches("[A-Za-z0-9_./-]+")||branch.contains(".."))throw new IllegalArgumentException("El nombre de la rama no es compatible con el asistente.");return branch;}
    JSONObject metadata() throws Exception {JSONObject info=api.call("GET","",null);if(!info.optBoolean("private"))throw new IllegalArgumentException("Selecciona un repositorio privado. No se ha modificado nada.");return info;}
    private JSONObject head(String branch) throws Exception {return api.call("GET","/git/ref/heads/"+branch,null);}
    private JSONObject tree(String sha) throws Exception {JSONObject commit=api.call("GET","/git/commits/"+sha,null);JSONObject tree=api.call("GET","/git/trees/"+commit.getJSONObject("tree").getString("sha")+"?recursive=1",null);if(tree.optBoolean("truncated"))throw new IllegalArgumentException("El repositorio es demasiado grande para este asistente.");return tree;}
    static final class SetupState {
        final boolean engine;final int profiles;final String signing;final String summary;
        SetupState(boolean engine,int profiles,String signing,String summary){this.engine=engine;this.profiles=profiles;this.signing=signing;this.summary=summary;}
        int nextStep(){return profiles>0?4:!engine?2:!"ready".equals(signing)?3:4;}
        String checklist(){boolean legacy=profiles>0&&"missing".equals(signing);return "✓ 1 · Repositorio privado comprobado\n"+(engine?"✓":"○")+" 2 · Motor de automatización\n"+(legacy?"→ 3 · Firma existente · se conserva":("ready".equals(signing)?"✓":"○")+" 3 · Firma de Morphe"+("pending".equals(signing)?" · preparación pendiente":"review".equals(signing)?" · necesita revisión":""))+"\n"+(profiles>0?"→":"○")+" 4 · Tus apps"+(profiles>0?" · "+profiles+" en el repositorio":" · por elegir");}
        String nextAction(){if(profiles>0&&"missing".equals(signing))return "Continúa en Tus apps para elegir qué automatizar. Conserva la firma que ya usas; no la sustituyas ni repitas la preparación. La firma instalada se comprueba desde la ficha de cada app.";if(profiles>0&&!"ready".equals(signing))return "Hay apps configuradas. Revisa la firma existente; no la sustituyas ni vuelvas a preparar el repositorio.";if(!engine)return "El repositorio está conectado. Continúa con Preparar el motor.";if(!"ready".equals(signing))return "pending".equals(signing)?"La preparación de tu firma quedó pendiente. Reintenta con la misma clave y desde este dispositivo.":"El motor ya está preparado. Continúa con tu firma de Morphe.";return profiles>0?"El motor y la firma ya están preparados. Puedes ir a tus aplicaciones sin repetir la preparación.":"Todo está preparado para elegir tu primera app. Conecta la carpeta de Morphe y abre su ficha.";}
    }
    SetupState inspectState() throws Exception {
        JSONObject info=metadata();JSONObject ref;
        try{ref=head(branch(info));}catch(GitHubClient.GitHubFailure e){if(e.code==404||e.code==409)return new SetupState(false,0,"missing","○ Repositorio privado vacío. Puedes preparar el motor.");throw e;}
        JSONArray entries=tree(ref.getJSONObject("object").getString("sha")).getJSONArray("tree");boolean engine=false;int profiles=0;
        for(int i=0;i<entries.length();i++){String path=entries.getJSONObject(i).optString("path");if(path.equals(".morpheflow/engine.json"))engine=true;if(path.matches("profiles/[^/]+\\.json"))profiles++;}
        if(!engine){allowed(entries);return new SetupState(false,0,"missing","○ Repositorio privado disponible. Puedes preparar el motor.");}
        if(read(".morpheflow/engine.json").optInt("schemaVersion")!=2)throw new IllegalArgumentException("La versión del motor necesita revisión.");
        String signing="missing";
        try{JSONObject marker=read(".morpheflow/signing.json");String status=marker.optString("status");signing="ready".equals(status)&&marker.optString("certificateSha256").matches("[0-9a-fA-F]{64}")?"ready":"pending".equals(status)?"pending":"review";}catch(GitHubClient.GitHubFailure e){if(e.code!=404)throw e;}
        return new SetupState(true,profiles,signing,"✓ Motor compatible encontrado. "+("ready".equals(signing)?"Firma inicial preparada.":"pending".equals(signing)?"La firma está pendiente de terminar.":"review".equals(signing)?"La firma necesita revisión.":profiles>0?"Continúa con tus apps conservando la firma existente.":"Falta comprobar o preparar la firma inicial."));
    }
    String inspect() throws Exception {
        JSONObject info=metadata();JSONObject ref;
        try{ref=head(branch(info));}catch(GitHubClient.GitHubFailure e){if(e.code==404||e.code==409)return "○ Repositorio privado vacío. Puedes preparar el motor.";throw e;}
        JSONArray entries=tree(ref.getJSONObject("object").getString("sha")).getJSONArray("tree");
        boolean engine=false;for(int i=0;i<entries.length();i++)if(entries.getJSONObject(i).optString("path").equals(".morpheflow/engine.json"))engine=true;
        if(engine){JSONObject marker=read(".morpheflow/engine.json");if(marker.optInt("schemaVersion")!=2)throw new IllegalArgumentException("La versión del motor necesita revisión.");return "✓ Motor compatible encontrado. Si ya tienes apps configuradas, conserva su firma y continúa con tus selecciones.";}
        allowed(entries);return "○ Repositorio privado disponible. Puedes preparar el motor.";
    }
    private static void allowed(JSONArray entries) throws Exception {
        for(int i=0;i<entries.length();i++){JSONObject entry=entries.getJSONObject(i);String path=entry.getString("path");if(!entry.getString("type").equals("blob")||!(path.equals("README.md")||path.equals("LICENSE")||path.equals(".gitignore")||path.equals(".morpheflow-bootstrap.json")))throw new IllegalArgumentException("Este repositorio ya contiene otro proyecto. El asistente solo prepara uno vacío; no lo sobrescribirá.");}
    }
    void prepare(Map<String,String> files) throws Exception {
        String branch=branch(metadata());JSONObject ref;
        try{ref=head(branch);}catch(GitHubClient.GitHubFailure e){if(e.code!=404&&e.code!=409)throw e;
            api.call("PUT","/contents/.morpheflow-bootstrap.json",content("Initialize private MorpheFlow setup","{\"format\":1}\n",null));ref=head(branch);}
        String parent=ref.getJSONObject("object").getString("sha");JSONObject oldTree=tree(parent);JSONArray entries=oldTree.getJSONArray("tree");
        for(int i=0;i<entries.length();i++)if(entries.getJSONObject(i).optString("path").equals(".morpheflow/engine.json")){JSONObject marker=read(".morpheflow/engine.json");if(marker.optInt("schemaVersion")==2)return;throw new IllegalArgumentException("No se sustituye un motor existente desde el alta inicial.");}
        allowed(entries);Set<String> existing=new HashSet<>();for(int i=0;i<entries.length();i++)existing.add(entries.getJSONObject(i).getString("path"));
        JSONArray additions=new JSONArray();for(Map.Entry<String,String> file:files.entrySet()){if(existing.contains(file.getKey()))continue;additions.put(new JSONObject().put("path",file.getKey()).put("mode","100644").put("type","blob").put("content",file.getValue()));}
        JSONObject nextTree=api.call("POST","/git/trees",new JSONObject().put("base_tree",oldTree.getString("sha")).put("tree",additions));
        JSONObject commit=api.call("POST","/git/commits",new JSONObject().put("message","Prepare private MorpheFlow engine").put("tree",nextTree.getString("sha")).put("parents",new JSONArray().put(parent)));
        // Only fast-forward. A concurrent edit makes this commit divergent and GitHub refuses it.
        api.call("PATCH","/git/refs/heads/"+branch,new JSONObject().put("sha",commit.getString("sha")).put("force",false));
    }
    JSONObject read(String path) throws Exception {JSONObject entry=api.call("GET","/contents/"+path,null);if(!"base64".equals(entry.optString("encoding")))throw new IllegalArgumentException("No se pudo leer la preparación.");return new JSONObject(new String(Base64.decode(entry.getString("content"),Base64.DEFAULT),StandardCharsets.UTF_8));}
    private void noProfiles() throws Exception {JSONObject ref=head(branch(metadata()));JSONArray entries=tree(ref.getJSONObject("object").getString("sha")).getJSONArray("tree");for(int i=0;i<entries.length();i++)if(entries.getJSONObject(i).optString("path").matches("profiles/.+\\.json"))throw new IllegalArgumentException("Ya existen apps configuradas. Se conserva su clave: no se permite sustituirla desde el asistente.");}
    void signing(SigningImport key,String setupId) throws Exception {
        noProfiles();JSONObject marker=read(".morpheflow/engine.json");if(marker.optInt("schemaVersion")!=2)throw new IllegalArgumentException("Prepara primero el motor compatible.");
        JSONObject pending=new JSONObject().put("status","pending").put("certificateSha256",key.certificate).put("setupId",setupId);JSONObject entry=null;
        try{entry=api.call("GET","/contents/.morpheflow/signing.json",null);}catch(GitHubClient.GitHubFailure e){if(e.code!=404)throw e;}
        if(entry!=null){JSONObject previous=new JSONObject(new String(Base64.decode(entry.getString("content"),Base64.DEFAULT),StandardCharsets.UTF_8));if(!"pending".equals(previous.optString("status"))||!key.certificate.equals(previous.optString("certificateSha256"))||!setupId.equals(previous.optString("setupId")))throw new IllegalArgumentException("Ya existe una firma preparada o una preparación de otro dispositivo. No se sustituirá.");}
        else{JSONObject secrets=api.call("GET","/actions/secrets?per_page=100",null);JSONArray names=secrets.getJSONArray("secrets");if(secrets.optInt("total_count")>100)throw new IllegalArgumentException("Hay secretos existentes que necesitan revisión antes de preparar la firma.");for(int i=0;i<names.length();i++)if(names.getJSONObject(i).optString("name").matches("KEYSTORE_BASE64|KEYSTORE_PASSWORD"))throw new IllegalArgumentException("Ya hay una clave de firma en los secretos de GitHub. Se conserva: no se sustituirá desde el alta inicial.");
            api.call("PUT","/contents/.morpheflow/signing.json",content("Reserve initial signing identity",pending.toString(),null));entry=api.call("GET","/contents/.morpheflow/signing.json",null);}
        JSONObject publicKey=api.call("GET","/actions/secrets/public-key",null);String keyId=publicKey.getString("key_id"),publicValue=publicKey.getString("key");
        String encryptedStore=SecretBox.encrypt(key.store,publicValue),encryptedPassword=SecretBox.encrypt(key.password,publicValue);
        api.call("PUT","/actions/secrets/KEYSTORE_BASE64",new JSONObject().put("key_id",keyId).put("encrypted_value",encryptedStore));
        api.call("PUT","/actions/secrets/KEYSTORE_PASSWORD",new JSONObject().put("key_id",keyId).put("encrypted_value",encryptedPassword));
        noProfiles();pending.put("status","ready").remove("setupId");
        api.call("PUT","/contents/.morpheflow/signing.json",content("Confirm initial signing identity",pending.toString(),entry.getString("sha")));
    }
    static JSONObject content(String message,String contents,String sha) throws Exception {JSONObject body=new JSONObject().put("message",message).put("content",Base64.encodeToString(contents.getBytes(StandardCharsets.UTF_8),Base64.NO_WRAP));if(sha!=null)body.put("sha",sha);return body;}
}
