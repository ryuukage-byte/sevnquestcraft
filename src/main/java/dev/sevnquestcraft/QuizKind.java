package dev.sevnquestcraft;

/**
 * The two kinds of quiz item.
 *
 * SCROLL (巻物): one question, found everywhere, small reward. Quick to answer while playing.
 * HIDENSHO (秘伝書): several questions, rare, big reward that grows with the score.
 */
public enum QuizKind {
    SCROLL("scroll"),
    HIDENSHO("hidensho");

    public final String id;

    QuizKind(String id) {
        this.id = id;
    }

    public static QuizKind byId(String id) {
        for (QuizKind k : values()) if (k.id.equalsIgnoreCase(id)) return k;
        return null;
    }

    public String itemName(ScrollTier tier) {
        return id + "_" + tier.id;
    }

    public int questions(ScrollTier tier) {
        return this == SCROLL ? 1 : tier.bookQuestions;
    }

    public int baseExp(ScrollTier tier) {
        return this == SCROLL ? tier.scrollExp : tier.bookExp;
    }

    /** data/sevnquestcraft/loot_table/&lt;this&gt;.json */
    public String lootTable(ScrollTier tier) {
        return this == SCROLL ? "rewards/" + tier.id : "rewards/hidensho_" + tier.id;
    }

    /**
     * Loot-table luck for a score: each entry's weight becomes weight + quality * luck, and a pool
     * rolls rolls + bonus_rolls * luck times.
     */
    public float luck(ScrollTier tier, int correct, int total) {
        float ratio = total <= 0 ? 0f : correct / (float) total;
        if (this == SCROLL) {
            // Scrolls are common, so luck stays small: a nudge toward the better entries.
            // N5 2.0, N4 2.5, N3 3.0, N2 3.5 for a right answer.
            return ratio * 2f + tier.ordinal() * 0.5f;
        }
        // Hidensho: 0% -> -1, 50% -> 1, 100% -> 3, plus the tier, plus a jackpot for a perfect score.
        // Below 25% luck is negative and the pool (bonus_rolls 0.5) rolls 1 + floor(0.5 * luck) = 0
        // times: no loot for scoring under what random guessing on 4 choices would get.
        float luck = ratio * 4f - 1f + tier.ordinal() * 0.5f;
        if (correct == total) luck += 2f;
        return luck;
    }
}
