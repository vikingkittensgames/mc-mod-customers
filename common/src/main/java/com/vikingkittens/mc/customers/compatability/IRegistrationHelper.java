package com.vikingkittens.mc.customers.compatability;

import com.mojang.serialization.Codec;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;

public interface IRegistrationHelper {
    default <T> void registerDataPackRegistry(ResourceKey<Registry<T>> registryKey, Codec<T> codec) {
        registerDataPackRegistry(registryKey, codec, codec);
    }

    <T> void registerDataPackRegistry(ResourceKey<Registry<T>> registryKey, Codec<T> codec, Codec<T> networkCodec);
}
