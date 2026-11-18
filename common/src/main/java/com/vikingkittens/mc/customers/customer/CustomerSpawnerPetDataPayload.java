package com.vikingkittens.mc.customers.customer;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import com.vikingkittens.mc.customers.Customers;
import com.vikingkittens.mc.customers.customer.pets.CustomerPet;

public record CustomerSpawnerPetDataPayload(int containerId, List<Entry> entries)
        implements CustomPacketPayload {
    public static final Type<CustomerSpawnerPetDataPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Customers.MODID, "customer_spawner_pets")
    );
    public static final StreamCodec<RegistryFriendlyByteBuf, CustomerSpawnerPetDataPayload> STREAM_CODEC =
            StreamCodec.of(CustomerSpawnerPetDataPayload::write, CustomerSpawnerPetDataPayload::read);

    private static void write(RegistryFriendlyByteBuf buffer, CustomerSpawnerPetDataPayload payload) {
        buffer.writeVarInt(payload.containerId());
        buffer.writeVarInt(payload.entries().size());
        for (Entry entry : payload.entries()) {
            CustomerPet.PetType type = entry.type();
            buffer.writeUtf(type.entityId());
            ComponentSerialization.STREAM_CODEC.encode(buffer, type.name());
            buffer.writeVarInt(type.foods().size());
            for (ItemStack food : type.foods()) {
                ItemStack.STREAM_CODEC.encode(buffer, food);
            }
            buffer.writeBoolean(entry.enabled());
            ItemStack.STREAM_CODEC.encode(buffer, entry.selectedFood());
        }
    }

    private static CustomerSpawnerPetDataPayload read(RegistryFriendlyByteBuf buffer) {
        int containerId = buffer.readVarInt();
        int count = buffer.readVarInt();
        List<Entry> entries = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            String entityId = buffer.readUtf();
            var name = ComponentSerialization.STREAM_CODEC.decode(buffer);
            int foodCount = buffer.readVarInt();
            List<ItemStack> foods = new ArrayList<>(foodCount);
            for (int foodIndex = 0; foodIndex < foodCount; foodIndex++) {
                foods.add(ItemStack.STREAM_CODEC.decode(buffer));
            }
            boolean enabled = buffer.readBoolean();
            ItemStack selectedFood = ItemStack.STREAM_CODEC.decode(buffer);
            entries.add(new Entry(new CustomerPet.PetType(entityId, name, foods), enabled, selectedFood));
        }
        return new CustomerSpawnerPetDataPayload(containerId, List.copyOf(entries));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public record Entry(CustomerPet.PetType type, boolean enabled, ItemStack selectedFood) {}
}
