package org.morpheflow.manager;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.LinearLayout;
import androidx.activity.OnBackPressedCallback;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class PatchReviewActivity extends FlowPageActivity {
    private static final String EXTRA_ID = "patchReviewId";
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private String selectedId;
    private String status;
    private boolean refreshing;
    private boolean deciding;

    static Intent detailIntent(Context context, String id) {
        return new Intent(context, PatchReviewActivity.class)
                .setData(new Uri.Builder().scheme("morpheflow").authority("patch-review").appendPath(id).build())
                .putExtra(EXTRA_ID, id);
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        selectedId = state == null ? getIntent().getStringExtra(EXTRA_ID) : state.getString(EXTRA_ID);
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (selectedId == null) {
                    finish();
                } else {
                    selectedId = null;
                    render();
                }
            }
        });
        refresh();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putString(EXTRA_ID, selectedId);
        super.onSaveInstanceState(state);
    }

    @Override protected void onResume() {
        super.onResume();
        if (selectedId == null) render();
    }

    private void refresh() {
        if (refreshing) return;
        refreshing = true;
        status = "Buscando propuestas…";
        render();
        worker.execute(() -> {
            String result = null;
            try {
                PatchReviewStore.refresh(getApplicationContext());
            } catch (Exception error) {
                result = "No se pudo actualizar la bandeja. Puedes consultar las propuestas guardadas.";
            }
            String message = result;
            post(() -> {
                refreshing = false;
                status = message;
                render();
            });
        });
    }

    private void render() {
        createPage(selectedId == null ? "Revisión de actualizaciones" : "Detalle del candidato");
        if (status != null) text(status);
        if (selectedId == null) {
            showInbox();
        } else {
            JSONObject row = PatchReviewStore.get(this, selectedId);
            if (row == null) {
                text("Esta propuesta ya no está disponible.");
                button("Volver a la bandeja", () -> {
                    selectedId = null;
                    render();
                });
            } else {
                showDetail(row);
            }
        }
    }

    private void showInbox() {
        JSONArray inbox = PatchReviewStore.list(this);
        if (inbox.length() == 0 && !refreshing) text("No hay propuestas guardadas.");
        for (int i = 0; i < inbox.length(); i++) {
            JSONObject row = inbox.optJSONObject(i);
            if (row == null) continue;
            String id = row.optString("id");
            if (!id.matches("[a-f0-9]{64}")) continue;
            String title = row.optString("appName", row.optString("packageName"));
            String version = row.optString("candidateVersion");
            LinearLayout card = section(title + " · " + version);
            add(card, label(decisionStatus(row), 15, false));
            button(card, "Revisar candidato", () -> {
                selectedId = id;
                render();
            });
        }
        button("Buscar propuestas", this::refresh).setEnabled(!refreshing);
        if (!PatchReviewNotifications.enabled(this)) {
            text("Los avisos de Android están desactivados. Las propuestas siguen disponibles aquí.");
            button("Activar avisos", this::openNotificationSettings);
        }
    }

    private void showDetail(JSONObject row) {
        add(page, label(row.optString("appName", row.optString("packageName")), 23, true));
        if (row.optBoolean("stale")) text("Última copia guardada. Busca propuestas para confirmar que sigue vigente.");
        if (row.optBoolean("installedMatched")) {
            text("Instalada: " + row.optString("previousVersion") + " · APK verificado");
        } else {
            String installed = row.optString("installedVersionObserved", "");
            text(installed.trim().isEmpty() ? "Instalación actual sin confirmar."
                    : "Versión detectada en Android: " + installed + ". Sus parches no se han confirmado.");
            String reference = row.optString("previousVersion", "");
            if ("last-published".equals(row.optString("referenceKind")) && !reference.trim().isEmpty()) {
                if ("verified-selection".equals(row.optString("referenceSelectionKind"))) {
                    text("Las listas usan la selección guardada de la última publicación (" + reference
                            + "). Esa publicación no tiene un informe de todos los parches aplicados.");
                } else {
                    text("Las listas comparan con la última publicación verificada (" + reference + ").");
                }
            } else {
                text("No hay una referencia verificada de los parches anteriores.");
            }
        }
        text("Propuesta: " + row.optString("candidateVersion", "Sin versión")
                + " · código " + row.optString("candidateVersionCode", "sin confirmar"));
        text(decisionStatus(row));
        JSONArray blockers = row.optJSONArray("blockers");
        if (blockers != null && blockers.length() > 0) {
            LinearLayout block = section("Requisitos pendientes");
            for (int i = 0; i < blockers.length(); i++) add(block, label(blockers.optString(i), 15, false));
        }
        changes(row, "kept", "Se mantienen");
        changes(row, "removed", "Se quitan");
        changes(row, "added", "Se añaden");
        if ("pending".equals(row.optString("status")) && row.isNull("decision")) {
            String id = row.optString("id");
            button("Aceptar este candidato", () -> decide(id, "accept"))
                    .setEnabled(!deciding && blockers != null && blockers.length() == 0);
            button("Conservar mi versión", () -> decide(id, "keep")).setEnabled(!deciding);
        }
    }

    private void changes(JSONObject row, String key, String title) {
        LinearLayout block = section(title);
        JSONArray patches = row.optJSONArray(key);
        if (patches == null || patches.length() == 0) {
            String empty = "unknown".equals(row.optString("referenceKind"))
                    ? "Sin cambios confirmados en esta lista." : "Ninguno";
            add(block, label(empty, 15, false));
            return;
        }
        for (int i = 0; i < patches.length(); i++) {
            JSONObject patch = patches.optJSONObject(i);
            if (patch == null) continue;
            add(block, label(patch.optString("name"), 16, true));
            String previous = patch.optString("previousName", "");
            if (!previous.trim().isEmpty()) add(block, label("Renombrado · Antes: " + previous, 14, false));
            String reason = reasonLabel(patch.optString("reason", ""));
            if (!reason.trim().isEmpty()) add(block, label(reason, 14, false));
            String description = patch.optString("description", "");
            add(block, label(description.trim().isEmpty() ? "Función sin documentar." : description, 15, false));
        }
    }

    private static String reasonLabel(String reason) {
        return switch (reason) {
            case "removed", "withdrawn" -> "Retirado del catálogo";
            case "absent-from-candidate-catalog" -> "Ausente del catálogo utilizado por el candidato";
            case "unconfirmed" -> "Motivo sin confirmar";
            case "incompatible" -> "Incompatible con la versión propuesta";
            case "deselected", "not-selected" -> "No seleccionado en este candidato";
            case "renamed", "added", "retained", "" -> "";
            default -> reason;
        };
    }

    private LinearLayout section(String title) {
        LinearLayout card = column();
        card.setBackground(style.shape(style.card, 20, false));
        card.setPadding(dp(16), dp(12), dp(16), dp(12));
        add(card, label(title, 18, true));
        add(page, card);
        return card;
    }

    private static String decisionStatus(JSONObject row) {
        String state = row.optString("status");
        if ("superseded".equals(state)) return "Sustituido por otro candidato";
        if ("published".equals(state)) return "Actualización publicada";
        return switch (row.optString("decision", "")) {
            case "accept" -> "Candidato aceptado";
            case "keep" -> "Has elegido conservar tu versión";
            default -> "pending".equals(state) ? "Pendiente de revisión" : "Estado por confirmar";
        };
    }

    private void decide(String id, String decision) {
        if (deciding) return;
        deciding = true;
        status = "Guardando tu decisión…";
        render();
        worker.execute(() -> {
            String result;
            try {
                PatchReviewStore.decide(getApplicationContext(), id, decision);
                PatchReviewNotifications.dismiss(getApplicationContext(), id);
                result = "Decisión guardada.";
            } catch (Exception error) {
                result = "No se pudo confirmar la decisión. Actualiza la bandeja y revisa el candidato vigente.";
            }
            String message = result;
            post(() -> {
                deciding = false;
                status = message;
                render();
            });
        });
    }

    private void openNotificationSettings() {
        PatchReviewNotifications.ensureChannel(this);
        if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
                !getPreferences(MODE_PRIVATE).getBoolean("permissionAsked", false)) {
            getPreferences(MODE_PRIVATE).edit().putBoolean("permissionAsked", true).apply();
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 7);
            return;
        }
        boolean appEnabled = getSystemService(android.app.NotificationManager.class).areNotificationsEnabled();
        Intent settings = new Intent(appEnabled ? Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS
                : Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
        if (appEnabled) settings.putExtra(Settings.EXTRA_CHANNEL_ID, PatchReviewNotifications.CHANNEL);
        startActivity(settings);
    }

    private void post(Runnable action) {
        runOnUiThread(() -> {
            if (!isFinishing() && !isDestroyed()) action.run();
        });
    }

    @Override protected void onDestroy() {
        worker.shutdownNow();
        super.onDestroy();
    }
}
