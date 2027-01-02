package id.jos.mitra;

import android.app.PendingIntent;
import android.content.Intent;
import android.net.Uri;
import android.content.SharedPreferences;
import android.os.Build;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

public class JosMitraFirebaseMessagingService extends FirebaseMessagingService {
    private static final String ORDER_CHANNEL_ID = "jos_mitra_orders_v7";
    private static final String GENERAL_CHANNEL_ID = "jos_mitra_general_v1";

    @Override
    public void onNewToken(String token) {
        super.onNewToken(token);
        getSharedPreferences("jos_mitra_push", MODE_PRIVATE)
            .edit().putString("fcm_token", token).apply();
    }

    @Override
    public void onMessageReceived(RemoteMessage message) {
        super.onMessageReceived(message);
        String title = "JOS - Pesanan Baru";
        String body = "Ada pembaruan pesanan. Buka aplikasi JOS Mitra.";
        if (message.getNotification() != null) {
            if (message.getNotification().getTitle() != null) title = message.getNotification().getTitle();
            if (message.getNotification().getBody() != null) body = message.getNotification().getBody();
        }
        if (message.getData() != null) {
            if (message.getData().get("title") != null) title = message.getData().get("title");
            if (message.getData().get("body") != null) body = message.getData().get("body");
        }

        String type = message.getData() == null ? "" : message.getData().getOrDefault("type", "");
        boolean isNewOrder = "new_order".equals(type);
        String channelId = isNewOrder ? ORDER_CHANNEL_ID : GENERAL_CHANNEL_ID;

        Intent open = new Intent(this, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pending = PendingIntent.getActivity(
            this, 4105, open,
            PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0)
        );
        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setVibrate(new long[]{0, 300, 120, 300, 120, 500})
            .setSound(isNewOrder ? Uri.parse("android.resource://" + getPackageName() + "/" + R.raw.jos_order_alert) : android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION))
            .setContentIntent(pending);

        try {
            NotificationManagerCompat.from(this).notify(
                (int) (System.currentTimeMillis() & 0x7fffffff), builder.build()
            );
        } catch (SecurityException ignored) {
            // Izin Android 13+ belum diberikan; tidak mengganggu penerimaan pesan FCM.
        }
    }
}
