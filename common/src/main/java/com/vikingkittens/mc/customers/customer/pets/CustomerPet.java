package com.vikingkittens.mc.customers.customer.pets;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import java.util.stream.StreamSupport;

import dev.architectury.event.events.common.LifecycleEvent;
import dev.architectury.event.events.common.TickEvent;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import com.vikingkittens.mc.customers.Customers;
import com.vikingkittens.mc.customers.compatability.CustomersServices;
import com.vikingkittens.mc.customers.compatability.EntityCUtils;
import com.vikingkittens.mc.customers.compatability.ItemStackCUtils;
import com.vikingkittens.mc.customers.compatability.LevelCUtils;
import com.vikingkittens.mc.customers.customer.CustomerVillagerEntity;
import com.vikingkittens.mc.customers.customer.pets.ai.CustomerPetFollowCustomerGoal;
import com.vikingkittens.mc.customers.customer.pets.ai.CustomerPetSitNextToCustomerGoal;
import com.vikingkittens.mc.customers.customer.pets.ai.CustomerPetSitWhenOrderedToGoal;
import com.vikingkittens.mc.customers.customer.pets.mixin.CustomerPetMobAccessor;

public final class CustomerPet {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int INITIAL_FOOD_CHECKS_PER_TICK = 5000;
    private static final long FOOD_CHECK_TARGET_NANOS = 2_000_000L;
    private static final TickEvent.Server PET_LOAD_TICK = CustomerPet::loadTick;
    public static final TagKey<EntityType<?>> CAN_NOT_BE_PET = TagKey.create(
            Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(Customers.MODID, "can_not_be_pet")
    );
    private static final byte ANIMAL_HEARTS_EVENT = 18;
    private static final float CUSTOMER_HEIGHT = 1.95F;
    private static final float MAX_PET_HEIGHT = CUSTOMER_HEIGHT * 0.5F;

    private static List<Pet> pets;
    private static PetDiscovery discovery;
    private static ServerLevel discoveryLevel;
    private static long discoveryStartedAt;
    private static int foodChecksPerTick = INITIAL_FOOD_CHECKS_PER_TICK;

    private CustomerPet() {
    }

    public static void initialize() {
        LifecycleEvent.SERVER_STARTED.register(server -> arePetsLoaded(server.overworld()));
        LifecycleEvent.SERVER_STOPPED.register(server -> clear());
    }

    public static boolean arePetsLoaded(Level level) {
        if (LevelCUtils.isClientSide(level)) {
            return false;
        }
        if (pets != null) {
            return true;
        }
        if (discovery == null && level instanceof ServerLevel serverLevel) {
            discoveryStartedAt = System.nanoTime();
            LOGGER.info("[Customers] Loading pets");
            discoveryLevel = serverLevel;
            discovery = new PetDiscovery(
                    level,
                    BuiltInRegistries.ENTITY_TYPE,
                    BuiltInRegistries.ITEM,
                    BuiltInRegistries.ENTITY_TYPE::getKey,
                    BuiltInRegistries.ITEM::getId
            );
            TickEvent.SERVER_POST.register(PET_LOAD_TICK);
        }
        return false;
    }

    private static void loadTick(MinecraftServer server) {
        if (discovery == null || discoveryLevel == null || discoveryLevel.getServer() != server) {
            return;
        }
        long batchStartedAt = System.nanoTime();
        discovery.advance(foodChecksPerTick);
        long batchNanos = System.nanoTime() - batchStartedAt;
        if (!discovery.isComplete()) {
            if (batchNanos > FOOD_CHECK_TARGET_NANOS) {
                foodChecksPerTick = Math.max(1, foodChecksPerTick * 3 / 4);
            } else if (batchNanos < FOOD_CHECK_TARGET_NANOS) {
                foodChecksPerTick = (int)Math.min(
                        INITIAL_FOOD_CHECKS_PER_TICK,
                        Math.max(foodChecksPerTick + 1L, foodChecksPerTick * 5L / 4L)
                );
            }
            return;
        }
        pets = discovery.result();
        double seconds = (System.nanoTime() - discoveryStartedAt) / 1_000_000_000.0D;
        LOGGER.info("[Customers] Loaded {} pets over {} seconds", pets.size(), String.format(Locale.ROOT, "%.2f", seconds));
        discovery = null;
        discoveryLevel = null;
        server.schedule(new TickTask(server.getTickCount() + 1, () -> TickEvent.SERVER_POST.unregister(PET_LOAD_TICK)));
    }

    private static void clear() {
        pets = null;
        discovery = null;
        discoveryLevel = null;
        TickEvent.SERVER_POST.unregister(PET_LOAD_TICK);
    }

    public static @Nullable SpawnedPet spawnRandomPetFor(Level level, UUID customerId) {
        return spawnRandomPetFor(level, customerId, null);
    }

