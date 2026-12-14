package dev.sevnquestcraft;

import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/**
 * Pays out a graded quiz item: vanilla XP scaled by score, plus a roll on its loot table
 * (data/sevnquestcraft/loot_table/rewards/...json) with luck from {@link QuizKind#luck}.
 *
 * Luck is the "difficulty x score" knob: in a loot table, each entry's weight becomes
 * weight + quality * luck, and a pool rolls rolls + bonus_rolls * luck times. So the table
 * picks WHAT is possible (by kind and tier), and luck shifts the odds toward the rare entries.
 * Datapacks can override these tables without recompiling.
 */
public final class Rewards {
    private Rewards() {}

    /** What one graded quiz item paid out. */
    public record Payout(int exp, int items) {}

    /** Server side only. Call after the answers have been graded on the server. */
    public static Payout grant(ServerPlayer player, QuizKind kind, ScrollTier tier, int correct, int total) {
        correct = Math.max(0, Math.min(correct, total));
        int exp = Math.round(kind.baseExp(tier) * (correct / (float) total));
        if (exp > 0) player.giveExperiencePoints(exp);

        // A wrong scroll answer pays nothing but the explanation shown in the review.
        List<ItemStack> loot = correct == 0 ? List.of()
                : roll(player, kind.lootTable(tier), kind.luck(tier, correct, total));
        give(player, loot);

        player.sendSystemMessage(Component.translatable("message.sevnquestcraft.result",
                correct, total, exp, loot.size()).withStyle(tier.color));
        return new Payout(exp, loot.size());
    }

    /** Into the inventory, or dropped at the player's feet when full. */
    static void give(ServerPlayer player, List<ItemStack> stacks) {
        for (ItemStack stack : stacks) {
            if (!player.getInventory().add(stack)) player.drop(stack, false);
        }
    }

    static List<ItemStack> roll(ServerPlayer player, String tablePath, float luck) {
        ServerLevel level = player.serverLevel();
        ResourceKey<LootTable> key = ResourceKey.create(Registries.LOOT_TABLE,
                ResourceLocation.fromNamespaceAndPath(SevnQuestCraft.MODID, tablePath));
        LootTable table = level.getServer().reloadableRegistries().getLootTable(key);
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, player)
                .withParameter(LootContextParams.ORIGIN, player.position())
                .withLuck(luck)
                .create(LootContextParamSets.GIFT);
        return table.getRandomItems(params);
    }
}
