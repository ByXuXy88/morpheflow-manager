package org.morpheflow.manager;

import org.json.JSONArray;
import org.json.JSONObject;
import java.net.URI;
import java.net.URL;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.HttpsURLConnection;

/** Bounded GitHub.com operations. Credentials never leave api.github.com. */
final class GitHubClient {
    static String repository(String raw) {
        if (raw == null) return null;
        String value = raw.trim();
        if (value.startsWith("https://github.com/")) value = value.substring(19);
        value = value.replaceAll("/+$", "").replaceAll("\\.git$", "");
        if (!value.matches("[A-Za-z0-9][A-Za-z0-9-]{0,38}/[A-Za-z0-9_.-]{1,100}")) return null;
        String name = value.substring(value.indexOf('/') + 1);
        return name.equals(".") || name.equals("..") ? null : value;
    }

    static String message(int code) {
        if (code == 401) return "GitHub rechazó el acceso. Revisa o renueva la credencial de lectura.";
        if (code == 404) return "Repositorio o archivo no accesible. Si es privado, configura acceso de lectura; este resultado no significa que no exista.";
        if (code == 403 || code == 429) return "GitHub limita la consulta o faltan permisos. Revisa Contents y Actions de lectura y espera antes de reintentar.";
        return "GitHub no pudo completar la consulta (HTTP " + code + ").";
    }

    static String read(String repo, String suffix, String token) throws Exception { return request(repo,suffix,token,null); }
    private static String request(String repo,String suffix,String token,JSONObject body) throws Exception {return api(repo,suffix,token,body==null?"GET":"PUT",body);}
    static String api(String repo,String suffix,String token,String method,JSONObject body) throws Exception {
        return new String(exchange(repo,suffix,token,method,body,"application/vnd.github+json",2097152),StandardCharsets.UTF_8);
    }

    static boolean isPrivate(String repo,String token)throws Exception {
        if(token==null||token.isEmpty())return false;
        JSONObject info=new JSONObject(read(repo,"",token));
        return Boolean.TRUE.equals(info.opt("private"))&&repo.equalsIgnoreCase(info.optString("full_name"));
    }

    static byte[] rawContent(String repo,String path,String token,int max)throws Exception {
        if(token==null||token.isEmpty()||!path.matches("\\.morpheflow/[A-Za-z0-9._/-]+"))throw new IllegalArgumentException("La ruta privada no es válida.");
        return exchange(repo,"/contents/"+path,token,"GET",null,"application/vnd.github.raw+json",max);
    }

    private static byte[] exchange(String repo,String suffix,String token,String method,JSONObject body,String accept,int max)throws Exception {
        if(!java.util.Arrays.asList("GET","POST","PUT","PATCH").contains(method))throw new IllegalArgumentException();
        if (repository(repo) == null || !repo.equals(repository(repo))) throw new IllegalArgumentException();
        if ((!suffix.isEmpty() && !suffix.startsWith("/")) || suffix.contains("..") || suffix.contains("#")) throw new IllegalArgumentException();
        URL url = new URI("https://api.github.com/repos/" + repo + suffix).toURL();
        HttpsURLConnection connection = (HttpsURLConnection) url.openConnection();
        connection.setRequestMethod(method);
        connection.setInstanceFollowRedirects(false);
        connection.setUseCaches(false);
        connection.setRequestProperty("Cache-Control","no-cache");
        connection.setConnectTimeout(12000);
        connection.setReadTimeout(15000);
        connection.setRequestProperty("Accept",accept);
        connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
        connection.setRequestProperty("User-Agent", "MorpheFlow-Manager-Android");
        if (token != null && !token.isEmpty()) connection.setRequestProperty("Authorization", "Bearer " + token);
        try {
            if(body!=null){
                connection.setDoOutput(true);connection.setRequestProperty("Content-Type","application/json; charset=utf-8");
                try(java.io.OutputStream output=connection.getOutputStream()){output.write(body.toString().getBytes(StandardCharsets.UTF_8));}
            }
            int code = connection.getResponseCode();
            if(body==null&&(code==403||code==429)&&("0".equals(connection.getHeaderField("X-RateLimit-Remaining"))||connection.getHeaderField("Retry-After")!=null||code==429))throw new GitHubFailure(code,"GitHub aplica un límite temporal. Espera antes de volver a consultar; ampliar permisos no lo soluciona.");
            if(body!=null && (code==401||code==403||code==429))throw new GitHubFailure(code,writeMessage(code,"0".equals(connection.getHeaderField("X-RateLimit-Remaining"))||connection.getHeaderField("Retry-After")!=null,suffix));
            if(body!=null && (code==409 || code==422))throw new GitHubFailure(code,"El perfil cambió. Recarga la lista antes de volver a elegir.");
            if (code != 200 && !(body!=null && (code==201||code==204))) throw new GitHubFailure(code,message(code));
            if(code==204)return "{}".getBytes(StandardCharsets.UTF_8);
            if(connection.getContentLengthLong()>max)throw new GitHubFailure("La respuesta supera el tamaño permitido.");
            long deadline=System.nanoTime()+30000000000L;
            try (InputStream input = connection.getInputStream(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    if(output.size()+count>max||System.nanoTime()>deadline||Thread.currentThread().isInterrupted())
                        throw new GitHubFailure("La respuesta supera los límites de consulta.");
                    output.write(buffer, 0, count);
                }
                return output.toByteArray();
            }
        } finally { connection.disconnect(); }
    }

