package dev.sevnquestcraft.client;

import dev.sevnquestcraft.QuizKind;
import dev.sevnquestcraft.ScrollTier;
import dev.sevnquestcraft.quiz.Kana;
import dev.sevnquestcraft.quiz.Question;
import dev.sevnquestcraft.quiz.QuizPayloads;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The scroll's quiz: one question at a time, then (once the server has graded) a review that
 * walks through every question with the right answer and SevnQuest's explanation.
 * Closing early is safe: the server keeps the quiz, and the same scroll reopens it.
 */
public final class QuizScreen extends Screen {
    private enum Phase { ANSWERING, WAITING, REVIEW }

    private static final int WIDTH = 320;
    private static final int OPTION_H = 20;
    private static final int GREEN = 0xFF2E7D32, RED = 0xFFB3261E, PANEL = 0xC0101018;

    private final ScrollTier tier;
    private final List<Question> questions;
    /** One per answered question: the option index as text, or the romaji typed. */
    private final List<String> given = new ArrayList<>();
    private EditBox input;
    private Phase phase = Phase.ANSWERING;
    private int index;
    private QuizPayloads.Result result;

    public QuizScreen(QuizKind kind, ScrollTier tier, List<Question> questions) {
        super(Component.translatable("screen.sevnquestcraft.quiz." + kind.id, tier.jlpt));
        this.tier = tier;
        this.questions = questions;
    }

    void showResult(QuizPayloads.Result result) {
        this.result = result;
        this.phase = Phase.REVIEW;
        this.index = 0;
        rebuildWidgets();
    }

    private int left() {
        return (width - WIDTH) / 2;
    }

    /** y where the options start: below the wrapped prompt and hint. */
    private int optionsTop() {
        Question q = questions.get(index);
        int lines = font.split(Component.literal(q.prompt()), WIDTH).size();
        if (!q.hint().isEmpty()) lines += font.split(Component.literal(q.hint()), WIDTH).size();
        return Math.max(height / 2 - 30, 58 + lines * 11);
    }

    @Override
    protected void init() {
        if (questions.isEmpty()) return;
        int top = optionsTop();
        Question q = questions.get(index);
        input = null;
        if (phase == Phase.ANSWERING && q.options().isEmpty()) {
            input = addRenderableWidget(new EditBox(font, left(), top, WIDTH - 64, OPTION_H, Component.empty()));
            input.setMaxLength(40);
            input.setHint(Component.translatable("screen.sevnquestcraft.type_hint"));
            setInitialFocus(input);
            addRenderableWidget(Button.builder(Component.literal("OK"), b -> answer(input.getValue()))
                    .bounds(left() + WIDTH - 60, top, 60, OPTION_H).build());
        } else if (phase == Phase.ANSWERING) {
            for (int i = 0; i < q.options().size(); i++) {
                final int choice = i;
                String label = (char) ('A' + i) + ".  " + q.options().get(i);
                addRenderableWidget(Button.builder(Component.literal(fit(label, WIDTH - 12)), b -> answer(Integer.toString(choice)))
                        .bounds(left(), top + i * (OPTION_H + 4), WIDTH, OPTION_H).build());
            }
        } else if (phase == Phase.REVIEW) {
            int y = height - 28;
            int w = (WIDTH - 8) / 3;
            addRenderableWidget(Button.builder(Component.literal("◀"), b -> step(-1))
                    .bounds(left(), y, w, 20).build()).active = index > 0;
            addRenderableWidget(Button.builder(Component.literal("▶"), b -> step(1))
                    .bounds(left() + w + 4, y, w, 20).build()).active = index < questions.size() - 1;
            addRenderableWidget(Button.builder(Component.translatable("screen.sevnquestcraft.done"), b -> onClose())
                    .bounds(left() + 2 * (w + 4), y, w, 20).build());
        }
    }

    private void answer(String value) {
        if (value.isBlank()) return;
        given.add(value.trim());
        if (index < questions.size() - 1) {
            index++;
        } else {
            phase = Phase.WAITING;
            PacketDistributor.sendToServer(new QuizPayloads.Submit(List.copyOf(given)));
        }
        rebuildWidgets();
    }

