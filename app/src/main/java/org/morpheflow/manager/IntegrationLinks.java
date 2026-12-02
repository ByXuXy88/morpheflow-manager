package org.morpheflow.manager;

import android.net.Uri;
import org.json.JSONArray;
import org.json.JSONObject;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class IntegrationLinks {
    private IntegrationLinks() {}

    static String https(String raw) {
        try {
            URI u = new URI(raw.trim());
            if (!"https".equalsIgnoreCase(u.getScheme()) || u.getHost() == null || u.getRawUserInfo() != null) return null;
            Uri parsed=Uri.parse(u.toASCIIString());
            for(String key:parsed.getQueryParameterNames())if(credentialKey(key))for(String value:parsed.getQueryParameters(key))if(!value.isEmpty())return null;
            return u.toASCIIString();
        } catch (Exception e) { return null; }
    }

    static String normalizeSource(String raw) {
        String valid = https(raw);
        if (valid == null) return null;
        Uri u = Uri.parse(valid);
        String host = u.getHost().toLowerCase(Locale.ROOT);
        String path = u.getPath() == null ? "" : u.getPath().replaceAll("/+$", "");
        if ("morphe.software".equals(host) && "/add-source".equals(path)) {
            String repo = u.getQueryParameter("github");
            if (repo == null) repo = u.getQueryParameter("gitlab");
            return repo != null && repo.matches("[^/\\s]+/[^\\s]+") ? valid : null;
        }
        if (path.toLowerCase(Locale.ROOT).endsWith(".json")) return valid;
        if (u.getQuery() != null || u.getFragment() != null) return null;
        if (("github.com".equals(host) || "www.github.com".equals(host)) && path.matches("/[^/]+/[^/]+"))
            return "https://github.com" + path.replaceAll("\\.git$", "");
        if (("gitlab.com".equals(host) || "www.gitlab.com".equals(host)) && path.matches("/[^/]+/[^/]+(?:/[^/]+)*") && !path.contains("/-/"))
            return "https://gitlab.com" + path.replaceAll("\\.git$", "");
        return null;
    }

    static String normalizeFeed(String raw) {
        if (raw == null || raw.length() > 200000) return null;
        String valid = https(raw);
        if (valid != null) {
            Uri web = Uri.parse(valid);
            if ("apps.obtainium.imranr.dev".equalsIgnoreCase(web.getHost()) && "/redirect".equals(web.getPath())) {
                String target = web.getQueryParameter("r");
                return target != null && target.toLowerCase(Locale.ROOT).startsWith("obtainium://") ? normalizeFeed(target) : null;
            }
            return valid;
        }
        try {
            new URI(raw.trim());
            Uri u = Uri.parse(raw.trim());
            if (!"obtainium".equalsIgnoreCase(u.getScheme())) return null;
            String action = u.getHost();
            String payload = u.getQueryParameter("url");
            if (payload == null) payload = u.getPath() == null ? "" : u.getPath().replaceFirst("^/", "");
            if ("add".equals(action)) return https(payload) != null ? "obtainium://add?url=" + Uri.encode(https(payload)) : null;
            if ("app".equals(action)) {
                JSONObject app = new JSONObject(payload);
                validateApp(app);
                return "obtainium://app/" + Uri.encode(app.toString());
            }
            if ("apps".equals(action)) {
                JSONArray apps = new JSONArray(payload);
                validateApps(apps);
                return "obtainium://apps/" + Uri.encode(apps.toString());
            }
        } catch (Exception ignored) {}
        return null;
    }

    static List<String> importFeeds(String json) throws Exception {
        if (json.length() > 1048576) throw new IllegalArgumentException();
        String trimmed = json.trim();
        JSONArray apps;
        if(trimmed.startsWith("[")) apps=new JSONArray(trimmed);
        else {
            JSONObject object=new JSONObject(trimmed);
            apps=object.has("apps")?object.getJSONArray("apps"):new JSONArray().put(object);
        }
        validateApps(apps);
        List<String> result = new ArrayList<>();
        for (int i = 0; i < apps.length(); i++) {
            String link = normalizeFeed("obtainium://app/" + Uri.encode(apps.getJSONObject(i).toString()));
            if (link == null) throw new IllegalArgumentException();
            if (!result.contains(link)) result.add(link);
        }
        return result;
    }

    private static void validateApps(JSONArray apps) throws Exception {
        if (apps.length() == 0 || apps.length() > 200) throw new IllegalArgumentException();
        for (int i = 0; i < apps.length(); i++) validateApp(apps.getJSONObject(i));
    }

    private static void validateApp(JSONObject app) throws Exception {
        if(containsCredential(app,0))throw new SensitiveConfig();
        if (!(app.opt("url") instanceof String) || https(app.getString("url")) == null) throw new IllegalArgumentException();
        if (!(app.opt("id") instanceof String) || !app.getString("id").matches("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+")) throw new IllegalArgumentException();
        // Preserve all source-specific fields, including MorpheFlow release and APK filters.
    }
    private static boolean credentialKey(String key){
        String value=key.toLowerCase(Locale.ROOT).replace("-","").replace("_","");
        return value.equals("githubcreds")||value.equals("gitlabcreds")||value.equals("token")||value.equals("accesstoken")||value.equals("privatetoken")||value.equals("apikey")||value.equals("password")||value.equals("authorization")||value.equals("clientsecret")||value.equals("credential")||value.equals("credentials");
    }
    private static boolean containsCredential(Object value,int depth) throws Exception {
        if(depth>32)throw new IllegalArgumentException("La configuración tiene demasiados niveles.");
        if(value instanceof JSONObject){JSONObject object=(JSONObject)value;java.util.Iterator<String> keys=object.keys();
            while(keys.hasNext()){String key=keys.next();Object item=object.opt(key);if(credentialKey(key)&&item!=null&&item!=JSONObject.NULL&&!item.toString().isEmpty())return true;if(containsCredential(item,depth+1))return true;}
        }else if(value instanceof JSONArray){JSONArray array=(JSONArray)value;for(int i=0;i<array.length();i++)if(containsCredential(array.get(i),depth+1))return true;
        }else if(value instanceof String){String text=((String)value).trim();
            if(java.util.regex.Pattern.compile("(?:github_pat_[A-Za-z0-9_]{10,}|gh[pousr]_[A-Za-z0-9_]{20,})").matcher(text).find())return true;
            if(text.startsWith("{"))try{return containsCredential(new JSONObject(text),depth+1);}catch(org.json.JSONException ignored){}
            if(text.startsWith("["))try{return containsCredential(new JSONArray(text),depth+1);}catch(org.json.JSONException ignored){}
        }
        return false;
    }
    static final class SensitiveConfig extends IllegalArgumentException {
        SensitiveConfig(){super("La configuración incluye credenciales. Exporta sin ellas y conserva el acceso configurado directamente en Obtainium.");}
    }
}
