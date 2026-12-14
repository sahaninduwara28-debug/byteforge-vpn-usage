package lk.electrohub.rashxusage;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

public class ReminderReceiver extends BroadcastReceiver {
    private static final String CHANNEL = "rashx_subscription_expiry";

    @Override
    public void onReceive(Context context, Intent intent) {
        String name = intent.getStringExtra("link_name");
        int stage = intent.getIntExtra("stage", 2);
        if (name == null || name.trim().isEmpty()) name = "Your subscription";

        NotificationManager manager =
            (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                CHANNEL, "RashX subscription reminders", NotificationManager.IMPORTANCE_DEFAULT);
            channel.setDescription("Reminders for saved RashX subscription expiry dates.");
            manager.createNotificationChannel(channel);
        }

        boolean showContent = context.getSharedPreferences("rashx_security", Context.MODE_PRIVATE)
            .getBoolean("show_notification_content", true);
        String text;
        if (showContent) {
            text = stage == 1
                ? name + " is due to expire tomorrow."
                : name + " reaches its saved expiry date today.";
        } else {
            text = "A saved subscription reminder is due.";
        }

        android.app.Notification notification;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notification = new android.app.Notification.Builder(context, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("RashX subscription reminder")
                .setContentText(text)
                .setAutoCancel(true)
                .build();
        } else {
            notification = new android.app.Notification.Builder(context)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("RashX subscription reminder")
                .setContentText(text)
                .setAutoCancel(true)
                .build();
        }
        manager.notify((intent.getAction() == null ? name : intent.getAction()).hashCode(), notification);
    }
}
