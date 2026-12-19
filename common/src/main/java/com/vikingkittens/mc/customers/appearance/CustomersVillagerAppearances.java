package com.vikingkittens.mc.customers.appearance;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.IntUnaryOperator;
import java.util.stream.Stream;

import dev.architectury.registry.registries.RegistrySupplier;
import org.jetbrains.annotations.Nullable;

import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import com.vikingkittens.mc.customers.Customers;
import com.vikingkittens.mc.customers.customer.CustomerVillagerEntity;

public final class CustomersVillagerAppearances {
    public static final ResourceLocation DEFAULT =
            ResourceLocation.fromNamespaceAndPath(Customers.MODID, "default");
    public static final List<ResourceLocation> INITIAL_ENABLED =
            List.of(DEFAULT);

    private static final List<CustomersVillagerAppearanceProvider> PROVIDERS =
            new ArrayList<>();

    public static RegistrySupplier<DefaultCustomersVillagerAppearance> DEFAULT_APPEARANCE;

    private CustomersVillagerAppearances() {}

    public static void initialize() {
        DEFAULT_APPEARANCE = CustomersVillagerAppearanceRegistries.appearances().register(
                DEFAULT,
                DefaultCustomersVillagerAppearance::new
        );
    }

    public static void registerProvider(
            CustomersVillagerAppearanceProvider provider
    ) {
        if (!PROVIDERS.contains(provider)) {
            PROVIDERS.add(provider);
        }
    }

    public static ResourceLocation select(
            List<ResourceLocation> enabledAppearanceIds,
            CustomersVillager villager,
            IntUnaryOperator randomIndex
    ) {
        ResourceLocation selectedId =
                CustomersVillagerAppearanceSelector.selectApplicableId(
                        enabledAppearanceIds,
                        appearanceId -> get(
                                appearanceId,
                                villager.getCustomersRegistryAccess()
                        ),
                        villager,
                        randomIndex
                );
        return selectedId == null ? DEFAULT : selectedId;
    }

    public static ResourceLocation selectAndApply(
            List<ResourceLocation> enabledAppearanceIds,
            CustomersVillager villager,
            IntUnaryOperator randomIndex
    ) {
        ResourceLocation selectedId = select(enabledAppearanceIds, villager, randomIndex);
        applySelected(selectedId, get(selectedId, villager.getCustomersRegistryAccess()), villager);
        return selectedId;
    }

    static void applySelected(
            ResourceLocation selectedId,
            @Nullable CustomersVillagerAppearance appearance,
            CustomersVillager villager
    ) {
        villager.setAppearanceId(selectedId);
        villager.setAdditionalProperties(
                appearance == null ? Map.of() : Map.copyOf(appearance.getAdditionalProperties(villager))
        );
        if (appearance != null) {
            Component villagerName = appearance.getVillagerName(villager);
            if (villagerName != null) {
                villager.setVillagerName(villagerName);
            }
        }
        if (villager instanceof CustomerVillagerEntity customer) {
            configureBuyingCollision(customer, appearance);
        }
    }

    public static void configureBuyingCollision(CustomerVillagerEntity customer) {
        ResourceLocation id = customer.getAppearanceId();
        CustomersVillagerAppearance appearance =
                id == null ? null : get(id, customer.getCustomersRegistryAccess());
        configureBuyingCollision(customer, appearance);
    }

    private static void configureBuyingCollision(
            CustomerVillagerEntity customer,
            @Nullable CustomersVillagerAppearance appearance
    ) {
        customer.setBuyingCollisionScale(1.0F);
        if (appearance != null) {
            appearance.configureBuyingCollision(customer);
        }
    }

    public static @Nullable CustomersVillagerAppearance get(
            CustomersVillager villager
    ) {
        return get(
                villager.getAppearanceId(),
                villager.getCustomersRegistryAccess()
        );
    }

    public static @Nullable CustomersVillagerAppearance get(
            ResourceLocation appearanceId,
        RegistryAccess registryAccess
    ) {
        CustomersVillagerAppearance registered = CustomersVillagerAppearanceRegistries.appearances().get(appearanceId);
        if (registered != null || registryAccess == null) {
            return registered;
        }
        for (CustomersVillagerAppearanceProvider provider : PROVIDERS) {
            CustomersVillagerAppearance appearance =
                    provider.get(appearanceId, registryAccess);
            if (appearance != null) {
                return appearance;
            }
        }
        return null;
    }

    public static List<ResourceLocation> getAvailableAppearanceIds(
            RegistryAccess registryAccess
    ) {
        Stream<ResourceLocation> registered = CustomersVillagerAppearanceRegistries.appearances().getIds().stream();
        Stream<ResourceLocation> provided = PROVIDERS.stream()
                .flatMap(provider ->
                        provider.getAvailableIds(registryAccess)
                )
                        .filter(appearanceId ->
                        !CustomersVillagerAppearanceRegistries.appearances().contains(appearanceId)
                        );
        return Stream.concat(registered, provided)
                .distinct()
                .sorted(Comparator.comparing(ResourceLocation::toString))
                .toList();
    }

    public static Component getName(
            ResourceLocation appearanceId,
            RegistryAccess registryAccess
    ) {
        CustomersVillagerAppearance appearance =
                get(appearanceId, registryAccess);
        return appearance == null
                ? Component.literal(appearanceId.toString())
                : appearance.getName();
    }
}
