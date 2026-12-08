package com.vikingkittens.mc.customers.effects;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;

public class ServingStreakEffect extends MobEffect {
    private static final int DURATION_TICKS = 3000;
    private static final Map<UUID, Map<GlobalPos, Integer>> SOURCES = new HashMap<>();

    protected ServingStreakEffect() {
        super(MobEffectCategory.BENEFICIAL, 0xF6C75A);
    }

    public static float scoreAfter(float current, double change) {
        double score = Mth.clamp(current + change, 0.0D, 4.0D);
        return Math.round(score * 1_000_000.0D) / 1_000_000.0F;
    }

    public static int levelForScore(float score) {
        return Mth.clamp(Mth.floor(score), 0, 4);
    }

    public static boolean shouldTip(float score, float roll) {
        return roll < levelForScore(score) / 4.0F;
    }

    public static void setSource(ServerPlayer player, GlobalPos source, int level) {
        Map<GlobalPos, Integer> playerSources = SOURCES.computeIfAbsent(player.getUUID(), ignored -> new HashMap<>());
        if (level > 0) {
            playerSources.put(source, level);
        } else {
            playerSources.remove(source);
        }
        if (playerSources.isEmpty()) {
            SOURCES.remove(player.getUUID());
        }
        syncPlayer(player);
    }

    public static void removeSource(UUID playerId, @Nullable ServerPlayer player, GlobalPos source) {
        Map<GlobalPos, Integer> playerSources = SOURCES.get(playerId);
        if (playerSources != null) {
            playerSources.remove(source);
            if (playerSources.isEmpty()) {
                SOURCES.remove(playerId);
            }
        }
        if (player != null) {
            syncPlayer(player);
        }
    }

    public static void clearSources() {
        SOURCES.clear();
    }

    private static void syncPlayer(ServerPlayer player) {
        int level = SOURCES.getOrDefault(player.getUUID(), Map.of())
                .values().stream().mapToInt(Integer::intValue).max().orElse(0);
        int previousLevel = 0;
        for (int index = 1; index <= 4; index++) {
            Holder<MobEffect> effect = effectForLevel(index);
            if (player.hasEffect(effect)) {
                previousLevel = Math.max(previousLevel, index);
            }
            if (index != level) {
                player.removeEffect(effect);
            }
        }
        if (level == 0) {
            return;
        }
        Holder<MobEffect> effect = effectForLevel(level);
        MobEffectInstance current = player.getEffect(effect);
        if (current == null || current.getDuration() <= DURATION_TICKS - 20) {
            player.addEffect(new MobEffectInstance(effect, DURATION_TICKS, 0, false, false, true));
        }
        if (level > previousLevel) {
            player.playNotifySound(ServingStreakEffects.BLING.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        }
    }

    private static Holder<MobEffect> effectForLevel(int level) {
        MobEffect effect = switch (level) {
            case 1 -> ServingStreakEffects.LEVEL_1.get();
            case 2 -> ServingStreakEffects.LEVEL_2.get();
            case 3 -> ServingStreakEffects.LEVEL_3.get();
            case 4 -> ServingStreakEffects.LEVEL_4.get();
            default -> throw new IllegalArgumentException("Unknown serving streak level: " + level);
        };
        return BuiltInRegistries.MOB_EFFECT.wrapAsHolder(effect);
    }
}
