package com.vikingkittens.mc.customers.customer.bosses;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

import com.vikingkittens.mc.customers.appearance.CustomersVillagerAppearances;
import com.vikingkittens.mc.customers.compatability.VillagerCUtils;
import com.vikingkittens.mc.customers.customer.CustomerSpawnerBlockEntity;
import com.vikingkittens.mc.customers.customer.CustomerVillagerEntity;
import com.vikingkittens.mc.customers.customer.pets.mixin.CustomerPetMobAccessor;

public abstract class CustomerBoss {
    public static boolean isBoss(CustomerVillagerEntity customer) {
        ResourceLocation professionId = customer.getProfessionId();
        return professionId != null && professionId.toString().contains("boss_");
    }

    protected final CustomerVillagerEntity customer;
    protected CustomerSpawnerBlockEntity spawner;
    protected List<List<MerchantOffer>> possibleOffers;

    protected CustomerBoss(CustomerVillagerEntity customer) {
        this.customer = customer;

        spawner = customer.getSpawner();
        if (spawner != null) {
            possibleOffers = spawner.getPossibleOffers();
        }
    }

    public @Nullable String getName() {
        return null;
    }

    public @Nullable Component getNameComponent() {
        String name = getName();
        return name == null ? null : Component.literal(name);
    }

    public @Nullable ResourceKey<VillagerProfession> getProfession() {
        return null;
    }

    public @Nullable ResourceLocation getAppearance() {
        return null;
    }

    public void updateGoals(GoalSelector goals) {}

    public void updateOffers(MerchantOffers offers) {}

    public final void apply() {
        MerchantOffers offers = customer.getOffers();
        ResourceKey<VillagerProfession> profession = getProfession();
        if (profession != null) {
            customer.setVillagerData(VillagerCUtils.withProfession(
                    customer.getVillagerData(), customer.registryAccess(), profession));
        }
        ResourceLocation appearance = getAppearance();
        if (appearance != null) {
            CustomersVillagerAppearances.selectAndApply(List.of(appearance), customer, bound -> 0);
        }
        Component name = getNameComponent();
        if (name != null) {
            customer.setVillagerName(name);
        }
        CustomersVillagerAppearances.configureBuyingCollision(customer);
        updateGoals(((CustomerPetMobAccessor) customer).customers$getGoalSelector());
        updateOffers(offers);
        customer.setOffers(offers);
    }
}
