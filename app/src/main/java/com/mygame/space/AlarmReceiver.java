package com.mygame.space;
import android.app.*;
import android.content.*;
import android.os.Build;

public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        String chId = "harb_elfarakh_ch";
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(chId, "تنبيهات حرب الفراخ", NotificationManager.IMPORTANCE_HIGH);
            nm.createNotificationChannel(ch);
        }
        Intent open = new Intent(ctx, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(ctx, 0, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = (Build.VERSION.SDK_INT >= 26) ? new Notification.Builder(ctx, chId) : new Notification.Builder(ctx);
        b.setSmallIcon(android.R.drawable.ic_dialog_info)
         .setContentTitle("🚀 حرب الفراخ في الفضاء - GeoAMR")
         .setContentText("عدّى 24 ساعة! الفراخ بتستعد لهجوم جديد، ادخل دافع عن المجرة وافتح الخزائن الذهبية 🔑")
         .setAutoCancel(true)
         .setContentIntent(pi);
        nm.notify(1001, b.build());
    }
}
