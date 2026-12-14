package dev.sevnquestcraft;

import net.minecraft.ChatFormatting;
import net.minecraft.world.item.Rarity;

/**
 * Difficulty of a quiz item, shared by the common one-question scroll (巻物) and the rare
 * many-question Hidensho (秘伝書). The tier decides which JLPT level the questions come from,
 * which loot table pays out, and how much XP a perfect score is worth.
 */
public enum ScrollTier {
    N5("n5", "N5", Rarity.COMMON, ChatFormatting.WHITE, 5, 3, 15),
    N4("n4", "N4", Rarity.UNCOMMON, ChatFormatting.YELLOW, 5, 5, 25),
    N3("n3", "N3", Rarity.RARE, ChatFormatting.AQUA, 7, 8, 45),
    EXTREME("extreme", "N2", Rarity.EPIC, ChatFormatting.LIGHT_PURPLE, 10, 15, 90);

    /** Lower-case id used in item names and loot table paths. */
    public final String id;
    /** JLPT level shown to the player. */
    public final String jlpt;
    public final Rarity rarity;
    public final ChatFormatting color;
    /** How many questions a Hidensho of this tier asks (a scroll always asks one). */
    public final int bookQuestions;
    /** Vanilla XP for a right answer on a scroll / a perfect Hidensho; scaled down by the score. */
    public final int scrollExp, bookExp;

    ScrollTier(String id, String jlpt, Rarity rarity, ChatFormatting color, int bookQuestions, int scrollExp, int bookExp) {
        this.id = id;
        this.jlpt = jlpt;
        this.rarity = rarity;
        this.color = color;
        this.bookQuestions = bookQuestions;
        this.scrollExp = scrollExp;
        this.bookExp = bookExp;
    }

    public static ScrollTier byId(String id) {
        for (ScrollTier t : values()) if (t.id.equalsIgnoreCase(id)) return t;
        return null;
    }

    /** Clamped step through the tiers: offset(N4, +1) = N3, offset(EXTREME, +1) = EXTREME. */
    public static ScrollTier byIndex(int index) {
        ScrollTier[] all = values();
        return all[Math.max(0, Math.min(index, all.length - 1))];
    }
}