    static JSONObject contentObject(String repo,String path,String token) throws Exception {
        JSONObject file=new JSONObject(read(repo,"/contents/"+path,token));
        if(!"base64".equals(file.optString("encoding")))throw new GitHubFailure("Formato de configuración no compatible.");
        return new JSONObject(new String(android.util.Base64.decode(file.getString("content"),android.util.Base64.DEFAULT),StandardCharsets.UTF_8));
    }
    static String personalCertificate(String repo,JSONArray profiles,String token) throws Exception {
        if(profiles.length()>0)return NewAppPlan.personalCertificate(profiles);
        JSONObject signing=contentObject(repo,".morpheflow/signing.json",token);
        if(!"ready".equals(signing.optString("status"))||!signing.optString("certificateSha256").matches("[0-9a-f]{64}"))throw new GitHubFailure("Termina la preparación de tu firma desde Primeros pasos.");
        return signing.getString("certificateSha256");
    }
    static JSONArray runs(String repo, String token) throws Exception {
        return new JSONObject(read(repo, "/actions/runs?per_page=5", token)).getJSONArray("workflow_runs");
    }
    static JSONArray jobs(String repo,long runId,String token) throws Exception {
        if(runId<1)throw new IllegalArgumentException("Compilación no válida.");
        return new JSONObject(read(repo,"/actions/runs/"+runId+"/jobs?per_page=100",token)).getJSONArray("jobs");
    }

    static JSONArray configs(String repo, String token) throws Exception {
        JSONArray entries = new JSONArray(read(repo, "/contents/client", token));
        JSONArray result = new JSONArray();
        for (int i = 0; i < entries.length(); i++) {
            JSONObject entry = entries.getJSONObject(i);
            String name = entry.optString("name");
            if ("file".equals(entry.optString("type")) && name.matches("[A-Za-z0-9_.-]*obtainium[A-Za-z0-9_.-]*\\.json")) result.put(entry);
        }
        return result;
    }

    static String config(String repo, String name, String token) throws Exception {
        if (!name.matches("[A-Za-z0-9_.-]*obtainium[A-Za-z0-9_.-]*\\.json") || name.contains("..")) throw new IllegalArgumentException();
        JSONObject file = new JSONObject(read(repo, "/contents/client/" + name, token));
        if (!"base64".equals(file.optString("encoding"))) throw new GitHubFailure("Formato de archivo no compatible.");
        return new String(android.util.Base64.decode(file.getString("content"), android.util.Base64.DEFAULT), StandardCharsets.UTF_8);
    }

