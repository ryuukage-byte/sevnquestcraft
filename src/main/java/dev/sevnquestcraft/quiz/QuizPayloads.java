package dev.sevnquestcraft.quiz;

import dev.sevnquestcraft.SevnQuestCraft;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** The three messages of one quiz: open (S→C), submit (C→S), result (S→C). */
public final class QuizPayloads {
    private QuizPayloads() {}

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> typeOf(String path) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(SevnQuestCraft.MODID, path));
    }

    /** Server → client: open the quiz screen with these questions (answers stay on the server). */
    public record Open(int kind, int tier, List<Question> questions) implements CustomPacketPayload {
        public static final Type<Open> TYPE = typeOf("quiz_open");
        public static final StreamCodec<RegistryFriendlyByteBuf, Open> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Open::kind,
                ByteBufCodecs.VAR_INT, Open::tier,
                Question.STREAM_CODEC.apply(ByteBufCodecs.list(32)), Open::questions,
                Open::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * Client → server: one answer per question, in order: the option index as text for a choice
     * question ("2"), what the player typed for a write question ("gakkou").
     */
    public record Submit(List<String> answers) implements CustomPacketPayload {
        public static final Type<Submit> TYPE = typeOf("quiz_submit");
        public static final StreamCodec<RegistryFriendlyByteBuf, Submit> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(64).apply(ByteBufCodecs.list(32)), Submit::answers,
                Submit::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * Server → client: the grade, what it paid, and for review the right option per question
     * with the explanations. A write question has no option, so its entry says how it went
     * instead: {@link #WRITE_RIGHT} or {@link #WRITE_WRONG}. (composite() takes at most 6 fields.)
     */
    public record Result(int correct, int total, int exp, int items, List<Integer> answers, List<String> explanations)
            implements CustomPacketPayload {
        public static final int WRITE_WRONG = -1, WRITE_RIGHT = -2;
        public static final Type<Result> TYPE = typeOf("quiz_result");
        public static final StreamCodec<RegistryFriendlyByteBuf, Result> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Result::correct,
                ByteBufCodecs.VAR_INT, Result::total,
                ByteBufCodecs.VAR_INT, Result::exp,
                ByteBufCodecs.VAR_INT, Result::items,
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(32)), Result::answers,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(32)), Result::explanations,
                Result::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
