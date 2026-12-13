package pro.sketchware.coins;

import android.app.Activity;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.widget.Toast;

import com.unity3d.ads.IUnityAdsInitializationListener;
import com.unity3d.ads.IUnityAdsLoadListener;
import com.unity3d.ads.IUnityAdsShowListener;
import com.unity3d.ads.UnityAds;
import com.unity3d.ads.UnityAdsShowOptions;

/** Loads / shows the Unity rewarded ad and credits coins only after the user watched it completely. */
public final class RewardedAdHelper {
    private static final String TAG = "UnityAds";

    public interface Done {
        /** Called when the ad is closed (or could not be shown). */
        void onDone(boolean rewarded);
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static Context appContext;
    private static boolean initialized;
    private static boolean sdkReady;
    private static boolean adReady;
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
        UnityAds.initialize(appContext, CoinConfig.UNITY_GAME_ID, CoinConfig.UNITY_TEST_MODE, new IUnityAdsInitializationListener() {
            @Override
            public void onInitializationComplete() {
                Log.i(TAG, "Unity Ads initialized");
                sdkReady = true;
                load();
            }

            @Override
            public void onInitializationFailed(UnityAds.UnityAdsInitializationError error, String message) {
                debug("Unity init failed: " + error + " - " + message);
                // try again later (e.g. no internet at app start)
                initialized = false;
                MAIN.postDelayed(() -> init(appContext), 60_000);
            }
        });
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
        return adReady;
    }

    public static void load() {
        if (appContext == null) return;
        if (!sdkReady) {
            init(appContext);
            return;
        }
        if (loading || adReady) return;
        loading = true;
        UnityAds.load(CoinConfig.UNITY_REWARDED_PLACEMENT_ID, new IUnityAdsLoadListener() {
            @Override
            public void onUnityAdsAdLoaded(String placementId) {
                Log.i(TAG, "Ad loaded: " + placementId);
                adReady = true;
                loading = false;
            }

            @Override
            public void onUnityAdsFailedToLoad(String placementId, UnityAds.UnityAdsLoadError error, String message) {
                debug("Unity ad not loaded: " + error + " - " + message);
                adReady = false;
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
        if (!adReady) {
            load();
            return false;
        }
        adReady = false;
        showing = true;

        UnityAds.show(activity, CoinConfig.UNITY_REWARDED_PLACEMENT_ID, new UnityAdsShowOptions(), new IUnityAdsShowListener() {
            @Override
            public void onUnityAdsShowFailure(String placementId, UnityAds.UnityAdsShowError error, String message) {
                debug("Unity ad failed to show: " + error + " - " + message);
                showing = false;
                load();
                if (done != null) done.onDone(false);
            }

            @Override
            public void onUnityAdsShowStart(String placementId) {
            }

            @Override
            public void onUnityAdsShowClick(String placementId) {
            }

            @Override
            public void onUnityAdsShowComplete(String placementId, UnityAds.UnityAdsShowCompletionState state) {
                showing = false;
                boolean completed = state == UnityAds.UnityAdsShowCompletionState.COMPLETED;
                // Coins only when the user watched the whole ad (not when it was skipped).
                if (completed) credit(appContext, reason);
                load();
                if (done != null) done.onDone(completed);
            }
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
        if (adReady) {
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
                if (adReady && !activity.isFinishing()) {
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
