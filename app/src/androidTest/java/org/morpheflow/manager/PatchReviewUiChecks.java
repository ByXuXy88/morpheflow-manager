package org.morpheflow.manager;

import android.content.Context;
import android.content.Intent;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.function.BiConsumer;

final class PatchReviewUiChecks {
    static void run(Context context, BiConsumer<Boolean, String> check) throws Exception {
        String music = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";
        String reddit = "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb";
        Intent first = PatchReviewActivity.detailIntent(context, music);
        Intent second = PatchReviewActivity.detailIntent(context, reddit);
        check.accept(!first.filterEquals(second), "simultaneous notifications keep distinct targets");
        check.accept(first.getComponent().getClassName().equals(PatchReviewActivity.class.getName())
                && first.getData().getLastPathSegment().equals(music), "notification opens the exact candidate");

        JSONObject proposal = new JSONObject().put("installedMatched", true)
                .put("referenceKind", "last-published")
                .put("kept", new JSONArray().put(new JSONObject().put("name", "Downloads").put("previousName", "Save")))
                .put("removed", new JSONArray().put(new JSONObject().put("name", "Artwork")))
                .put("added", new JSONArray().put(new JSONObject().put("name", "Lyrics")))
                .put("blockers", new JSONArray());
        check.accept(PatchReviewNotifications.summary(proposal).contains("Se quitaría 1 parche y se añadiría 1"),
                "rename does not count as removal or addition");
        proposal.put("installedMatched", false);
        check.accept(PatchReviewNotifications.summary(proposal).startsWith("Respecto a la referencia"),
                "notification describes an unmatched reference accurately");
        proposal.put("referenceKind", "unknown");
        check.accept(PatchReviewNotifications.summary(proposal).contains("sin confirmar"),
                "notification does not claim changes from an unknown installation");
        proposal.put("blockers", new JSONArray().put("Falta GmsCore"));
        check.accept(PatchReviewNotifications.summary(proposal).contains("requisitos pendientes"),
                "notification signals a blocking requirement");
    }

    private PatchReviewUiChecks() {}
}
