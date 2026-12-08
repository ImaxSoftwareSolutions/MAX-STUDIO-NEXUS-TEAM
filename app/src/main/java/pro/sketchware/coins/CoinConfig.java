package pro.sketchware.coins;

public final class CoinConfig {
    private CoinConfig() {
    }

    /** Unity Ads (Unity Dashboard -> MAX LOGICS -> Android). */
    public static final String UNITY_GAME_ID = "800496051";
    public static final String UNITY_REWARDED_PLACEMENT_ID = "BP_Rewarded_Android";
    /** Set to true only while testing (shows Unity test ads, no revenue). */
    public static final boolean UNITY_TEST_MODE = false;

    /** An ad is shown every 10 minutes. */
    public static final long AD_INTERVAL_MS = 10 * 60 * 1000L;
    /** The user gets a notification this long before the ad. */
    public static final long WARNING_BEFORE_MS = 2 * 60 * 1000L;

    /** Display only. The server decides how many coins are really added (config.php -> COINS_PER_AD). */
    public static final int COINS_PER_AD = 2;

    public static final String REASON_SCHEDULED = "scheduled";
    public static final String REASON_PROJECT_CREATE = "project_create";
    public static final String REASON_PROJECT_OPEN = "project_open";
}