    private void step(int delta) {
        index = Math.max(0, Math.min(questions.size() - 1, index + delta));
        rebuildWidgets();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        if (questions.isEmpty()) return;
        int x = left();
        g.fill(x - 10, 8, x + WIDTH + 10, height - 4, PANEL);

        // Header: scroll name and progress, or the score once graded.
        g.drawCenteredString(font, title.copy().withStyle(tier.color), width / 2, 14, 0xFFFFFF);
        Component status = switch (phase) {
            case ANSWERING -> Component.translatable("screen.sevnquestcraft.progress", index + 1, questions.size());
            case WAITING -> Component.translatable("screen.sevnquestcraft.grading");
            case REVIEW -> Component.translatable("screen.sevnquestcraft.score", result.correct(), result.total(),
                    result.exp(), result.items()).withStyle(ChatFormatting.GOLD);
        };
        g.drawCenteredString(font, status, width / 2, 26, 0xAAAAAA);
        if (phase == Phase.WAITING) return;

        // Question
        Question q = questions.get(index);
        g.drawString(font, Component.literal(q.kind().toUpperCase()).withStyle(ChatFormatting.DARK_AQUA), x, 42, 0xFFFFFF);
        int y = 54;
        for (FormattedCharSequence line : font.split(Component.literal(q.prompt()), WIDTH)) {
            g.drawString(font, line, x, y, 0xFFFFFF);
            y += 11;
        }
        if (!q.hint().isEmpty()) {
            for (FormattedCharSequence line : font.split(Component.literal(q.hint()), WIDTH)) {
                g.drawString(font, line, x, y, 0x9E9E9E);
                y += 11;
            }
        }

        if (input != null) {
            // Live preview of what the romaji becomes.
            String kana = Kana.toHiragana(input.getValue());
            g.drawString(font, Component.literal("→ " + kana), left(), optionsTop() + OPTION_H + 6, 0xFFE082);
        }
        if (phase == Phase.REVIEW) renderReview(g, q);
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        // Enter submits a typed answer.
        if (input != null && (key == 257 || key == 335)) {
            answer(input.getValue());
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    /** Options coloured: the right one green, the player's wrong pick red; then the explanation. */
    private void renderReview(GuiGraphics g, Question q) {
        int x = left();
        int top = optionsTop();
        int answer = result.answers().get(index);
        String mine = index < given.size() ? given.get(index) : "";
        if (q.options().isEmpty()) {
            boolean ok = answer == QuizPayloads.Result.WRITE_RIGHT;
            g.fill(x, top, x + WIDTH, top + OPTION_H, ok ? GREEN : RED);
            g.drawString(font, fit((ok ? "✔ " : "✘ ") + Kana.toHiragana(mine) + "  (" + mine + ")", WIDTH - 12),
                    x + 6, top + 6, 0xFFFFFF);
            drawExplanation(g, top + OPTION_H + 6);
            return;
        }
        int picked = -1;
        try {
            picked = Integer.parseInt(mine);
        } catch (NumberFormatException ignored) {
        }
        for (int i = 0; i < q.options().size(); i++) {
            int y = top + i * (OPTION_H + 4);
            int bg = i == answer ? GREEN : i == picked ? RED : 0x60000000;
            g.fill(x, y, x + WIDTH, y + OPTION_H, bg);
            String mark = i == answer ? "✔ " : i == picked ? "✘ " : "   ";
            g.drawString(font, fit(mark + (char) ('A' + i) + ".  " + q.options().get(i), WIDTH - 12), x + 6, y + 6, 0xFFFFFF);
        }
        drawExplanation(g, top + q.options().size() * (OPTION_H + 4) + 2);
    }

    private void drawExplanation(GuiGraphics g, int y) {
        int x = left();
        for (FormattedCharSequence line : font.split(Component.literal(result.explanations().get(index)), WIDTH)) {
            if (y > height - 40) break;
            g.drawString(font, line, x, y, 0xE0D8B0);
            y += 10;
        }
    }

    private String fit(String text, int maxWidth) {
        if (font.width(text) <= maxWidth) return text;
        return font.plainSubstrByWidth(text, maxWidth - font.width("…")) + "…";
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
