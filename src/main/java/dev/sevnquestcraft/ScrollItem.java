package dev.sevnquestcraft;

import dev.sevnquestcraft.quiz.QuizSessions;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * A quiz item: the common 巻物 scroll (one question) or the rare 秘伝書 Hidensho (several).
 * Right-click to answer; EXP and loot scale with tier and score.
 */
public final class ScrollItem extends Item {
    private final QuizKind kind;
    private final ScrollTier tier;

    public ScrollItem(QuizKind kind, ScrollTier tier, Properties props) {
        super(props.rarity(tier.rarity).stacksTo(kind == QuizKind.SCROLL ? 64 : 16));
        this.kind = kind;
        this.tier = tier;
    }

    public QuizKind kind() {
        return kind;
    }

    public ScrollTier tier() {
        return tier;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) {
            // The item is only consumed once the server has graded the answers.
            QuizSessions.open(sp, kind, tier);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    /** The Hidensho shimmers like an enchanted item, so it stands out in a chest. */
    @Override
    public boolean isFoil(ItemStack stack) {
        return kind == QuizKind.HIDENSHO;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.sevnquestcraft.scroll.level", tier.jlpt).withStyle(tier.color));
        lines.add(Component.translatable("tooltip.sevnquestcraft.scroll.questions", kind.questions(tier))
                .withStyle(ChatFormatting.GRAY));
    }
}
