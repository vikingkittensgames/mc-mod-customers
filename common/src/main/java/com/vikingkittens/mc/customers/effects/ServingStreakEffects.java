package com.vikingkittens.mc.customers.effects;

import dev.architectury.event.events.common.LifecycleEvent;
import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.effect.MobEffect;

import com.vikingkittens.mc.customers.Customers;

public final class ServingStreakEffects {
    private static final DeferredRegister<MobEffect> EFFECTS =
            DeferredRegister.create(Customers.MODID, Registries.MOB_EFFECT);
    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Customers.MODID, Registries.SOUND_EVENT);

    public static final RegistrySupplier<MobEffect> LEVEL_1 =
            EFFECTS.register("serving_streak_1", ServingStreakLevel1Effect::new);
    public static final RegistrySupplier<MobEffect> LEVEL_2 =
            EFFECTS.register("serving_streak_2", ServingStreakLevel2Effect::new);
    public static final RegistrySupplier<MobEffect> LEVEL_3 =
            EFFECTS.register("serving_streak_3", ServingStreakLevel3Effect::new);
    public static final RegistrySupplier<MobEffect> LEVEL_4 =
            EFFECTS.register("serving_streak_4", ServingStreakLevel4Effect::new);
    public static final RegistrySupplier<SoundEvent> BLING = SOUNDS.register(
            "bling",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(Customers.MODID, "bling"))
    );

    private ServingStreakEffects() {}

    public static void initialize() {
        EFFECTS.register();
        SOUNDS.register();
        LifecycleEvent.SERVER_STOPPED.register(server -> ServingStreakEffect.clearSources());
    }
}
