package lk.electrohub.byteforgevpnusage;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import org.json.JSONObject;

final class ReminderScheduler {
    private ReminderScheduler() {}

    static void schedule(Context context, JSONObject link) {
        // Remove any previously scheduled alerts for this link before applying
        // a changed expiry date, so stale "tomorrow" reminders cannot fire.
        cancel(context, link);
        long expiry = link.optLong("expiryAt", 0L);
        if (expiry <= System.currentTimeMillis()) return;
        String id = link.optString("id", link.optString("name", "vpn") + link.optString("link", "").hashCode());
        String name = link.optString("name", "VPN link");
        long dayBefore = expiry - 24L * 60L * 60L * 1000L;
        if (dayBefore > System.currentTimeMillis()) set(context, id, name, dayBefore, 1);
        set(context, id, name, expiry, 2);
    }

    static void cancel(Context context, JSONObject link) {
        String id = link.optString("id", link.optString("name", "vpn") + link.optString("link", "").hashCode());
        cancelOne(context, id, 1);
        cancelOne(context, id, 2);
    }

    private static void set(Context context, String id, String name, long when, int stage) {
        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.putExtra("link_name", name);
        intent.putExtra("stage", stage);
        intent.setAction("lk.electrohub.byteforgevpnusage.EXPIRY." + id + "." + stage);
        PendingIntent pending = PendingIntent.getBroadcast(
            context, (id + stage).hashCode() & 0x7fffffff, intent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        AlarmManager alarm = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarm == null) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pending);
        } else {
            alarm.set(AlarmManager.RTC_WAKEUP, when, pending);
        }
    }

    private static void cancelOne(Context context, String id, int stage) {
        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.setAction("lk.electrohub.byteforgevpnusage.EXPIRY." + id + "." + stage);
        PendingIntent pending = PendingIntent.getBroadcast(
            context, (id + stage).hashCode() & 0x7fffffff, intent,
            PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (pending != null) {
            AlarmManager alarm = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            if (alarm != null) alarm.cancel(pending);
            pending.cancel();
        }
    }
}
