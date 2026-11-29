package mt.common;

public record UserSlide(String text, float rarity) {
    public static final float DEFAULT_RARITY = 1.0f;
    public static final float MIN_RARITY = 0.01f;
    public static final float MAX_RARITY = 1.0f;

    public static UserSlide of(String text) {
        return new UserSlide(text, DEFAULT_RARITY);
    }

    public static float clampRarity(float rarity) {
        if (!Float.isFinite(rarity) || rarity <= 0.0f) return DEFAULT_RARITY;
        return Math.max(MIN_RARITY, Math.min(MAX_RARITY, rarity));
    }
}
