package dev.sevnquestcraft;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;

/**
 * Scatters quiz items across the world by adding them to other loot. Common one-question
 * scrolls come from hostile mobs killed by a player, chests (vanilla AND modded: any loot table
 * under chests/), decorated pots and archaeology, and fishing. The rare many-question Hidensho
 * comes mostly from strong mobs and rich chests. Chances live in
 * data/sevnquestcraft/loot_modifiers/add_scroll.json, so a datapack can tune them.
 *
 * The tier follows the danger: a tougher mob, a deeper dimension or a richer structure gives a
 * harder item, with a 25% chance of one tier higher.
 */
public final class AddScrollModifier extends LootModifier {
    /** Chances for the rare Hidensho, kept in their own "hidensho" object in the JSON. */
    public record BookChances(float mob, float strongMob, float chest, float richChest) {
        static final BookChances DEFAULT = new BookChances(0.01f, 0.25f, 0.04f, 0.2f);
        static final Codec<BookChances> CODEC = RecordCodecBuilder.create(inst -> inst.group(
                Codec.FLOAT.optionalFieldOf("mob_chance", DEFAULT.mob).forGetter(BookChances::mob),
                Codec.FLOAT.optionalFieldOf("strong_mob_chance", DEFAULT.strongMob).forGetter(BookChances::strongMob),
                Codec.FLOAT.optionalFieldOf("chest_chance", DEFAULT.chest).forGetter(BookChances::chest),
                Codec.FLOAT.optionalFieldOf("rich_chest_chance", DEFAULT.richChest).forGetter(BookChances::richChest)
        ).apply(inst, BookChances::new));
    }

    public static final MapCodec<AddScrollModifier> CODEC = RecordCodecBuilder.mapCodec(inst -> codecStart(inst).and(inst.group(
            Codec.FLOAT.optionalFieldOf("mob_chance", 0.2f).forGetter(m -> m.mobChance),
            Codec.FLOAT.optionalFieldOf("chest_chance", 0.6f).forGetter(m -> m.chestChance),
            Codec.FLOAT.optionalFieldOf("pot_chance", 0.5f).forGetter(m -> m.potChance),
            Codec.FLOAT.optionalFieldOf("fishing_chance", 0.05f).forGetter(m -> m.fishingChance),
            BookChances.CODEC.optionalFieldOf("hidensho", BookChances.DEFAULT).forGetter(m -> m.book)
    )).apply(inst, AddScrollModifier::new));

    /** Mobs with at least this much max health count as strong (elder guardian, warden, wither...). */
    private static final float STRONG_HP = 80f;

    private final float mobChance, chestChance, potChance, fishingChance;
    private final BookChances book;

    public AddScrollModifier(LootItemCondition[] conditions, float mobChance, float chestChance, float potChance,
                             float fishingChance, BookChances book) {
        super(conditions);
        this.mobChance = mobChance;
        this.chestChance = chestChance;
        this.potChance = potChance;
        this.fishingChance = fishingChance;
        this.book = book;
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        String path = context.getQueriedLootTableId().getPath();
        RandomSource random = context.getRandom();
        int depth = dimensionDepth(context.getLevel());

        if (path.startsWith("entities/")) {
            Entity entity = context.getParamOrNull(LootContextParams.THIS_ENTITY);
            if (entity instanceof Enemy && entity instanceof LivingEntity living
                    && context.hasParam(LootContextParams.LAST_DAMAGE_PLAYER)) {
                float hp = living.getMaxHealth();
                int base = hp <= 20 ? 0 : hp <= 40 ? 1 : hp <= 100 ? 2 : 3;
                if (random.nextFloat() < mobChance) loot.add(item(QuizKind.SCROLL, base + depth, random, 1));
                float bookChance = hp >= STRONG_HP ? book.strongMob() : book.mob();
                if (random.nextFloat() < bookChance) loot.add(item(QuizKind.HIDENSHO, base + depth, random, 1));
            }
        } else if (path.startsWith("chests/")) {
            int tier = chestTier(path) + depth;
            if (random.nextFloat() < chestChance) loot.add(item(QuizKind.SCROLL, tier, random, 1 + random.nextInt(3)));
            float bookChance = chestTier(path) >= 2 ? book.richChest() : book.chest();
            if (random.nextFloat() < bookChance) loot.add(item(QuizKind.HIDENSHO, tier, random, 1));
        } else if (path.startsWith("pots/") || path.startsWith("archaeology/")) {
            if (random.nextFloat() < potChance) loot.add(item(QuizKind.SCROLL, random.nextInt(2) + depth, random, 1));
        } else if (path.startsWith("gameplay/fishing")) {
            if (random.nextFloat() < fishingChance) loot.add(item(QuizKind.SCROLL, 0, random, 1));
        }
        return loot;
    }

    /** 0 = N5 ... 3 = N2, from how dangerous the structure is. Works on modded paths by keyword. */
    private static int chestTier(String path) {
        if (has(path, "end_city", "ancient_city", "bastion")) return 3;
        if (has(path, "stronghold", "woodland_mansion", "nether", "trial_chambers", "buried_treasure")) return 2;
        if (has(path, "village", "spawn_bonus")) return 0;
        return 1;
    }

    private static boolean has(String path, String... keys) {
        for (String k : keys) if (path.contains(k)) return true;
        return false;
    }

    private static int dimensionDepth(Level level) {
        if (level.dimension() == Level.NETHER) return 1;
        if (level.dimension() == Level.END) return 2;
        return 0;
    }

    private static ItemStack item(QuizKind kind, int tier, RandomSource random, int count) {
        if (random.nextFloat() < 0.25f) tier++;
        return new ItemStack(SevnQuestCraft.item(kind, ScrollTier.byIndex(tier)), count);
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
