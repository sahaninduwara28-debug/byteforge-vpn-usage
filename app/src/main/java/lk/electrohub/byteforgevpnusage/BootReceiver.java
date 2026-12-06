package lk.electrohub.byteforgevpnusage;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import org.json.JSONArray;
import org.json.JSONObject;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (!Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) return;
        JSONArray links = VaultStore.readLinks(context);
        if (links == null) return;
        for (int i = 0; i < links.length(); i++) {
            JSONObject link = links.optJSONObject(i);
            if (link != null && link.optLong("expiryAt", 0L) > System.currentTimeMillis()) {
                ReminderScheduler.schedule(context, link);
            }
        }
    }
}
