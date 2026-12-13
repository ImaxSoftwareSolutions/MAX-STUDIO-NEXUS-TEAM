package pro.sketchware.coins;

import android.app.Activity;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.NonNull;

import com.google.android.gms.ads.AdError;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.FullScreenContentCallback;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.rewarded.RewardedAd;
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback;

/** Loads / shows the AdMob rewarded ad and credits coins only after the user completed it. */
public final class RewardedAdHelper {
    private static final String TAG = "RewardedAd";

    public interface Done {
        /** Called when the ad is closed (or could not be shown). */
        void onDone(boolean rewarded);
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static Context appContext;
    private static RewardedAd rewardedAd;
    private static boolean initialized;
    private static boolean loading;
    private static boolean showing;
    private static boolean waitingForAd;
    private static boolean returnAdPending;

    private RewardedAdHelper() {
    }

    public static void init(Context context) {
        if (initialized) return;
        initialized = true;
        appContext = context.getApplicationContext();
        MobileAds.initialize(appContext, status -> {
        });
        load();
    }

    private static void debug(String text) {
        Log.w(TAG, text);
        if (CoinConfig.DEBUG_MESSAGES && appContext != null) {
            MAIN.post(() -> Toast.makeText(appContext, text, Toast.LENGTH_LONG).show());
        }
    }

    /** Set when a project is opened: the next time the project list is shown, an ad appears ("back" ad). */
    public static void setReturnAdPending(boolean pending) {
        returnAdPending = pending;
    }

    /** Called by the project list when it comes back to the screen. Shows the "back" ad if one is due and ready. */
    public static void showReturnAdIfPending(Activity activity) {
        if (!returnAdPending) return;
        returnAdPending = false;
        if (!AccountStore.isLoggedIn() || activity == null || activity.isFinishing()) return;
        show(activity, CoinConfig.REASON_PROJECT_BACK, null);
    }

    public static boolean isShowing() {
        return showing;
    }

    public static boolean isReady() {
        return rewardedAd != null;
    }

    public static void load() {
        if (appContext == null || loading || rewardedAd != null) return;
        loading = true;
        RewardedAd.load(appContext, CoinConfig.rewardedUnitId(), new AdRequest.Builder().build(), new RewardedAdLoadCallback() {
            @Override
            public void onAdLoaded(@NonNull RewardedAd ad) {
                Log.i(TAG, "AdMob ad loaded");
                rewardedAd = ad;
                loading = false;
            }

            @Override
            public void onAdFailedToLoad(@NonNull LoadAdError error) {
                debug("AdMob ad not loaded: " + error.getCode() + " - " + error.getMessage());
                rewardedAd = null;
                loading = false;
                MAIN.postDelayed(RewardedAdHelper::load, 30_000);
            }
        });
    }

    /**
     * Shows the ad if one is ready.
     *
     * @return false if no ad could be shown right now ({@code done} is NOT called in that case).
     */
    public static boolean show(Activity activity, String reason, Done done) {
        if (showing) return false;
        if (rewardedAd == null) {
            load();
            return false;
        }
        final RewardedAd ad = rewardedAd;
        rewardedAd = null;
        showing = true;
        final boolean[] earned = {false};

        ad.setFullScreenContentCallback(new FullScreenContentCallback() {
            @Override
            public void onAdDismissedFullScreenContent() {
                showing = false;
                load();
                if (done != null) done.onDone(earned[0]);
            }

            @Override
            public void onAdFailedToShowFullScreenContent(@NonNull AdError adError) {
                debug("AdMob ad failed to show: " + adError.getCode() + " - " + adError.getMessage());
                showing = false;
                load();
                if (done != null) done.onDone(false);
            }
        });
        ad.show(activity, rewardItem -> {
            // The user completed the ad -> only now ask the server for coins.
            earned[0] = true;
            credit(activity.getApplicationContext(), reason);
        });
        return true;
    }

    /**
     * Project create/open: show an ad, then continue. If no ad is ready yet it waits up to 3 seconds for one
     * to load. If there is still none, the user continues without an ad (never blocked).
     */
    public static void showThen(Activity activity, String reason, Runnable next) {
        if (!AccountStore.isLoggedIn() || activity == null || activity.isFinishing()) {
            next.run();
            return;
        }
        if (waitingForAd) return; // a second tap while we are waiting for the first one
        if (isReady()) {
            if (!show(activity, reason, rewarded -> next.run())) next.run();
            return;
        }
        load();
        waitingForAd = true;
        Toast.makeText(activity, "Loading ad...", Toast.LENGTH_SHORT).show();
        final long start = SystemClock.elapsedRealtime();
        MAIN.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (isReady() && !activity.isFinishing()) {
                    waitingForAd = false;
                    if (!show(activity, reason, rewarded -> next.run())) next.run();
                } else if (activity.isFinishing() || SystemClock.elapsedRealtime() - start >= 3000) {
                    waitingForAd = false;
                    next.run();
                } else {
                    MAIN.postDelayed(this, 250);
                }
            }
        }, 250);
    }

    private static void credit(Context context, String reason) {
        CoinApi.addCoin(context, reason, (ok, json, error) -> {
            if (ok && json != null) {
                int total = json.optInt("coins", AccountStore.getCoins());
                AccountStore.setCoins(total);
                Toast.makeText(context, "+" + json.optInt("added", CoinConfig.COINS_PER_AD) + " coins \uD83E\uDE99  Total: " + total, Toast.LENGTH_LONG).show();
            } else if ("auth".equals(error)) {
                AccountStore.clear(); // token no longer valid -> login screen opens again
            } else if (error != null) {
                Toast.makeText(context, "Coins not added: " + error, Toast.LENGTH_LONG).show();
            }
        });
    }
}
