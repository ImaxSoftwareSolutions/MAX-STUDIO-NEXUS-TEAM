package pro.sketchware.coins;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.Application;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import pro.sketchware.activities.main.activities.MainActivity;

/**
 * Every 10 minutes an ad is shown (while the app is open). 2 minutes before it, a notification
 * "ad in 2 minutes" is posted. State is kept in SharedPreferences so closing the app does not reset it.
 */
public final class AdScheduler implements Application.ActivityLifecycleCallbacks {
    private static final String PREFS = "max_ad_scheduler";
    private static final String KEY_NEXT = "next_ad_at";
    private static final String KEY_WARNED_FOR = "warned_for";
    private static final String CHANNEL_ID = "ad_reminder";
    private static final int NOTIFICATION_ID = 7101;
    private static final int ALARM_REQUEST = 7102;
    private static final long TICK_MS = 10_000;

    private final Application app;
    private final SharedPreferences sp;
    private final Handler handler = new Handler(Looper.getMainLooper());
    @Nullable
    private Activity resumed;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            onTick();
            if (resumed != null) handler.postDelayed(this, TICK_MS);
        }
    };

    private AdScheduler(Application app) {
        this.app = app;
        this.sp = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static void install(Application app) {
        app.registerActivityLifecycleCallbacks(new AdScheduler(app));
    }

    private void onTick() {
        Activity a = resumed;
        if (a == null || a.isFinishing()) return;
        if (!AccountStore.isLoggedIn() || a instanceof AuthActivity) return;

        long now = System.currentTimeMillis();
        long next = sp.getLong(KEY_NEXT, 0);
        if (next == 0) {
            next = now + CoinConfig.AD_INTERVAL_MS;
            sp.edit().putLong(KEY_NEXT, next).apply();
            scheduleWarningAlarm(app, next);
        }

        if (sp.getLong(KEY_WARNED_FOR, 0) != next) {
            // the 2 minute notice for this ad was not sent yet
            if (now >= next - CoinConfig.WARNING_BEFORE_MS) {
                if (now >= next) {
                    // app was closed when the ad was due -> still give a 2 minute notice first
                    next = now + CoinConfig.WARNING_BEFORE_MS;
                    sp.edit().putLong(KEY_NEXT, next).apply();
                }
                sp.edit().putLong(KEY_WARNED_FOR, next).apply();
                postWarning(app, next);
                Toast.makeText(app, "Ad will appear in 2 minutes", Toast.LENGTH_LONG).show();
            }
            return;
        }

        if (now >= next && !RewardedAdHelper.isShowing()) {
            // if no ad is loaded yet, show() returns false and we simply retry on the next tick
            RewardedAdHelper.show(a, CoinConfig.REASON_SCHEDULED, rewarded -> scheduleNextAfterAd());
        }
    }

    private void scheduleNextAfterAd() {
        long next = System.currentTimeMillis() + CoinConfig.AD_INTERVAL_MS;
        sp.edit().putLong(KEY_NEXT, next).apply();
        scheduleWarningAlarm(app, next);
    }

    // ---------- notification + alarm ----------

    static void onWarningAlarm(Context context) {
        SharedPreferences sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long next = sp.getLong(KEY_NEXT, 0);
        if (next == 0 || sp.getLong(KEY_WARNED_FOR, 0) == next || !AccountStore.isLoggedIn()) return;
        sp.edit().putLong(KEY_WARNED_FOR, next).apply();
        postWarning(context, next);
    }

    private static void scheduleWarningAlarm(Context context, long adAt) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = PendingIntent.getBroadcast(context, ALARM_REQUEST,
                new Intent(context, AdWarnReceiver.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        long at = Math.max(adAt - CoinConfig.WARNING_BEFORE_MS, System.currentTimeMillis() + 1000);
        am.set(AlarmManager.RTC, at, pi); // inexact alarm: needs no special permission
    }

    private static void postWarning(Context context, long adAt) {
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && nm != null) {
            nm.createNotificationChannel(new NotificationChannel(CHANNEL_ID, "Ad reminder", NotificationManager.IMPORTANCE_HIGH));
        }
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return;

        PendingIntent open = PendingIntent.getActivity(context, 0,
                new Intent(context, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        long secondsLeft = Math.max(0, (adAt - System.currentTimeMillis()) / 1000);
        String text = secondsLeft > 90
                ? "An ad will appear in 2 minutes. Watch it to earn " + CoinConfig.COINS_PER_AD + " coins."
                : "An ad will appear very soon. Watch it to earn " + CoinConfig.COINS_PER_AD + " coins.";
        Notification n = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle("Ad in 2 minutes")
                .setContentText(text)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(open)
                .build();
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, n);
        } catch (SecurityException ignored) {
            // POST_NOTIFICATIONS not granted
        }
    }

    // ---------- lifecycle ----------

    @Override
    public void onActivityResumed(@NonNull Activity activity) {
        resumed = activity;
        handler.removeCallbacks(tick);
        handler.postDelayed(tick, 1500);
    }

    @Override
    public void onActivityPaused(@NonNull Activity activity) {
        if (resumed == activity) {
            resumed = null;
            handler.removeCallbacks(tick);
        }
    }

    @Override
    public void onActivityCreated(@NonNull Activity activity, @Nullable Bundle savedInstanceState) {
    }

    @Override
    public void onActivityStarted(@NonNull Activity activity) {
    }

    @Override
    public void onActivityStopped(@NonNull Activity activity) {
    }

    @Override
    public void onActivitySaveInstanceState(@NonNull Activity activity, @NonNull Bundle outState) {
    }

    @Override
    public void onActivityDestroyed(@NonNull Activity activity) {
    }
}
