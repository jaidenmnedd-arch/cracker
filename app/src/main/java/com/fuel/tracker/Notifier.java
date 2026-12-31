package com.fuel.tracker;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

final class Notifier {
    static final String REMIND = "com.fuel.tracker.REMIND";
    static final String REFRESH = "com.fuel.tracker.REFRESH";

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    private static NotificationManager manager(Context c) {
        NotificationManager m = c.getSystemService(NotificationManager.class);
        m.createNotificationChannel(new NotificationChannel("total", "Today's calories", NotificationManager.IMPORTANCE_LOW));
        m.createNotificationChannel(new NotificationChannel("remind", "Daily reminder", NotificationManager.IMPORTANCE_DEFAULT));
        return m;
    }

    private static PendingIntent broadcast(Context c, String action, int code) {
        Intent i = new Intent(c, AlarmReceiver.class).setAction(action);
        return PendingIntent.getBroadcast(c, code, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static Notification.Builder base(Context c, String channel) {
        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(c, channel).setSmallIcon(R.drawable.ic_stat).setContentIntent(open);
    }

    static String summary(Context c, double total) {
        int goal = prefs(c).getInt("goal", 0);
        return Math.round(total) + (goal > 0 ? " of " + goal : "") + " calories today";
    }

    /** Shows or removes the always-on total. */
    static void update(Context c) {
        if (!prefs(c).getBoolean("persistent", true)) {
            manager(c).cancel(1);
            return;
        }
        try (LogDb log = new LogDb(c)) {
            manager(c).notify(1, base(c, "total")
                    .setContentTitle(summary(c, log.total(LogDb.today())))
                    .setContentText("Tap to add food")
                    .setOngoing(true)
                    .setOnlyAlertOnce(true)
                    .setShowWhen(false)
                    // Android 14+ lets people swipe ongoing notifications away, so put it back.
                    .setDeleteIntent(broadcast(c, REFRESH, 3))
                    .build());
        }
    }

    static void remind(Context c) {
        manager(c).notify(2, base(c, "remind")
                .setContentTitle("Log your food")
                .setContentText("Add anything you haven't entered today.")
                .setAutoCancel(true)
                .build());
    }

    private static long millis(LocalDateTime t) {
        return t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    /** Sets the next reminder and the midnight reset. Android may deliver them a few minutes late. */
    static void schedule(Context c) {
        AlarmManager alarms = c.getSystemService(AlarmManager.class);
        LocalDateTime now = LocalDateTime.now();
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,
                millis(LocalDate.now().plusDays(1).atTime(0, 0, 5)), broadcast(c, REFRESH, 1));
        PendingIntent reminder = broadcast(c, REMIND, 2);
        alarms.cancel(reminder);
        if (prefs(c).getBoolean("reminder", true)) {
            LocalDateTime next = LocalDate.now().atTime(prefs(c).getInt("hour", 19), prefs(c).getInt("minute", 0));
            if (!next.isAfter(now)) next = next.plusDays(1);
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis(next), reminder);
        }
    }
}
