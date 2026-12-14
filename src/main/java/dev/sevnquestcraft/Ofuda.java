package dev.sevnquestcraft;

import java.util.Comparator;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.common.Tags;

/**
 * お札 Ofuda: single-use talismans paid out by quiz rewards. Each one does its thing when
 * right-clicked; {@link #use} returns false when there was nothing to do (no monster in range),
 * so the talisman is not wasted.
 */
public enum Ofuda {
    /** 破魔 Hama: purifying blast that kills ordinary monsters around you. */
    HAMA("hama", Rarity.RARE) {
        @Override
        boolean use(ServerPlayer player, ServerLevel level) {
            List<LivingEntity> targets = monsters(player, level, 10);
            if (targets.isEmpty()) return false;
            DamageSource src = level.damageSources().indirectMagic(player, player);
            for (LivingEntity mob : targets) {
                mob.hurt(src, isBoss(mob) ? 15f : 60f);
                level.sendParticles(ParticleTypes.END_ROD, mob.getX(), mob.getY(0.5), mob.getZ(), 12, 0.3, 0.5, 0.3, 0.05);
            }
            level.sendParticles(ParticleTypes.FLASH, player.getX(), player.getY(1), player.getZ(), 1, 0, 0, 0, 0);
            sound(player, level, SoundEvents.BEACON_DEACTIVATE, 1.4f);
            return true;
        }
    },
    /** 雷 Kaminari: lightning on the nearest monsters. The bolts are visual only: no fires. */
    KAMINARI("kaminari", Rarity.EPIC) {
        @Override
        boolean use(ServerPlayer player, ServerLevel level) {
            List<LivingEntity> targets = monsters(player, level, 16).stream()
                    .sorted(Comparator.comparingDouble(player::distanceToSqr)).limit(6).toList();
            if (targets.isEmpty()) return false;
            DamageSource src = new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                    .getHolderOrThrow(DamageTypes.LIGHTNING_BOLT), player);
            for (LivingEntity mob : targets) {
                LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
                if (bolt != null) {
                    bolt.moveTo(mob.position());
                    bolt.setVisualOnly(true);
                    level.addFreshEntity(bolt);
                }
                mob.hurt(src, isBoss(mob) ? 20f : 40f);
            }
            return true;
        }
    },
    /** 力 Chikara: hit and dig harder. */
    CHIKARA("chikara", Rarity.UNCOMMON) {
        @Override
        boolean use(ServerPlayer player, ServerLevel level) {
            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, MINUTES_3, 1));
            player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, MINUTES_3, 1));
            sound(player, level, SoundEvents.ANVIL_LAND, 0.6f);
            return true;
        }
    },
    /** 守 Mamori: take less damage, ignore fire, extra hearts. */
    MAMORI("mamori", Rarity.UNCOMMON) {
        @Override
        boolean use(ServerPlayer player, ServerLevel level) {
            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, MINUTES_3, 1));
            player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, MINUTES_3, 0));
            player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, MINUTES_3, 1));
            sound(player, level, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1f);
            return true;
        }
    },
    /** 癒 Iyashi: full heal, food, and bad effects cleared. */
    IYASHI("iyashi", Rarity.COMMON) {
        @Override
        boolean use(ServerPlayer player, ServerLevel level) {
            player.setHealth(player.getMaxHealth());
            player.getFoodData().eat(8, 0.8f);
            player.getActiveEffects().stream()
                    .filter(e -> e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL)
                    .map(MobEffectInstance::getEffect).toList()
                    .forEach(player::removeEffect);
            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1));
            level.sendParticles(ParticleTypes.HEART, player.getX(), player.getY(1.2), player.getZ(), 6, 0.4, 0.3, 0.4, 0);
            sound(player, level, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2f);
            return true;
        }
    },
    /** 風 Kaze: run fast, jump high, fall softly. */
    KAZE("kaze", Rarity.UNCOMMON) {
        @Override
        boolean use(ServerPlayer player, ServerLevel level) {
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, MINUTES_3, 1));
            player.addEffect(new MobEffectInstance(MobEffects.JUMP, MINUTES_3, 1));
            player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, MINUTES_3, 0));
            level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY(), player.getZ(), 15, 0.5, 0.1, 0.5, 0.05);
            sound(player, level, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1f);
            return true;
        }
    };

    private static final int MINUTES_3 = 20 * 60 * 3;

    public final String id;
    public final Rarity rarity;

    Ofuda(String id, Rarity rarity) {
        this.id = id;
        this.rarity = rarity;
    }

    /** Does the talisman's work on the server; false if there was nothing to do. */
    abstract boolean use(ServerPlayer player, ServerLevel level);

    /** Living hostile monsters within {@code radius} blocks. Tamed and neutral mobs are left alone. */
    private static List<LivingEntity> monsters(ServerPlayer player, ServerLevel level, double radius) {
        return level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius),
                e -> e instanceof Enemy && e.isAlive() && e.distanceToSqr(player) <= radius * radius);
    }

    /** Bosses (wither, dragon, modded bosses tagged c:bosses) only take a chunk of damage. */
    private static boolean isBoss(LivingEntity mob) {
        return mob.getType().is(Tags.EntityTypes.BOSSES);
    }

    private static void sound(ServerPlayer player, ServerLevel level, net.minecraft.sounds.SoundEvent sound, float pitch) {
        level.playSound(null, player.blockPosition(), sound, SoundSource.PLAYERS, 1f, pitch);
    }
}