    public static @Nullable SpawnedPet spawnRandomPetFor(
            Level level,
            UUID customerId,
            @Nullable Collection<String> enabledPetIds
    ) {
        if (!arePetsLoaded(level)) {
            return null;
        }
        List<Pet> candidatePets = pets.stream()
                .filter(pet -> enabledPetIds == null || enabledPetIds.contains(pet.entityId))
                .toList();
        if (LevelCUtils.isClientSide(level) || !(level instanceof ServerLevel serverLevel) || candidatePets.isEmpty()) {
            return null;
        }

        CustomerVillagerEntity customer = CustomerVillagerEntity.getActiveCustomer(level, customerId);
        if (customer == null) {
            return null;
        }

        Pet petType = candidatePets.get(level.getRandom().nextInt(candidatePets.size()));
        Animal pet = petType.supplier.apply(level);
        if (pet == null) {
            return null;
        }

        EntityCUtils.snapTo(pet, customer.position(), customer.getYRot(), customer.getXRot());
        if (preparePet(pet, customerId)) {
            serverLevel.addFreshEntity(pet);
            return new SpawnedPet(pet.getUUID(), petType.entityId);
        }
        return null;
    }

    public static boolean setupGoals(Level level, UUID petId, UUID customerId) {
        if (!(level instanceof ServerLevel serverLevel) ||
                !(serverLevel.getEntity(petId) instanceof Animal pet)) {
            return false;
        }
        return preparePet(pet, customerId);
    }

    public static void playLove(Level level, UUID petId) {
        if (level instanceof ServerLevel serverLevel &&
                serverLevel.getEntity(petId) instanceof Animal pet) {
            level.broadcastEntityEvent(pet, ANIMAL_HEARTS_EVENT);
        }
    }

    public static void discard(Level level, UUID petId) {
        if (level instanceof ServerLevel serverLevel &&
                serverLevel.getEntity(petId) instanceof Animal pet) {
            pet.discard();
        }
    }

    public static boolean updateInvulnerability(Level level, UUID petId, boolean invulnerable) {
        if (!(level instanceof ServerLevel serverLevel) ||
                !(serverLevel.getEntity(petId) instanceof Animal pet)) {
            return false;
        }
        pet.setInvulnerable(invulnerable);
        return true;
    }

    public static @Nullable String getPetTypeId(Level level, UUID petId) {
        if (!arePetsLoaded(level)) {
            return null;
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return null;
        }

        Entity entity = serverLevel.getEntity(petId);
        if (!(entity instanceof Animal)) {
            return null;
        }

        String entityId = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
        return pets.stream().anyMatch(pet -> pet.entityId.equals(entityId)) ? entityId : null;
    }

    public static List<PetType> getAvailablePetTypes(Level level) {
        if (!arePetsLoaded(level)) {
            return List.of();
        }
        return pets.stream()
                .map(pet -> new PetType(pet.entityId, pet.name, pet.foods))
                .toList();
    }

    public static List<String> getAvailablePetTypeIds(Level level) {
        return getAvailablePetTypes(level).stream()
                .map(PetType::entityId)
                .toList();
    }

    static List<Pet> discoverPets(
            Level level,
            Iterable<EntityType<?>> entityTypes,
            Iterable<Item> items,
            Function<EntityType<?>, Identifier> getEntityId,
            ToIntFunction<Item> getItemId
    ) {
        PetDiscovery discovery = new PetDiscovery(level, entityTypes, items, getEntityId, getItemId);
        while (!discovery.isComplete()) {
            discovery.advance(Integer.MAX_VALUE);
        }
        return discovery.result();
    }

    private static Animal createAnimalForDiscovery(EntityType<?> entityType, Level level) {
        try {
            return createAnimal(entityType, level);
        } catch (RuntimeException exception) {
            return null;
        }
    }

    static final class PetDiscovery {
        private final Level level;
        private final Iterator<EntityType<?>> entityTypes;
        private final List<Item> items;
        private final Function<EntityType<?>, Identifier> getEntityId;
        private final List<Pet> foundPets = new ArrayList<>();
        private final List<ItemStack> foods = new ArrayList<>();
        private final List<ItemStack> flyingFoods = new ArrayList<>();
        private EntityType<?> currentType;
        private Animal currentAnimal;
        private int itemIndex;

        PetDiscovery(
                Level level,
                Iterable<EntityType<?>> entityTypes,
                Iterable<Item> items,
                Function<EntityType<?>, Identifier> getEntityId,
                ToIntFunction<Item> getItemId
        ) {
            this.level = level;
            this.entityTypes = entityTypes.iterator();
            this.items = StreamSupport.stream(items.spliterator(), false)
                    .sorted(Comparator.comparingInt(getItemId))
                    .toList();
            this.getEntityId = getEntityId;
        }

