package com.vikingkittens.mc.customers.customer.pets;

import java.util.List;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import com.vikingkittens.mc.customers.Customers;

public record CustomerAddonPetsDataPayload(int containerId, int level, List<PetRow> pets)
        implements CustomPacketPayload {
    public static final Type<CustomerAddonPetsDataPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Customers.MODID, "customer_addon_pets")
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, CustomerAddonPetsDataPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, CustomerAddonPetsDataPayload::containerId,
                    ByteBufCodecs.VAR_INT, CustomerAddonPetsDataPayload::level,
                    PetRow.STREAM_CODEC.apply(ByteBufCodecs.list()), CustomerAddonPetsDataPayload::pets,
                    CustomerAddonPetsDataPayload::new
            );

    public CustomerAddonPetsDataPayload {
        pets = List.copyOf(pets);
    }

    @Override
    public Type<CustomerAddonPetsDataPayload> type() {
        return TYPE;
    }

    public record PetRow(Component name, boolean enabled, ItemStack food, ItemStack automaticPrice) {
        private static final StreamCodec<RegistryFriendlyByteBuf, PetRow> STREAM_CODEC = StreamCodec.composite(
                ComponentSerialization.STREAM_CODEC, PetRow::name,
                ByteBufCodecs.BOOL, PetRow::enabled,
                ItemStack.OPTIONAL_STREAM_CODEC, PetRow::food,
                ItemStack.OPTIONAL_STREAM_CODEC, PetRow::automaticPrice,
                PetRow::new
        );
    }
}
