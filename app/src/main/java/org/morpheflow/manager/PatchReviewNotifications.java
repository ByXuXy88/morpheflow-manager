package org.morpheflow.manager;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import androidx.core.app.NotificationCompat;
import org.json.JSONArray;
import org.json.JSONObject;

final class PatchReviewNotifications {
    static final String CHANNEL = "patch_review";
    private static final String SEEN = "patch_review_notifications";

    private PatchReviewNotifications() {}

    static void ensureChannel(Context context) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(CHANNEL,
                "Cambios de parches", NotificationManager.IMPORTANCE_DEFAULT));
    }

    static boolean enabled(Context context) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        NotificationChannel channel = manager.getNotificationChannel(CHANNEL);
        return (Build.VERSION.SDK_INT < 33 ||
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
                && manager.areNotificationsEnabled()
                && (channel == null || channel.getImportance() != NotificationManager.IMPORTANCE_NONE);
    }

    static synchronized boolean notify(Context context, JSONObject proposal) {
        String id = proposal.optString("id");
        if (!id.matches("[a-f0-9]{64}") || !"pending".equals(proposal.optString("status"))
                || !proposal.isNull("decision") || !enabled(context)) return false;
        var seen = context.getSharedPreferences(SEEN, Context.MODE_PRIVATE);
        if (seen.getBoolean(id, false)) return false;
        ensureChannel(context);
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        String message = summary(proposal);
        PendingIntent open = PendingIntent.getActivity(context, 0,
                PatchReviewActivity.detailIntent(context, id),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        var notification = new NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_flow_monochrome)
                .setContentTitle(proposal.optString("appName", proposal.optString("packageName"))
                        + ": actualización pendiente")
                .setContentText(message)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(message))
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setAutoCancel(true)
                .setContentIntent(open)
                .build();
        try {
            manager.notify(id, 1, notification);
            seen.edit().putBoolean(id, true).apply();
            return true;
        } catch (SecurityException ignored) {
            return false; // Permission may have changed since enabled().
        }
    }

    static void dismiss(Context context, String id) {
        context.getSystemService(NotificationManager.class).cancel(id, 1);
    }

    static String summary(JSONObject proposal) {
        if (count(proposal, "blockers") > 0) return "Hay requisitos pendientes. Toca para revisar.";
        int removed = count(proposal, "removed");
        int added = count(proposal, "added");
        if ("unknown".equals(proposal.optString("referenceKind"))) {
            return "La selección instalada está sin confirmar. Toca para revisar.";
        }
        if (removed == 0 && added == 0) return "Toca para revisar los cambios de parches.";
        if (!proposal.optBoolean("installedMatched")) {
            return "Respecto a la referencia: " + removed + " menos y " + added + " más. Toca para revisar.";
        }
        return (removed == 1 ? "Se quitaría 1 parche" : "Se quitarían " + removed + " parches") +
                (added == 1 ? " y se añadiría 1." : " y se añadirían " + added + ".") + " Toca para revisar.";
    }

    private static int count(JSONObject proposal, String field) {
        JSONArray array = proposal.optJSONArray(field);
        return array == null ? 0 : array.length();
    }
}
