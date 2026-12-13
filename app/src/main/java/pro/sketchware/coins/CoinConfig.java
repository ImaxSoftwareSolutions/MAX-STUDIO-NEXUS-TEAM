package pro.sketchware.coins;

public final class CoinConfig {
    private CoinConfig() {
    }

    /** Unity Ads (Unity Dashboard -> MAX LOGICS -> Android). */
    public static final String UNITY_GAME_ID = "800496051";
    public static final String UNITY_REWARDED_PLACEMENT_ID = "BP_Rewarded_Android";
    /**
     * true = Unity test ads (always available, but NO earnings). Use it to check that ads show up,
     * then set it to false for real ads.
     */
    public static final boolean UNITY_TEST_MODE = true;
    /** Shows a short toast when an ad fails to initialize / load / show, so the reason is visible. */
    public static final boolean DEBUG_MESSAGES = true;

    /** An ad is shown every 30 minutes. */
    public static final long AD_INTERVAL_MS = 30 * 60 * 1000L;
    /** The user gets a notification this long before the ad. */
    public static final long WARNING_BEFORE_MS = 2 * 60 * 1000L;

    /** Display only. The server decides how many coins are really added (config.php -> COINS_PER_AD). */
    public static final int COINS_PER_AD = 2;

    public static final String REASON_SCHEDULED = "scheduled";
    public static final String REASON_PROJECT_CREATE = "project_create";
    public static final String REASON_PROJECT_OPEN = "project_open";
    public static final String REASON_PROJECT_BACK = "project_back";
}
