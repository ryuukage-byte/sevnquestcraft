package dev.sevnquestcraft.quiz;

import dev.sevnquestcraft.QuizKind;
import dev.sevnquestcraft.Rewards;
import dev.sevnquestcraft.ScrollItem;
import dev.sevnquestcraft.ScrollTier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Open quizzes, one per player, kept on the server with their answers.
 *
 * A quiz survives closing the screen: right-clicking a scroll of the same tier again reopens the
 * SAME questions, so closing and reopening cannot be used to reroll for easier ones. The scroll
 * is consumed only when answers come back, so an unfinished quiz never wastes it.
 */
public final class QuizSessions {
    private record Session(QuizKind kind, ScrollTier tier, List<QuestionBank.Graded> questions) {}

    private static final Map<UUID, Session> OPEN = new ConcurrentHashMap<>();

    private QuizSessions() {}

    public static void open(ServerPlayer player, QuizKind kind, ScrollTier tier) {
        Session s = OPEN.get(player.getUUID());
        if (s == null || s.kind() != kind || s.tier() != tier) {
            List<QuestionBank.Graded> drawn = QuestionBank.draw(tier, kind.questions(tier), player.getRandom());
            if (drawn.isEmpty()) {
                player.displayClientMessage(Component.translatable("message.sevnquestcraft.no_questions"), true);
                return;
            }
            s = new Session(kind, tier, drawn);
            OPEN.put(player.getUUID(), s);
        }
        List<Question> shown = s.questions().stream().map(QuestionBank.Graded::question).toList();
        PacketDistributor.sendToPlayer(player, new QuizPayloads.Open(kind.ordinal(), tier.ordinal(), shown));
    }

    public static void submit(ServerPlayer player, List<String> given) {
        Session s = OPEN.remove(player.getUUID());
        if (s == null) return;
        if (!consumeItem(player, s.kind(), s.tier())) {
            player.displayClientMessage(Component.translatable("message.sevnquestcraft.scroll_gone"), true);
            return;
        }
        int correct = 0;
        List<Integer> answers = new ArrayList<>();
        List<String> explanations = new ArrayList<>();
        for (int i = 0; i < s.questions().size(); i++) {
            QuestionBank.Graded g = s.questions().get(i);
            String a = i < given.size() ? given.get(i) : "";
            boolean ok = g.isWrite() ? Kana.isCorrect(a, g.expected()) : a.equals(Integer.toString(g.answer()));
            if (ok) correct++;
            answers.add(g.isWrite() ? (ok ? QuizPayloads.Result.WRITE_RIGHT : QuizPayloads.Result.WRITE_WRONG) : g.answer());
            explanations.add(g.explanation());
        }
        Rewards.Payout payout = Rewards.grant(player, s.kind(), s.tier(), correct, s.questions().size());
        PacketDistributor.sendToPlayer(player, new QuizPayloads.Result(correct, s.questions().size(),
                payout.exp(), payout.items(), answers, explanations));
    }

    public static void forget(UUID player) {
        OPEN.remove(player);
    }

    /** Takes one quiz item of this kind and tier from anywhere in the inventory (creative keeps it). */
    private static boolean consumeItem(ServerPlayer player, QuizKind kind, ScrollTier tier) {
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.getItem() instanceof ScrollItem scroll && scroll.kind() == kind && scroll.tier() == tier) {
                if (!player.hasInfiniteMaterials()) stack.shrink(1);
                return true;
            }
        }
        return false;
    }
}
