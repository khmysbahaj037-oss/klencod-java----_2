package com.my.rafeeq;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;

public class ReminderReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        String title = intent.getStringExtra("title");
        String message = intent.getStringExtra("message");
        int notifId = intent.getIntExtra("id", 100);

        if (title == null) title = "تذكير من الرفيق اليومي";
        if (message == null) message = "حان الآن موعد مهمتك اليومية";

        SharedPreferences prefs = context.getSharedPreferences("RafeeqPrefs", Context.MODE_PRIVATE);
        boolean appSilentMode = prefs.getBoolean("silent_mode", false);

        AudioManager audioManager = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        boolean deviceIsSilent = (audioManager != null &&
                audioManager.getRingerMode() != AudioManager.RINGER_MODE_NORMAL);

        boolean playSound = (!appSilentMode && !deviceIsSilent);

        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        String channelId = playSound ? "rafeeq_bell_channel_v2" : "rafeeq_silent_channel_v2";

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager != null) {
            NotificationChannel channel = new NotificationChannel(
                    channelId,
                    playSound ? "تنبيهات الرفيق (بصوت ونطق)" : "تنبيهات الرفيق (صامت)",
                    NotificationManager.IMPORTANCE_HIGH
            );
            channel.setDescription("إشعارات رأس الشاشة للمهام اليومية والأذكار");
            channel.enableVibration(playSound);

            if (playSound) {
                Uri soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
                AudioAttributes attr = new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build();
                channel.setSound(soundUri, attr);
            } else {
                channel.setSound(null, null);
                channel.enableVibration(false);
            }
            manager.createNotificationChannel(channel);
        }

        Intent openAppIntent = new Intent(context, MainActivity.class);
        openAppIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent pendingIntent = PendingIntent.getActivity(context, notifId, openAppIntent, flags);

        Notification.Builder builder = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                ? new Notification.Builder(context, channelId)
                : new Notification.Builder(context);

        builder.setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(new Notification.BigTextStyle().bigText(message))
                .setAutoCancel(true)
                .setContentIntent(pendingIntent);

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            builder.setPriority(Notification.PRIORITY_MAX);
            if (playSound) {
                builder.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION));
            }
        }

        if (manager != null) {
            manager.notify(notifId, builder.build());
        }

        if (playSound) {
            String cleanText = (title + ". " + message).replaceAll("[^\\p{L}\\p{N}\\s،.؟!]", "");
            Intent speechIntent = new Intent(context, SpeechService.class);
            speechIntent.putExtra("speak_text", cleanText);
            context.startService(speechIntent);
        }
    }
}
