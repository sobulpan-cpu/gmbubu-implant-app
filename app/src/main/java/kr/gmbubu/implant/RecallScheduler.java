package kr.gmbubu.implant;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 점검 알림 예약. 화면이 계산한 일정 목록을 받아 휴대폰 알람으로 걸어 둡니다.
 * 정확한 시각 알람 권한이 필요 없도록 대략적인 시각(몇 분 오차)으로 겁니다.
 */
final class RecallScheduler {
    private RecallScheduler() {}

    private static final String PREFS = "recall";
    private static final String KEY_JSON = "json";
    private static final String KEY_COUNT = "count";
    private static final int MAX = 30;

    static void save(Context c, String json) {
        prefs(c).edit().putString(KEY_JSON, json == null ? "[]" : json).apply();
    }

    static void apply(Context c) {
        SharedPreferences p = prefs(c);
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;

        // 예전에 걸어 둔 알람 지우기
        int old = p.getInt(KEY_COUNT, 0);
        for (int i = 0; i < old; i++) am.cancel(pending(c, i, null, null));

        int n = 0;
        try {
            JSONArray arr = new JSONArray(p.getString(KEY_JSON, "[]"));
            long now = System.currentTimeMillis();
            for (int i = 0; i < arr.length() && n < MAX; i++) {
                JSONObject o = arr.getJSONObject(i);
                long t = o.optLong("t", 0);
                if (t <= now) continue;
                am.set(AlarmManager.RTC_WAKEUP, t, pending(c, n, o.optString("title"), o.optString("body")));
                n++;
            }
        } catch (Exception ignored) {
        }
        p.edit().putInt(KEY_COUNT, n).apply();
    }

    private static PendingIntent pending(Context c, int id, String title, String body) {
        Intent i = new Intent(c, RecallReceiver.class);
        i.putExtra("id", id);
        if (title != null) i.putExtra("title", title);
        if (body != null) i.putExtra("body", body);
        return PendingIntent.getBroadcast(c, id, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
