package in.ritik.rsai;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

public class WakeWordBootReceiver extends BroadcastReceiver {
    private static final String CHANNEL_ID = "rs_ai_boot_resume";
    private static final int NOTIFICATION_ID = 7404;

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) return;

        boolean wasEnabled = context.getSharedPreferences("rs_ai_app_settings", Context.MODE_PRIVATE)
            .getBoolean("wake_word_on", false);
        if (!wasEnabled) return;

        if (Build.VERSION.SDK_INT >= 33
                && context.checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                    != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null || !manager.areNotificationsEnabled()) return;

        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(new NotificationChannel(
                CHANNEL_ID, "RS AI Wake Word Resume", NotificationManager.IMPORTANCE_DEFAULT));
        }

        Intent openApp = new Intent(context, MainActivity.class);
        openApp.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent contentIntent = PendingIntent.getActivity(
            context, 7404, openApp,
            PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));

        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
            ? new Notification.Builder(context, CHANNEL_ID)
            : new Notification.Builder(context);
        Notification notification = builder
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("RS AI • Hey RS फिर शुरू करें")
            .setContentText("फोन रीस्टार्ट हुआ है। RS AI खोलें; पहले से ON Hey RS फिर चालू करने की कोशिश करेगा।")
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build();
        manager.notify(NOTIFICATION_ID, notification);
    }
}
