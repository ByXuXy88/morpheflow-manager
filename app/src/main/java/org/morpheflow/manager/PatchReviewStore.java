package org.morpheflow.manager;

import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.os.Build;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import org.json.JSONArray;
import org.json.JSONObject;

/** Cached inbox for the connected private workflow. A cached proposal never authorizes a release. */
final class PatchReviewStore {
    private static final String REVIEWS = ".morpheflow/reviews";
    private static final String DECISIONS = ".morpheflow/review-decisions";
    private static final int JOB_ID = 4098;
    private static final long HOUR = 60L * 60L * 1000L;

    private PatchReviewStore() {}

    static void schedule(Context context) {
        JobScheduler scheduler = context.getSystemService(JobScheduler.class);
        if (scheduler == null || scheduler.getPendingJob(JOB_ID) != null) return;
        scheduler.schedule(new JobInfo.Builder(JOB_ID, new ComponentName(context, PatchReviewJob.class))
            .setPersisted(true)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPeriodic(HOUR)
            .build());
    }

    private static SharedPreferences cache(Context context) {
        return context.getSharedPreferences("patch_review_inbox", Context.MODE_PRIVATE);
    }

    static JSONArray list(Context context) {
        String repository = AppCatalog.repository(context);
        try {
            return new JSONArray(cache(context).getString(repository, "[]"));
        } catch (Exception malformed) {
            return new JSONArray();
        }
    }

    static JSONObject get(Context context, String id) {
        JSONArray inbox = list(context);
        for (int i = 0; i < inbox.length(); i++) {
            JSONObject item = inbox.optJSONObject(i);
            if (item != null && item.optString("id").equals(id)) return item;
        }
        return null;
    }

    static synchronized void refresh(Context context) throws Exception {
        String repository = AppCatalog.repository(context);
        if (GitHubClient.repository(repository) == null) return;
        String token = new PrivateAccess(context).read(repository);
        if (token.isEmpty()) return;
        verifyPrivate(repository, token);
        JSONArray inbox = new JSONArray();
        JSONArray previous = list(context);
        for (String filename : filenames(directory(repository, token, REVIEWS))) {
            String profileId = filename.substring(0, filename.length() - 5);
            try {
                JSONObject proposal = proposal(repository,token,profileId);
                if (proposal == null) continue;
                JSONObject decision = optionalContent(repository,token,DECISIONS + "/" + filename);
                if (decision != null && proposal.getString("id").equals(decision.optString("id"))
                    && validDecision(decision.optString("decision"))) {
                    proposal.put("decision", decision.getString("decision"));
                }
                observeInstallation(context, proposal);
                inbox.put(proposal);
            } catch (Exception unavailable) {
                if (Thread.currentThread().isInterrupted() || unavailable instanceof InterruptedException) throw unavailable;
                if (unavailable instanceof GitHubClient.GitHubFailure &&
                    ((GitHubClient.GitHubFailure) unavailable).code == 401) throw unavailable;
                for (int i = 0; i < previous.length(); i++) {
                    JSONObject old = previous.optJSONObject(i);
                    if (old != null && profileId.equals(old.optString("profileId"))) {
                        old.put("stale",true).put("installedMatched",false);
                        inbox.put(old);
                        break;
                    }
                }
            }
        }
        requireCurrentRepository(context, repository);
        if (!cache(context).edit().putString(repository,inbox.toString()).commit()) {
            throw new IllegalStateException("No se pudo guardar la bandeja de actualizaciones.");
        }
        for (int index = 0; index < inbox.length(); index++) {
            JSONObject item = inbox.getJSONObject(index);
            if (item.optBoolean("stale")) continue;
            if (pending(item) && !validDecision(item.optString("decision"))) {
                PatchReviewNotifications.notify(context,item);
            } else {
                PatchReviewNotifications.dismiss(context,item.getString("id"));
            }
        }
    }

    static synchronized void decide(Context context, String id, String decision) throws Exception {
        if (!sha(id) || !validDecision(decision)) throw new IllegalArgumentException("La decisión no es válida.");
        JSONObject cached = get(context,id);
        if (cached == null) throw new IllegalStateException("Esta propuesta ya no está en la bandeja.");
        String repository = AppCatalog.repository(context);
        String token = new PrivateAccess(context).read(repository);
        verifyPrivate(repository,token);
        String profileId = profileId(cached.getString("profileId"));
        JSONObject current = proposal(repository,token,profileId);
        if (current == null || !id.equals(current.getString("id")) || !pending(current)) {
            throw new IllegalStateException("El candidato cambió. Actualiza la bandeja antes de decidir.");
        }
        if ("accept".equals(decision) && current.getJSONArray("blockers").length() != 0) {
            throw new IllegalStateException("Este candidato tiene requisitos pendientes y no puede aceptarse.");
        }
        String path = "/contents/" + DECISIONS + "/" + profileId + ".json";
        JSONObject old = null;
        try {
            old = new JSONObject(GitHubClient.read(repository,path,token));
        } catch (GitHubClient.GitHubFailure missing) {
            if (missing.code != 404) throw missing;
        }
        requireCurrentRepository(context,repository);
        JSONObject saved = new JSONObject().put("id",id).put("decision",decision);
        JSONObject change = new JSONObject().put("message","Record MorpheFlow patch review")
            .put("content",Base64.encodeToString(saved.toString().getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP));
        if (old != null) change.put("sha",old.getString("sha"));
        GitHubClient.api(repository,path,token,"PUT",change);
        // Reflect the confirmed write even if a subsequent refresh is temporarily unavailable.
        JSONArray inbox = list(context);
        for (int i = 0; i < inbox.length(); i++) {
            JSONObject item = inbox.getJSONObject(i);
            if (id.equals(item.optString("id"))) item.put("decision",decision);
        }
        requireCurrentRepository(context,repository);
        cache(context).edit().putString(repository,inbox.toString()).apply();
    }

