package org.morpheflow.manager;

import android.content.*;
import org.json.*;
import java.util.*;

/** Standing, per-app consent for future Morphe selections. Never enrolls a new app. */
final class MorpheFollow {
    private static final java.util.concurrent.atomic.AtomicBoolean running=new java.util.concurrent.atomic.AtomicBoolean();
    static final String PREFS="morphe_follow";
    static SharedPreferences prefs(Context c){return c.getSharedPreferences(PREFS,0);}
    static JSONObject entries(SharedPreferences p){try{return new JSONObject(p.getString("apps","{}"));}catch(Exception e){return new JSONObject();}}
    static JSONObject entry(Context c,String pkg){return entries(prefs(c)).optJSONObject(pkg);}
    static boolean enabled(Context c,String pkg){JSONObject e=entry(c,pkg);return e!=null&&AppCatalog.repository(c).equals(e.optString("repository"));}
    static JSONObject choice(Context c,String pkg){JSONArray a=MorpheBridge.choices(c);for(int i=0;i<a.length();i++)if(pkg.equals(a.optJSONObject(i).optString("package")))return a.optJSONObject(i);return null;}
    static String sources(JSONArray plans)throws Exception{JSONArray names=new JSONArray();for(int i=0;i<plans.length();i++)names.put(plans.getJSONObject(i).getString("repository").toLowerCase(Locale.ROOT));return AppCatalog.digest(names.toString());}
    static JSONObject configuration(String repo,JSONObject profileEntry,JSONObject choice,String folder,String file)throws Exception{
        JSONObject p=profileEntry.getJSONObject("profile");AutomationProfile.filename(profileEntry.getString("file"));
        if(!p.getString("package").equals(choice.getString("package")))throw new IllegalArgumentException("La selección pertenece a otra app.");
        if(folder.isEmpty()||!MorpheBridge.backupName(file))throw new IllegalArgumentException("Conecta Morphe y espera a leer una copia válida.");
        if(PrivatePatchBundle.has(BridgeSelections.profileSources(p)))
            throw new IllegalArgumentException("Revisa manualmente los parches de la fuente privada en tu repositorio.");
        String identity=sources(BridgeSelections.profileSources(p));if(!identity.equals(sources(NewAppPlan.sourcePlans(choice))))throw new IllegalArgumentException("Las fuentes de Morphe y de la nube son distintas. Revisa primero ese cambio de fuente.");
        String cert=p.optString("expectedPatchedCertificate");if(!cert.matches("[a-fA-F0-9]{64}"))throw new IllegalArgumentException("Primero verifica la firma de esta app.");
        return new JSONObject().put("id",UUID.randomUUID().toString()).put("repository",repo).put("file",profileEntry.getString("file")).put("certificate",cert.toLowerCase(Locale.ROOT)).put("sources",identity).put("folder",folder).put("armed_file",file).put("morphe",AppCatalog.fingerprint(NewAppPlan.sourcePlans(choice))).put("cloud",AppCatalog.fingerprint(BridgeSelections.profileSources(p))).put("status","waiting");
    }
    static synchronized void enable(Context c,String repo,JSONObject profile,JSONObject choice)throws Exception{if(!repo.equals(AppCatalog.repository(c)))throw new IllegalArgumentException("El repositorio cambió. Vuelve a consultar la app.");JSONObject config;synchronized(MorpheBridge.class){SharedPreferences b=MorpheBridge.prefs(c);JSONObject latest=choice(c,choice.getString("package"));if(latest==null||!AppCatalog.fingerprint(NewAppPlan.sourcePlans(latest)).equals(AppCatalog.fingerprint(NewAppPlan.sourcePlans(choice))))throw new IllegalArgumentException("La copia de Morphe cambió. Vuelve a consultar esta app antes de activar el seguimiento.");config=configuration(repo,profile,choice,b.getString("folder",""),b.getString("last_file",""));}JSONObject all=entries(prefs(c));all.put(choice.getString("package"),config);prefs(c).edit().putString("apps",all.toString()).commit();MorpheBridge.schedule(c);}
    static synchronized void disable(Context c,String pkg){JSONObject all=entries(prefs(c));all.remove(pkg);prefs(c).edit().putString("apps",all.toString()).commit();}
    static synchronized void reviewed(Context c,String repo,JSONObject before,JSONObject choice){if(!enabled(c,choice.optString("package")))return;try{JSONObject updated=new JSONObject(before.toString()).put("profile",BridgeSelections.updatedProfile(before.getJSONObject("profile"),choice));enable(c,repo,updated,choice);}catch(Exception e){try{JSONObject config=entry(c,choice.optString("package"));if(config!=null){config.put("status","conflict");mark(prefs(c),choice.optString("package"),config);}}catch(Exception ignored){}}}
    static String decision(JSONObject config,JSONObject profile,JSONObject incoming,String currentFile)throws Exception{
        if(!profile.optString("package").equals(incoming.optString("package")))return "package";
        if(!config.getString("certificate").equalsIgnoreCase(profile.optString("expectedPatchedCertificate")))return "signature";
        if(PrivatePatchBundle.has(BridgeSelections.profileSources(profile)))return "source";
        String cloud=AppCatalog.fingerprint(BridgeSelections.profileSources(profile)),morphe=AppCatalog.fingerprint(NewAppPlan.sourcePlans(incoming));
        if(currentFile.compareTo(config.getString("armed_file"))<=0||morphe.equals(config.getString("morphe")))return "unchanged";
        if(!config.getString("sources").equals(sources(NewAppPlan.sourcePlans(incoming)))||!config.getString("sources").equals(sources(BridgeSelections.profileSources(profile))))return "source";
        if(cloud.equals(morphe))return "already";
        if(!cloud.equals(config.getString("cloud")))return "conflict";
        return "apply";
    }
    interface Remote {JSONObject load(String file)throws Exception;void save(JSONObject entry,JSONObject choice)throws Exception;}
    static void sync(Context c){String repo=AppCatalog.repository(c);if(entries(prefs(c)).length()==0||GitHubClient.repository(repo)==null||!running.compareAndSet(false,true))return;
        String before=prefs(c).getString("apps","{}");try{sync(prefs(c),MorpheBridge.prefs(c),repo,new Remote(){private String token;private String access()throws Exception{if(token==null)token=new PrivateAccess(c).read(repo);return token;}public JSONObject load(String file)throws Exception{return GitHubClient.profileFile(repo,file,access());}public void save(JSONObject e,JSONObject incoming)throws Exception{if(!repo.equals(AppCatalog.repository(c)))throw new IllegalArgumentException("El repositorio cambió.");GitHubClient.updateSelection(repo,e.getString("file"),e.getString("sha"),PatchSourceResolver.resolveChoice(c,incoming),access(),true);}});if(!before.equals(prefs(c).getString("apps","{}")))AppCatalog.refresh(c,true);}finally{running.set(false);}
    }
    static void sync(SharedPreferences state,SharedPreferences bridge,String repo,Remote remote){
        String phase=bridge.getString("state","");if(!phase.equals("ready")&&!phase.equals("review")&&!phase.equals("empty"))return;
        JSONObject all=entries(state);JSONArray choices;try{choices=new JSONArray(bridge.getString("choices","[]"));}catch(Exception e){return;}
        String folder=bridge.getString("folder",""),file=bridge.getString("last_file","");if(folder.isEmpty()||!MorpheBridge.backupName(file))return;
        Set<String> ignored=bridge.getStringSet("ignored",Collections.emptySet());
        for(Iterator<String> it=all.keys();it.hasNext();){if(Thread.currentThread().isInterrupted())return;String pkg=it.next();JSONObject config=all.optJSONObject(pkg);if(config==null||!repo.equals(config.optString("repository"))||!folder.equals(config.optString("folder"))||ignored.contains(pkg))continue;
            JSONObject incoming=null;for(int i=0;i<choices.length();i++){JSONObject item=choices.optJSONObject(i);if(item!=null&&pkg.equals(item.optString("package"))){incoming=item;break;}}if(incoming==null)continue;
            try{
                String fingerprint=AppCatalog.fingerprint(NewAppPlan.sourcePlans(incoming));if(file.compareTo(config.getString("armed_file"))<=0||fingerprint.equals(config.getString("morphe")))continue;
                JSONObject current=remote.load(config.getString("file"));String plan=decision(config,current.getJSONObject("profile"),incoming,file);
                if(plan.equals("apply")){if(!active(state,pkg,config))continue;remote.save(current,incoming);}
                if(plan.equals("apply")||plan.equals("already")){config.put("morphe",fingerprint).put("cloud",fingerprint).put("status","synced").put("checked",System.currentTimeMillis());}
                else if(!plan.equals("unchanged"))config.put("status",plan).put("checked",System.currentTimeMillis());
                mark(state,pkg,config);
            }catch(Exception error){try{config.put("status",error instanceof GitHubClient.GitHubFailure&&((GitHubClient.GitHubFailure)error).code==409?"conflict":"error").put("checked",System.currentTimeMillis());mark(state,pkg,config);}catch(Exception ignoredError){}}
        }
    }
    private static synchronized boolean active(SharedPreferences state,String pkg,JSONObject config){JSONObject current=entries(state).optJSONObject(pkg);return current!=null&&current.optString("id").equals(config.optString("id"));}
    private static synchronized void mark(SharedPreferences state,String pkg,JSONObject config)throws Exception{if(!active(state,pkg,config))return;JSONObject all=entries(state);all.put(pkg,config);state.edit().putString("apps",all.toString()).commit();}
    static String label(Context c,String pkg){JSONObject e=entry(c,pkg);if(e==null)return "Los cambios de selección se revisan manualmente";switch(e.optString("status")){case "synced":return "✓ Últimos cambios de Morphe guardados; la nube los usará en su próxima comprobación";case "conflict":return "○ El perfil cambió también en GitHub. Revisa antes de seguir sincronizando";case "source":return "○ Fuente distinta: necesita revisión manual";case "signature":return "✕ La firma del perfil cambió. Revisa la conexión";case "error":return "○ No se confirmó la sincronización. Comprueba GitHub; se volverá a intentar";default:return "✓ Seguimiento activado para tus próximos cambios en Morphe";}}
}
