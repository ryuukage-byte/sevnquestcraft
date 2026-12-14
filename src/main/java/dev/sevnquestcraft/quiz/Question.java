package dev.sevnquestcraft.quiz;

import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * One multiple-choice question as the CLIENT sees it: no answer inside. The server keeps the
 * answer in {@link QuizSessions} and only reveals it after grading.
 *
 * @param kind   label shown above the prompt (kotoba / bunpou / kanji)
 * @param prompt the question itself
 * @param hint   small grey line under the prompt (reading, ruby), or empty
 */
public record Question(String kind, String prompt, String hint, List<String> options) {
    public static final StreamCodec<RegistryFriendlyByteBuf, Question> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, Question::kind,
            ByteBufCodecs.STRING_UTF8, Question::prompt,
            ByteBufCodecs.STRING_UTF8, Question::hint,
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(4)), Question::options,
            Question::new);
}