        void advance(int maxFoodChecks) {
            int foodChecks = 0;
            while (foodChecks < maxFoodChecks && !isComplete()) {
                if (currentAnimal == null) {
                    currentType = entityTypes.next();
                    if (currentType.is(CAN_NOT_BE_PET)) {
                        continue;
                    }
                    currentAnimal = createAnimalForDiscovery(currentType, level);
                    if (currentAnimal == null) {
                        continue;
                    }
                    itemIndex = 0;
                    foods.clear();
                    flyingFoods.clear();
                }
                while (itemIndex < items.size() && foodChecks < maxFoodChecks) {
                    Item item = items.get(itemIndex++);
                    foodChecks++;
                    try {
                        ItemStack stack = item.getDefaultInstance();
                        if (!stack.isEmpty()) {
                            if (currentAnimal.isFood(stack)) {
                                foods.add(stack.copy());
                            }
                            if (currentAnimal instanceof FlyingAnimal && stack.is(ItemTags.PARROT_FOOD)) {
                                flyingFoods.add(stack.copy());
                            }
                        }
                    } catch (RuntimeException exception) {
                        // LOGGER.debug("Ignoring failed pet food check for {} and {}", currentType, item, exception);
                    }
                }
                if (itemIndex < items.size()) {
                    continue;
                }
                if (foods.isEmpty()) {
                    foods.addAll(flyingFoods);
                }
                if (!foods.isEmpty()) {
                    EntityType<?> petType = currentType;
                    foundPets.add(new Pet(
                            getEntityId.apply(petType).toString(),
                            petType.getDescription(),
                            petLevel -> createAnimal(petType, petLevel),
                            foods
                    ));
                }
                currentAnimal = null;
                currentType = null;
            }
        }

        boolean isComplete() {
            return currentAnimal == null && !entityTypes.hasNext();
        }

        List<Pet> result() {
            return List.copyOf(foundPets);
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static Animal createAnimal(EntityType<?> entityType, Level level) {
        Entity entity = EntityCUtils.create((EntityType)entityType, level);
        return entity instanceof Animal animal ? animal : null;
    }

    private static void configurePetSize(Animal pet) {
        if (pet.getBbHeight() <= MAX_PET_HEIGHT) {
            return;
        }
        if (pet instanceof AgeableMob ageablePet) {
            ageablePet.setBaby(true);
            return;
        }

        AttributeInstance scale = pet.getAttribute(Attributes.SCALE);
        if (scale != null) {
            scale.setBaseValue(MAX_PET_HEIGHT / pet.getBbHeight());
            pet.refreshDimensions();
        }
    }

    private static boolean preparePet(Animal pet, UUID customerId) {
        if (!(pet instanceof CustomerPetMobAccessor accessor)) {
            return false;
        }
        GoalSelector goalSelector = accessor.customers$getGoalSelector();
        GoalSelector targetSelector = accessor.customers$getTargetSelector();
        if (pet.level() instanceof ServerLevel serverLevel && serverLevel.getEntity(pet.getUUID()) != pet) {
            pet.finalizeSpawn(
                    serverLevel,
                    serverLevel.getCurrentDifficultyAt(pet.blockPosition()),
                    EntitySpawnReason.EVENT,
                    null
            );
            configurePetSize(pet);
        }
        pet.setInvulnerable(CustomersServices.config().customersAreInvulnerable());
        pet.setNoAi(false);
        pet.noPhysics = false;
        pet.setTarget(null);
        pet.removeAllGoals(goal -> true);
        targetSelector.removeAllGoals(goal -> true);
        pet.getBrain().removeAllBehaviors();
        pet.getBrain().clearMemories();
        if (pet instanceof TamableAnimal tamablePet) {
            tamablePet.setTame(true, false);
            tamablePet.setOwnerReference(EntityReference.of(customerId));
            tamablePet.setOrderedToSit(false);
        }
        goalSelector.addGoal(0, new FloatGoal(pet));
        goalSelector.addGoal(1, new CustomerPetSitNextToCustomerGoal(pet, customerId));
        if (pet instanceof TamableAnimal tamablePet) {
            goalSelector.addGoal(2, new CustomerPetSitWhenOrderedToGoal(tamablePet, customerId));
        }
        goalSelector.addGoal(3, new CustomerPetFollowCustomerGoal(pet, customerId));
        goalSelector.addGoal(4, new LookAtPlayerGoal(pet, Player.class, 8.0F));
        return true;
    }

    static final class Pet {
        final String entityId;
        final Component name;
        final Function<Level, Animal> supplier;
        final List<ItemStack> foods;

        private Pet(String entityId, Component name, Function<Level, Animal> supplier, List<ItemStack> foods) {
            this.entityId = entityId;
            this.name = name;
            this.supplier = supplier;
            this.foods = foods.stream().map(ItemStack::copy).toList();
        }
    }

    public record PetType(String entityId, Component name, List<ItemStack> foods) {
        public PetType {
            foods = foods.stream().map(ItemStack::copy).toList();
        }

        public ItemStack getFood(@Nullable ItemStack selectedFood) {
            return foods.stream()
                    .filter(food -> selectedFood != null && ItemStackCUtils.isSameItemAndTags(food, selectedFood))
                    .findFirst()
                    .map(ItemStack::copy)
                    .orElseGet(() -> foods.getFirst().copy());
        }

        @Override public List<ItemStack> foods() { return foods.stream().map(ItemStack::copy).toList(); }
    }

    public record SpawnedPet(UUID id, String petTypeId) {}

}