    static JSONObject profileFile(String repo,String filename,String token) throws Exception {
        AutomationProfile.filename(filename);
        JSONObject file=new JSONObject(read(repo,"/contents/profiles/"+filename,token));
        if(!"base64".equals(file.optString("encoding")))throw new GitHubFailure("No se pudo leer el perfil.");
        String decoded=StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(android.util.Base64.decode(file.getString("content"),android.util.Base64.DEFAULT))).toString();
        JSONObject profile=new JSONObject(decoded.startsWith("\uFEFF")?decoded.substring(1):decoded);
        return new JSONObject().put("file",filename).put("sha",file.getString("sha")).put("profile",profile);
    }
    static JSONArray automationProfiles(String repo,String token) throws Exception {
        JSONArray entries=new JSONArray(read(repo,"/contents/profiles",token)),profiles=new JSONArray();
        if(entries.length()>200)throw new GitHubFailure("El repositorio supera el límite de 200 perfiles de esta versión.");
        for(int i=0;i<entries.length();i++){
            JSONObject entry=entries.getJSONObject(i);String name=entry.optString("name");
            if("file".equals(entry.optString("type"))&&name.matches("[a-z][a-z0-9-]*\\.json"))profiles.put(profileFile(repo,name,token));
        }
        return profiles;
    }
    static void setAutomation(String repo,String filename,String expectedSha,boolean enable,String token) throws Exception {
        AutomationProfile.filename(filename);
        if(token==null||token.isEmpty())throw new GitHubFailure("Conecta GitHub antes de guardar cambios.");
        if(!new JSONObject(read(repo,"",token)).optBoolean("private",false))throw new GitHubFailure("La automatización debe permanecer en un repositorio privado.");
        // This adapter is for the existing profile-driven MorpheFlow setup, not arbitrary repositories.
        JSONObject runner=new JSONObject(read(repo,"/contents/scripts/list-profiles.mjs",token));
        String code=new String(android.util.Base64.decode(runner.getString("content"),android.util.Base64.DEFAULT),StandardCharsets.UTF_8);
        if(!code.contains("profile.enabled!==false")||!code.contains("assertBuildReady"))throw new GitHubFailure("Este repositorio no usa el selector de perfiles compatible. No se ha modificado nada.");
        JSONObject current=profileFile(repo,filename,token);
        if(!expectedSha.equals(current.getString("sha")))throw new GitHubFailure("El perfil cambió. Recarga la lista; no se ha modificado nada.");
        if(AutomationProfile.enabled(current.getJSONObject("profile"))==enable)return;
        JSONObject changed=AutomationProfile.changed(current.getJSONObject("profile"),enable,filename,repo);
        if(enable&&(PrivatePatchBundle.has(changed.optJSONArray("patchSources"))||AutomationProfile.usesMozillaArchive(changed)))
            verifyProfileSources(repo,changed,token);
        JSONObject body=new JSONObject().put("message",(enable?"Enable":"Pause")+" automation for "+changed.optString("package"))
            .put("sha",expectedSha).put("content",android.util.Base64.encodeToString((changed.toString(2)+"\n").getBytes(StandardCharsets.UTF_8),android.util.Base64.NO_WRAP));
        request(repo,"/contents/profiles/"+filename,token,body);
    }
    static void createAutomation(String repo,JSONObject plan,String token) throws Exception {
        String filename=plan.getString("file");AutomationProfile.filename(filename);JSONObject profile=plan.getJSONObject("profile");
        if(!filename.equals(NewAppPlan.id(profile.getString("package"))+".json"))throw new IllegalArgumentException("El perfil no corresponde a esta app.");
        String problem=AutomationProfile.activationProblem(profile,filename,repo);if(problem!=null)throw new IllegalArgumentException(problem);
        if(PrivatePatchBundle.has(profile.optJSONArray("patchSources"))&&AutomationProfile.enabled(profile))
            throw new IllegalArgumentException("La primera preparación con una fuente privada debe guardarse en pausa.");
        String contents=profile.toString(2)+"\n";if(contents.getBytes(StandardCharsets.UTF_8).length>524288)throw new IllegalArgumentException("El perfil supera el tamaño permitido.");
        if(token==null||token.isEmpty())throw new GitHubFailure("Conecta GitHub antes de dar de alta una app.");
        if(!new JSONObject(read(repo,"",token)).optBoolean("private",false))throw new GitHubFailure("La automatización debe permanecer en un repositorio privado.");
        JSONObject runner=new JSONObject(read(repo,"/contents/scripts/list-profiles.mjs",token));
        String code=new String(android.util.Base64.decode(runner.getString("content"),android.util.Base64.DEFAULT),StandardCharsets.UTF_8);
        if(!code.contains("profile.enabled!==false")||!code.contains("assertBuildReady"))throw new GitHubFailure("Este repositorio todavía no utiliza perfiles compatibles.");
        verifyProfileSources(repo,profile,token);
        JSONArray current=automationProfiles(repo,token);
        if(!profile.getString("expectedPatchedCertificate").equalsIgnoreCase(personalCertificate(repo,current,token)))throw new GitHubFailure("La firma del perfil no coincide con la firma verificada del repositorio. No se ha guardado nada.");
        for(int i=0;i<current.length();i++)if(profile.getString("package").equals(current.getJSONObject(i).getJSONObject("profile").optString("package")))throw new GitHubFailure("Esta app ya tiene un perfil. Vuelve a la ficha de esta app para consultar su estado.");
        // Omitting sha is deliberate: GitHub refuses to overwrite an existing file on a name collision.
        JSONObject body=new JSONObject().put("message","Add automation for "+profile.getString("package"))
            .put("content",android.util.Base64.encodeToString(contents.getBytes(StandardCharsets.UTF_8),android.util.Base64.NO_WRAP));
        request(repo,"/contents/profiles/"+filename,token,body);
    }
    private static void verifyProfileSources(String repo,JSONObject profile,String token)throws Exception {
        JSONArray sources=BridgeSelections.profileSources(profile);
        checkSourceEngine(repo,sources,AutomationProfile.usesMozillaArchive(profile),token);
        for(int i=0;i<sources.length();i++){
            JSONObject source=sources.getJSONObject(i);
            if(source.has("localBundle"))PrivatePatchBundle.verify(repo,token,source);
        }
    }

    static void checkSourceEngine(String repo,JSONArray sources,boolean mozilla,String token)throws Exception {
        boolean local=PrivatePatchBundle.has(sources),multiple=sources.length()>1;
        if(!local&&!mozilla&&!multiple)return;
        JSONObject engine;
        try{engine=contentObject(repo,".morpheflow/engine.json",token);}
        catch(GitHubFailure unavailable){
            if(unavailable.code==404&&(local||mozilla))throw new GitHubFailure("Actualiza el motor de tu repositorio. Falta su configuración de compatibilidad.");
            throw unavailable;
        }
        String problem=sourceEngineProblem(engine,local,mozilla,multiple);
        if(problem!=null)throw new GitHubFailure(problem);
    }

    static String sourceEngineProblem(JSONObject engine,boolean local,boolean mozilla,boolean multiple){
        if(local&&!Boolean.TRUE.equals(engine.opt("localPatchBundles")))
            return "Actualiza el motor de tu repositorio para preparar fuentes privadas.";
        if(local&&!Boolean.TRUE.equals(engine.opt("isolatedLocalSigning")))
            return "Actualiza el motor de tu repositorio para firmar de forma aislada las compilaciones de fuentes privadas.";
        if(mozilla&&!Boolean.TRUE.equals(engine.opt("mozillaArchiveOriginal")))
            return "Actualiza el motor de tu repositorio para usar los APK originales del archivo de Mozilla.";
        if(multiple&&!engine.optBoolean("multiplePatchSources"))
            return "Actualiza el motor de tu repositorio antes de combinar fuentes.";
        return null;
    }

    static String writeMessage(int code,boolean limited,String suffix){
        if(code==401)return "GitHub rechazó el acceso: el token puede haber caducado o no ser válido. Revisa su fecha y, si creaste uno nuevo, guárdalo también en la app.";
        if(code==429||limited)return "GitHub aplica un límite temporal. Espera antes de repetir; ampliar permisos no soluciona este límite.";
        if(suffix.startsWith("/contents/profiles/"))return "El acceso permite consultar, pero GitHub rechazó guardar. Revisa Contents: Read and write en el token de este repositorio y guarda los cambios en GitHub. Ampliar la caducidad no añade este permiso.";
        return "GitHub rechazó este cambio. Revisa los permisos de la preparación inicial en Problemas y soluciones; no se ha confirmado el guardado.";
    }
    static void updateSelection(String repo,String filename,String expectedSha,JSONObject choice,String token) throws Exception {
        updateSelection(repo,filename,expectedSha,choice,token,false);
    }
    static void updateSelection(String repo,String filename,String expectedSha,JSONObject choice,String token,boolean follow) throws Exception {
        AutomationProfile.filename(filename);
        if(token==null||token.isEmpty())throw new GitHubFailure(401,"Conecta GitHub antes de guardar selecciones.");
        if(!new JSONObject(read(repo,"",token)).optBoolean("private",false))throw new GitHubFailure("La automatización debe permanecer en un repositorio privado.");
        JSONObject current=profileFile(repo,filename,token);
        if(!current.getString("sha").equals(expectedSha))throw new GitHubFailure(409,"El perfil cambió. Consulta su estado antes de guardar la selección.");
        JSONObject updated=BridgeSelections.updatedProfile(current.getJSONObject("profile"),choice);
        if(follow)updated.put("selectionSource","Morphe backup; automatic follow authorized by user");
        if(updated.has("patchSources")&&!contentObject(repo,".morpheflow/engine.json",token).optBoolean("multiplePatchSources"))throw new GitHubFailure("Actualiza el motor antes de combinar fuentes.");
        String problem=AutomationProfile.activationProblem(updated,filename,repo);if(problem!=null)throw new IllegalArgumentException(problem);
        String text=updated.toString(2)+"\n";if(text.getBytes(StandardCharsets.UTF_8).length>524288)throw new IllegalArgumentException("El perfil supera el tamaño permitido.");
        request(repo,"/contents/profiles/"+filename,token,new JSONObject().put("message",(follow?"Follow":"Review")+" Morphe selection for "+updated.getString("package")).put("sha",expectedSha).put("content",android.util.Base64.encodeToString(text.getBytes(StandardCharsets.UTF_8),android.util.Base64.NO_WRAP)));
    }
    static boolean hasRelease(String repo,String filename,String token) throws Exception {
        AutomationProfile.filename(filename);String prefix=filename.substring(0,filename.length()-5)+"-";
        for(int page=1;page<=5;page++){
            JSONArray releases=new JSONArray(read(repo,"/releases?per_page=30&page="+page,token));
            for(int i=0;i<releases.length();i++){JSONObject release=releases.getJSONObject(i);
                if(!release.optBoolean("draft")&&!release.optBoolean("prerelease")&&release.optString("tag_name").startsWith(prefix))return true;
            }if(releases.length()<30)break;
        }return false;
    }
    static String stablePatchBundle(String source) throws Exception {
        return stablePatchBundleVersion(PublicPatchRelease.latest(source));
    }
    static String stablePatchBundleVersion(JSONObject release) throws Exception {
        if(release.optBoolean("draft")||release.optBoolean("prerelease"))throw new GitHubFailure("La fuente no tiene una publicación estable verificada.");
        JSONArray assets=release.optJSONArray("assets");int bundles=0;
        if(assets!=null)for(int i=0;i<assets.length();i++)if(assets.getJSONObject(i).optString("name").endsWith(".mpp"))bundles++;
        if(bundles>1)throw new GitHubFailure("La fuente publica varios paquetes de parches. Hay que identificar cuál coincide con tu selección antes de automatizarla.");
        if(bundles==1&&!release.optString("tag_name").isEmpty())return release.getString("tag_name");
        throw new GitHubFailure("No se encontró un paquete de parches MPP estable en esta fuente. Hay que revisar su compatibilidad antes de automatizarla.");
    }

    static final class GitHubFailure extends Exception {
        final int code;
        GitHubFailure(String message) { this(0,message); }
        GitHubFailure(int code,String message) { super(message);this.code=code; }
    }
}

