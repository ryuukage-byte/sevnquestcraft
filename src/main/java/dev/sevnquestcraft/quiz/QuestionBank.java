package dev.sevnquestcraft.quiz;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.sevnquestcraft.ScrollTier;
import dev.sevnquestcraft.SevnQuestCraft;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.util.RandomSource;

/**
 * SevnQuest's questions, exported by scripts/export-bank.mjs into sevnquestcraft/bank.json.
 * Loaded once on the server. Kotoba questions are generated (meaning or reading, with wrong
 * options drawn from words of the same level); bunpou and kanji questions are used as written.
 */
public final class QuestionBank {
    private static final String RESOURCE = "/sevnquestcraft/bank.json";

    /**
     * A question with its answer: lives only on the server. A write question has no options;
     * its answer is {@code expected} (the kana reading) and {@code answer} is -1.
     */
    public record Graded(Question question, int answer, String expected, String explanation) {
        public boolean isWrite() {
            return question.options().isEmpty();
        }
    }

    private record Word(String word, String reading, String meaning) {}

    private record Ready(String kind, String prompt, String hint, List<String> options, int answer, String explanation) {}

    private static final Map<String, List<Word>> KOTOBA = new HashMap<>();
    private static final Map<String, List<Ready>> READY = new HashMap<>();
    private static boolean loaded;

    /** Which JLPT levels each scroll draws from. */
    private static final Map<ScrollTier, List<String>> LEVELS = new EnumMap<>(Map.of(
            ScrollTier.N5, List.of("N5"),
            ScrollTier.N4, List.of("N4"),
            ScrollTier.N3, List.of("N3"),
            ScrollTier.EXTREME, List.of("N2")));

    private QuestionBank() {}

    public static synchronized void load() {
        if (loaded) return;
        try (var in = QuestionBank.class.getResourceAsStream(RESOURCE)) {
            if (in == null) throw new IllegalStateException("missing " + RESOURCE);
            JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            for (var e : root.getAsJsonObject("kotoba").entrySet()) {
                List<Word> words = new ArrayList<>();
                for (JsonElement w : e.getValue().getAsJsonArray()) {
                    JsonArray a = w.getAsJsonArray();
                    words.add(new Word(a.get(0).getAsString(), a.get(1).getAsString(), a.get(2).getAsString()));
                }
                KOTOBA.put(e.getKey(), words);
            }
            for (var e : root.getAsJsonObject("questions").entrySet()) {
                List<Ready> list = new ArrayList<>();
                for (JsonElement q : e.getValue().getAsJsonArray()) {
                    JsonObject o = q.getAsJsonObject();
                    List<String> options = new ArrayList<>();
                    o.getAsJsonArray("o").forEach(x -> options.add(x.getAsString()));
                    String hint = o.has("r") && !o.get("r").isJsonNull() ? o.get("r").getAsString() : "";
                    list.add(new Ready(o.get("k").getAsString(), o.get("p").getAsString(), hint,
                            options, o.get("a").getAsInt(), o.get("e").getAsString()));
                }
                READY.put(e.getKey(), list);
            }
            loaded = true;
            SevnQuestCraft.LOGGER.info("SevnQuest bank: {} kotoba levels, {} question levels", KOTOBA.size(), READY.size());
        } catch (Exception ex) {
            SevnQuestCraft.LOGGER.error("Could not load the SevnQuest question bank", ex);
        }
    }

    /** Draws {@code count} questions of the tier's level, roughly half kotoba and half ready-made. */
    public static List<Graded> draw(ScrollTier tier, int count, RandomSource random) {
        load();
        List<Graded> out = new ArrayList<>();
        Set<String> used = new LinkedHashSet<>();
        int guard = 0;
        while (out.size() < count && guard++ < count * 20) {
            String level = LEVELS.get(tier).get(random.nextInt(LEVELS.get(tier).size()));
            Graded g = random.nextBoolean() ? kotoba(level, random) : ready(level, random);
            if (g != null && used.add(g.question().prompt())) out.add(g);
        }
        return out;
    }

    private static Graded ready(String level, RandomSource random) {
        List<Ready> list = READY.get(level);
        if (list == null || list.isEmpty()) return null;
        Ready r = list.get(random.nextInt(list.size()));
        // Shuffle the options so the answer position is not learnable.
        List<Integer> order = shuffledIndices(r.options().size(), random);
        List<String> options = new ArrayList<>();
        int answer = 0;
        for (int i = 0; i < order.size(); i++) {
            options.add(r.options().get(order.get(i)));
            if (order.get(i) == r.answer()) answer = i;
        }
        return new Graded(new Question(r.kind(), r.prompt(), r.hint(), options), answer, null, r.explanation());
    }

    private static Graded kotoba(String level, RandomSource random) {
        List<Word> words = KOTOBA.get(level);
        if (words == null || words.size() < 4) return null;
        Word target = words.get(random.nextInt(words.size()));
        String explanation = target.word() + "（" + target.reading() + "）＝ " + target.meaning();
        boolean hasKanji = !target.word().equals(target.reading());
        int variant = random.nextInt(3); // 0 meaning, 1 reading, 2 write

        if (variant == 2) {
            // Write: with kanji, show the word and ask for its reading; kana-only words show the
            // meaning instead (the word itself would give the answer away).
            Question q = hasKanji
                    ? new Question("kotoba", "「" + target.word() + "」をひらがなで書いて", target.meaning(), List.of())
                    : new Question("kotoba", "「" + target.meaning() + "」は日本語で？",
                            "Ketik romaji · " + target.reading().length() + " huruf kana", List.of());
            return new Graded(q, -1, target.reading(), explanation);
        }
        // A reading question only makes sense when the word is written with kanji.
        boolean reading = hasKanji && variant == 1;

        List<String> options = new ArrayList<>();
        options.add(reading ? target.reading() : target.meaning());
        int guard = 0;
        while (options.size() < 4 && guard++ < 50) {
            Word w = words.get(random.nextInt(words.size()));
            String o = reading ? w.reading() : w.meaning();
            if (!options.contains(o)) options.add(o);
        }
        if (options.size() < 4) return null;
        String correct = options.get(0);
        Collections.shuffle(options, new java.util.Random(random.nextLong()));

        Question q = reading
                ? new Question("kotoba", "「" + target.word() + "」の読み方は？", "Cara baca kata ini?", options)
                : new Question("kotoba", "「" + target.word() + "」の意味は？", target.reading(), options);
        return new Graded(q, options.indexOf(correct), null, explanation);
    }

    private static List<Integer> shuffledIndices(int n, RandomSource random) {
        List<Integer> idx = new ArrayList<>();
        for (int i = 0; i < n; i++) idx.add(i);
        Collections.shuffle(idx, new java.util.Random(random.nextLong()));
        return idx;
    }
}
