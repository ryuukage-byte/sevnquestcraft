package dev.sevnquestcraft.client;

import dev.sevnquestcraft.QuizKind;
import dev.sevnquestcraft.ScrollTier;
import dev.sevnquestcraft.quiz.QuizPayloads;
import net.minecraft.client.Minecraft;

/** Client-side entry points for the quiz payloads. Only ever loaded on the client. */
public final class ClientQuiz {
    private ClientQuiz() {}

    public static void open(QuizPayloads.Open payload) {
        QuizKind[] kinds = QuizKind.values();
        QuizKind kind = kinds[Math.max(0, Math.min(payload.kind(), kinds.length - 1))];
        Minecraft.getInstance().setScreen(new QuizScreen(kind, ScrollTier.byIndex(payload.tier()), payload.questions()));
    }

    public static void result(QuizPayloads.Result payload) {
        if (Minecraft.getInstance().screen instanceof QuizScreen screen) screen.showResult(payload);
    }
}
