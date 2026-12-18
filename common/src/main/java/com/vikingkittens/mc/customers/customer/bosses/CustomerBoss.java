package com.vikingkittens.mc.customers.customer.bosses;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.trading.MerchantOffers;

import com.vikingkittens.mc.customers.appearance.CustomersVillagerAppearances;
import com.vikingkittens.mc.customers.compatability.VillagerCUtils;
import com.vikingkittens.mc.customers.customer.CustomerVillagerEntity;
import com.vikingkittens.mc.customers.customer.pets.mixin.CustomerPetMobAccessor;

/** Defines the changes made to one newly spawned customer selected as a boss. */
public abstract class CustomerBoss {
    protected final CustomerVillagerEntity customer;

    protected CustomerBoss(CustomerVillagerEntity customer) {
        this.customer = customer;
    }

    public @Nullable String getName() {
        return null;
    }

    public @Nullable ResourceKey<VillagerProfession> getProfession() {
        return null;
    }

    public @Nullable ResourceLocation getAppearance() {
        return null;
    }

    public void updateGoals(GoalSelector goals) {}

    /** Receives the customer's live offers; implementations may also retain them for later goal updates. */
    public void updateOffers(MerchantOffers offers) {}

    public final void apply() {
        ResourceKey<VillagerProfession> profession = getProfession();
        if (profession != null) {
            customer.setVillagerData(VillagerCUtils.withProfession(
                    customer.getVillagerData(), customer.registryAccess(), profession));
        }
        ResourceLocation appearance = getAppearance();
        if (appearance != null) {
            CustomersVillagerAppearances.selectAndApply(List.of(appearance), customer, bound -> 0);
        }
        String name = getName();
        if (name != null) {
            customer.setVillagerName(Component.literal(name));
        }
        updateGoals(((CustomerPetMobAccessor) customer).customers$getGoalSelector());
        MerchantOffers offers = customer.getOffers();
        updateOffers(offers);
        customer.setOffers(offers);
    }
}
