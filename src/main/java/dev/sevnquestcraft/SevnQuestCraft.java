package dev.sevnquestcraft;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.logging.LogUtils;
import dev.sevnquestcraft.quiz.QuestionBank;
import dev.sevnquestcraft.quiz.QuizPayloads;
import dev.sevnquestcraft.quiz.QuizSessions;
import com.mojang.serialization.MapCodec;
import java.util.EnumMap;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import java.util.Map;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

/**
 * SevnQuest Craft: companion to Nihongo Craft. Adds quiz scrolls whose questions come from
 * SevnQuest's data, and pays out EXP and loot by tier and score.
 *
 * Kept separate from Nihongo Craft on purpose: that mod adds no items, so vanilla and Bedrock
 * (Geyser) players can still join a server running it. Items force every client to install
 * the mod, so they live here.
 */
@Mod(SevnQuestCraft.MODID)
public final class SevnQuestCraft {
    public static final String MODID = "sevnquestcraft";
    public static final Logger LOGGER = LogUtils.getLogger();

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    private static final Map<QuizKind, Map<ScrollTier, DeferredItem<ScrollItem>>> QUIZ_ITEMS = new EnumMap<>(QuizKind.class);

    static {
        for (QuizKind kind : QuizKind.values()) {
            Map<ScrollTier, DeferredItem<ScrollItem>> byTier = new EnumMap<>(ScrollTier.class);
            for (ScrollTier tier : ScrollTier.values()) {
                byTier.put(tier, ITEMS.registerItem(kind.itemName(tier),
                        props -> new ScrollItem(kind, tier, props), new Item.Properties()));
            }
            QUIZ_ITEMS.put(kind, byTier);
        }
    }

    /** お札 talismans, paid out by the reward loot tables. */
    private static final Map<Ofuda, DeferredItem<OfudaItem>> OFUDA = new EnumMap<>(Ofuda.class);

    static {
        for (Ofuda o : Ofuda.values()) {
            OFUDA.put(o, ITEMS.registerItem("ofuda_" + o.id, props -> new OfudaItem(o, props), new Item.Properties()));
        }
    }

    public static final DeferredItem<FukubukuroItem> FUKUBUKURO =
            ITEMS.registerItem("fukubukuro", FukubukuroItem::new, new Item.Properties());

    public static ScrollItem item(QuizKind kind, ScrollTier tier) {
        return QUIZ_ITEMS.get(kind).get(tier).get();
    }

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.sevnquestcraft"))
                    .icon(() -> item(QuizKind.SCROLL, ScrollTier.N5).getDefaultInstance())
                    .displayItems((params, out) -> {
                        QUIZ_ITEMS.values().forEach(m -> m.values().forEach(i -> out.accept(i.get())));
                        OFUDA.values().forEach(i -> out.accept(i.get()));
                        out.accept(FUKUBUKURO.get());
                    })
                    .build());

    private static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, MODID);

    static {
        LOOT_MODIFIERS.register("add_scroll", () -> AddScrollModifier.CODEC);
    }

    public SevnQuestCraft(IEventBus modBus, ModContainer container) {
        ITEMS.register(modBus);
        TABS.register(modBus);
        LOOT_MODIFIERS.register(modBus);
        modBus.addListener(SevnQuestCraft::registerPayloads);
        NeoForge.EVENT_BUS.addListener(SevnQuestCraft::registerCommands);
        NeoForge.EVENT_BUS.addListener((ServerStartingEvent e) -> QuestionBank.load());
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> QuizSessions.forget(e.getEntity().getUUID()));
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        // Client handlers are called through a lambda so a dedicated server never loads client classes.
        registrar.playToClient(QuizPayloads.Open.TYPE, QuizPayloads.Open.STREAM_CODEC,
                (p, ctx) -> dev.sevnquestcraft.client.ClientQuiz.open(p));
        registrar.playToClient(QuizPayloads.Result.TYPE, QuizPayloads.Result.STREAM_CODEC,
                (p, ctx) -> dev.sevnquestcraft.client.ClientQuiz.result(p));
        registrar.playToServer(QuizPayloads.Submit.TYPE, QuizPayloads.Submit.STREAM_CODEC,
                (p, ctx) -> QuizSessions.submit((ServerPlayer) ctx.player(), p.answers()));
    }

    /**
     * OP-only test commands. kind: scroll | hidensho, tier: n5 | n4 | n3 | extreme.
     *   /sevnquest open <kind> <tier>                   same as right-clicking the item (still needs one to grade)
     *   /sevnquest test <kind> <tier> <correct> <total>  pays out a fake result, to tune loot tables
     */
    private static void registerCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("sevnquest")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("open")
                        .then(Commands.argument("kind", StringArgumentType.word())
                                .then(Commands.argument("tier", StringArgumentType.word())
                                        .executes(ctx -> {
                                            QuizKind kind = QuizKind.byId(StringArgumentType.getString(ctx, "kind"));
                                            ScrollTier tier = ScrollTier.byId(StringArgumentType.getString(ctx, "tier"));
                                            if (kind == null || tier == null) return usage(ctx.getSource());
                                            QuizSessions.open(ctx.getSource().getPlayerOrException(), kind, tier);
                                            return 1;
                                        }))))
                .then(Commands.literal("test")
                        .then(Commands.argument("kind", StringArgumentType.word())
                                .then(Commands.argument("tier", StringArgumentType.word())
                                        .then(Commands.argument("correct", IntegerArgumentType.integer(0))
                                                .then(Commands.argument("total", IntegerArgumentType.integer(1))
                                                        .executes(ctx -> {
                                                            QuizKind kind = QuizKind.byId(StringArgumentType.getString(ctx, "kind"));
                                                            ScrollTier tier = ScrollTier.byId(StringArgumentType.getString(ctx, "tier"));
                                                            if (kind == null || tier == null) return usage(ctx.getSource());
                                                            Rewards.grant(ctx.getSource().getPlayerOrException(), kind, tier,
                                                                    IntegerArgumentType.getInteger(ctx, "correct"),
                                                                    IntegerArgumentType.getInteger(ctx, "total"));
                                                            return 1;
                                                        })))))));
    }

    private static int usage(net.minecraft.commands.CommandSourceStack src) {
        src.sendFailure(Component.literal("kind: scroll, hidensho · tier: n5, n4, n3, extreme"));
        return 0;
    }
}
