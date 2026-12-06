package com.vikingkittens.mc.customers.common.mixin;

import java.io.IOException;
import java.io.Reader;
import java.util.Optional;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.serialization.Decoder;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.WritableRegistry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.packs.resources.Resource;

import com.vikingkittens.mc.customers.common.ConditionUtils;
import com.vikingkittens.mc.customers.common.SpawnerPresets;

@Mixin(RegistryDataLoader.class)
abstract class SpawnerPresetResourceMixin {
    @ModifyVariable(method = "loadElementFromResource", at = @At("HEAD"), argsOnly = true)
    private static RegistrationInfo customers$syncResolvedPreset(
            RegistrationInfo registration, WritableRegistry<?> registry
    ) {
        if (!SpawnerPresets.isPresetRegistry(registry.key()) || registration.knownPackInfo().isEmpty()) {
            return registration;
        }
        return new RegistrationInfo(Optional.empty(), registration.lifecycle());
    }

    @Inject(method = "loadElementFromResource", at = @At("HEAD"), cancellable = true)
    private static <T> void customers$skipDisabledPreset(
            WritableRegistry<T> registry, Decoder<T> decoder, RegistryOps<JsonElement> ops,
            ResourceKey<T> key, Resource resource, RegistrationInfo registration, CallbackInfo callback
    ) throws IOException {
        if (!SpawnerPresets.isPresetRegistry(registry.key())) return;
        try (Reader reader = resource.openAsReader()) {
            JsonElement json = JsonParser.parseReader(reader);
            if (!(json instanceof JsonObject object) || !object.has("conditions")) return;
            JsonObject input = new JsonObject();
            input.add("conditions", object.get("conditions"));
            CompoundTag conditions = CompoundTag.CODEC.parse(JsonOps.INSTANCE, input).getOrThrow();
            if (!ConditionUtils.matches(conditions)) callback.cancel();
        }
    }
}
