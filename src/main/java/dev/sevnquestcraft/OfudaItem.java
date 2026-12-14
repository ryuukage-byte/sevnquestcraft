package dev.sevnquestcraft;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** A talisman item: right-click to use it up (see {@link Ofuda} for what each one does). */
public final class OfudaItem extends Item {
    private static final int COOLDOWN = 20;

    private final Ofuda ofuda;

    public OfudaItem(Ofuda ofuda, Properties props) {
        super(props.stacksTo(16).rarity(ofuda.rarity));
        this.ofuda = ofuda;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel server && player instanceof ServerPlayer sp) {
            if (!ofuda.use(sp, server)) {
                sp.displayClientMessage(Component.translatable("message.sevnquestcraft.ofuda.no_target"), true);
                return InteractionResultHolder.fail(stack);
            }
            player.getCooldowns().addCooldown(this, COOLDOWN);
            stack.consume(1, player);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.sevnquestcraft.ofuda." + ofuda.id).withStyle(ChatFormatting.GRAY));
    }
}