    private static JSONArray directory(String repository, String token, String path) throws Exception {
        try {
            return new JSONArray(GitHubClient.read(repository,"/contents/" + path,token));
        } catch (GitHubClient.GitHubFailure missing) {
            if (missing.code == 404) return new JSONArray();
            throw missing;
        }
    }

    private static java.util.List<String> filenames(JSONArray entries) throws Exception {
        java.util.List<String> names = new java.util.ArrayList<>();
        for (int i = 0; i < entries.length(); i++) {
            JSONObject entry = entries.getJSONObject(i);
            String filename = entry.optString("name");
            if ("file".equals(entry.optString("type")) && filename.matches("[a-z][a-z0-9-]{0,62}\\.json")) {
                names.add(filename);
            }
        }
        return names;
    }

    private static JSONObject optionalContent(String repository, String token, String path) throws Exception {
        try {
            byte[] content = GitHubClient.rawContent(repository,path,token,256 * 1024);
            String text = new String(content,StandardCharsets.UTF_8);
            BridgeSelections.boundedJson(text);
            return new JSONObject(text);
        } catch (GitHubClient.GitHubFailure missing) {
            if (missing.code == 404) return null;
            throw missing;
        }
    }

    private static JSONObject proposal(String repository, String token, String profileId) throws Exception {
        JSONObject item = optionalContent(repository,token,REVIEWS + "/" + profileId(profileId) + ".json");
        if (item == null) return null;
        if (!profileId.equals(item.getString("profileId")) || !sha(item.optString("id"))
            || !sha(item.optString("candidateSha256")) || item.optLong("candidateVersionCode") <= 0
            || !item.optString("packageName").matches("[A-Za-z0-9_]+(?:\\.[A-Za-z0-9_]+)+")) {
            throw new IllegalArgumentException("La propuesta no identifica un candidato válido.");
        }
        for (String field : new String[]{"kept","removed","added","blockers"}) item.getJSONArray(field);
        item.remove("decision");
        return item;
    }

    private static void observeInstallation(Context context, JSONObject proposal) throws Exception {
        proposal.put("installedMatched",false);
        try {
            String pkg = proposal.getString("packageName");
            PackageInfo info = context.getPackageManager().getPackageInfo(pkg,0);
            proposal.put("installedVersionObserved", info.versionName);
            long versionCode = Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode;
            String expected = proposal.optString("referenceCertificateSha256");
            String reference = proposal.optString("referenceSha256");
            if (!"last-published".equals(proposal.optString("referenceKind"))
                || !"effective".equals(proposal.optString("referenceSelectionKind")) || !sha(expected) || !sha(reference)
                || versionCode != proposal.optLong("referenceVersionCode")
                || !proposal.optString("previousVersion").equals(info.versionName)) return;
            JSONObject profile = new JSONObject().put("package",pkg).put("expectedPatchedCertificate",expected);
            JSONObject match = PublishedBuild.installed(context,profile,new JSONObject().put("sha256",reference));
            proposal.put("installedMatched","same".equals(match.optString("state")));
        } catch (InterruptedException | java.io.InterruptedIOException interrupted) {
            throw interrupted;
        } catch (Exception unavailable) {
            // The UI can still show the reference, with installation evidence explicitly unknown.
        }
    }

    private static void verifyPrivate(String repository, String token) throws Exception {
        if (!GitHubClient.isPrivate(repository,token)) {
            throw new GitHubClient.GitHubFailure("Conecta el repositorio privado para revisar candidatos.");
        }
    }

    private static void requireCurrentRepository(Context context, String repository) {
        if (!repository.equals(AppCatalog.repository(context))) {
            throw new IllegalStateException("El repositorio cambió. Vuelve a abrir la bandeja.");
        }
    }

    private static String profileId(String value) {
        if (!value.matches("[a-z][a-z0-9-]{0,62}")) throw new IllegalArgumentException("Identificador de perfil no válido.");
        return value;
    }

    private static boolean sha(String value) { return value != null && value.matches("[0-9a-f]{64}"); }
    private static boolean validDecision(String value) { return "accept".equals(value) || "keep".equals(value); }
    private static boolean pending(JSONObject value) { return "pending".equals(value.optString("status","pending")); }
}
