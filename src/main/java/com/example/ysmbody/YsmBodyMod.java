package com.example.ysmbody;

import com.example.ysmbody.data.BodyContents;
import com.example.ysmbody.data.PlayerBodyAttachment;
import com.example.ysmbody.data.RemoteEggData;
import com.example.ysmbody.data.TotemBindingData;
import com.example.ysmbody.effect.BlockageEffect;
import com.example.ysmbody.effect.ClimaxEffect;
import com.example.ysmbody.effect.ExcretionEffect;
import com.example.ysmbody.effect.SoulBindingEffect;
import com.example.ysmbody.entity.BodyEntity;
import com.example.ysmbody.entity.HollowBodyEntity;
import com.example.ysmbody.item.AphrodisiacCharmItem;
import com.example.ysmbody.item.BodyShellItem;
import com.example.ysmbody.item.DispelCharmItem;
import com.example.ysmbody.item.MysticTotemItem;
import com.example.ysmbody.item.RemoteControllerItem;
import com.example.ysmbody.item.RemoteVibratorEggItem;
import com.example.ysmbody.item.SoulSalvageItem;
import com.example.ysmbody.item.VibratorEggItem;
import com.example.ysmbody.item.BlackHoleTotemItem;
import com.example.ysmbody.item.LewdTotemItem;
import com.example.ysmbody.item.WonderTotemItem;
import com.example.ysmbody.menu.BodyStatusMenu;
import com.example.ysmbody.network.NetworkHandler;
import com.example.ysmbody.recipe.BlackHoleTotemRecipe;
import com.example.ysmbody.recipe.LewdTotemRecipe;
import com.example.ysmbody.recipe.WonderTotemRecipe;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

@Mod(YsmBodyMod.MODID)
public class YsmBodyMod {
    public static final String MODID = "ysmbody";

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, MODID);
    public static final DeferredRegister.DataComponents DATA_COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, MODID);
    public static final DeferredRegister<MobEffect> MOB_EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, MODID);
    public static final DeferredRegister<Potion> POTIONS = DeferredRegister.create(Registries.POTION, MODID);
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, MODID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BodyContents>> BODY_CONTENTS =
            DATA_COMPONENTS.registerComponentType("body_contents", builder -> builder
                    .persistent(BodyContents.CODEC)
                    .networkSynchronized(BodyContents.STREAM_CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<TotemBindingData>> TOTEM_BINDING =
            DATA_COMPONENTS.registerComponentType("totem_binding", builder -> builder
                    .persistent(TotemBindingData.CODEC)
                    .networkSynchronized(TotemBindingData.STREAM_CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<RemoteEggData>> REMOTE_EGG_DATA =
            DATA_COMPONENTS.registerComponentType("remote_egg_data", builder -> builder
                    .persistent(RemoteEggData.CODEC)
                    .networkSynchronized(RemoteEggData.STREAM_CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> BLACK_HOLE_TOTEM_MODE =
            DATA_COMPONENTS.registerComponentType("black_hole_totem_mode", builder -> builder
                    .persistent(com.mojang.serialization.Codec.INT)
                    .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT));

    public static final DeferredItem<BodyShellItem> BODY_SHELL =
            ITEMS.register("body_shell", () -> new BodyShellItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));

    // Hidden items (not added to any CreativeModeTab, no tooltips)
    public static final DeferredItem<MysticTotemItem> MYSTIC_TOTEM =
            ITEMS.register("mystic_totem", () -> new MysticTotemItem(new Item.Properties().stacksTo(1)));

    public static final DeferredItem<WonderTotemItem> WONDER_TOTEM =
            ITEMS.register("wonder_totem", () -> new WonderTotemItem(new Item.Properties().stacksTo(1)));

    public static final DeferredItem<BlackHoleTotemItem> BLACK_HOLE_TOTEM =
            ITEMS.register("black_hole_totem", () -> new BlackHoleTotemItem(new Item.Properties().stacksTo(1)));

    public static final DeferredItem<LewdTotemItem> LEWD_TOTEM =
            ITEMS.register("lewd_totem", () -> new LewdTotemItem(new Item.Properties().stacksTo(1)));

    public static final DeferredItem<SoulSalvageItem> SOUL_SALVAGE =
            ITEMS.register("soul_salvage", () -> new SoulSalvageItem(new Item.Properties().stacksTo(16)));

    public static final DeferredItem<VibratorEggItem> VIBRATOR_EGG =
            ITEMS.register("vibrator_egg", () -> new VibratorEggItem(new Item.Properties().stacksTo(1)));

    public static final DeferredItem<RemoteVibratorEggItem> REMOTE_VIBRATOR_EGG =
            ITEMS.register("remote_vibrator_egg", () -> new RemoteVibratorEggItem(new Item.Properties().stacksTo(1)));

    public static final DeferredItem<RemoteControllerItem> REMOTE_CONTROLLER =
            ITEMS.register("remote_controller", () -> new RemoteControllerItem(new Item.Properties().stacksTo(1)));

    public static final DeferredItem<AphrodisiacCharmItem> APHRODISIAC_CHARM_1 =
            ITEMS.register("aphrodisiac_charm_1", () -> new AphrodisiacCharmItem(1, false, new Item.Properties().stacksTo(1)));

    public static final DeferredItem<AphrodisiacCharmItem> APHRODISIAC_CHARM_2 =
            ITEMS.register("aphrodisiac_charm_2", () -> new AphrodisiacCharmItem(2, false, new Item.Properties().stacksTo(1)));

    public static final DeferredItem<AphrodisiacCharmItem> FORCED_APHRODISIAC_CHARM_1 =
            ITEMS.register("forced_aphrodisiac_charm_1", () -> new AphrodisiacCharmItem(1, true, new Item.Properties().stacksTo(1)));

    public static final DeferredItem<AphrodisiacCharmItem> FORCED_APHRODISIAC_CHARM_2 =
            ITEMS.register("forced_aphrodisiac_charm_2", () -> new AphrodisiacCharmItem(2, true, new Item.Properties().stacksTo(1)));

    public static final DeferredItem<DispelCharmItem> DISPEL_CHARM =
            ITEMS.register("dispel_charm", () -> new DispelCharmItem(new Item.Properties().stacksTo(16)));

    public static final DeferredHolder<EntityType<?>, EntityType<BodyEntity>> BODY_ENTITY =
            ENTITIES.register("body_entity", () -> EntityType.Builder.<BodyEntity>of(BodyEntity::new, MobCategory.MISC)
                    .sized(1.4F, 0.55F)
                    .fireImmune()
                    .clientTrackingRange(24)
                    .build("body_entity"));

    public static final DeferredHolder<EntityType<?>, EntityType<HollowBodyEntity>> HOLLOW_BODY_ENTITY =
            ENTITIES.register("hollow_body", () -> EntityType.Builder.of(HollowBodyEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(24)
                    .build("hollow_body"));

    public static final DeferredItem<DeferredSpawnEggItem> HOLLOW_BODY_SPAWN_EGG =
            ITEMS.register("hollow_body_spawn_egg", () -> new DeferredSpawnEggItem(HOLLOW_BODY_ENTITY, 0x2B1B3D, 0xE573B8, new Item.Properties()));

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<PlayerBodyAttachment>> PLAYER_BODY =
            ATTACHMENTS.register("player_body", () -> AttachmentType.serializable(PlayerBodyAttachment::new).copyOnDeath().build());

    public static final DeferredHolder<MenuType<?>, MenuType<BodyStatusMenu>> BODY_STATUS_MENU =
            MENUS.register("body_status_menu", () -> new MenuType<>(BodyStatusMenu::new, FeatureFlags.DEFAULT_FLAGS));

    // Mob Effects: Blockage (阻塞), Excretion countdown (人格排泄), Climax (高潮)
    public static final DeferredHolder<MobEffect, BlockageEffect> BLOCKAGE_EFFECT =
            MOB_EFFECTS.register("blockage", BlockageEffect::new);

    public static final DeferredHolder<MobEffect, ExcretionEffect> EXCRETION_EFFECT =
            MOB_EFFECTS.register("excretion_trigger", ExcretionEffect::new);

    public static final DeferredHolder<MobEffect, ClimaxEffect> CLIMAX_EFFECT =
            MOB_EFFECTS.register("climax", ClimaxEffect::new);

    public static final DeferredHolder<MobEffect, ExcretionEffect> PRANK_EXCRETION_EFFECT =
            MOB_EFFECTS.register("prank_excretion_trigger", ExcretionEffect::new);

    public static final DeferredHolder<MobEffect, SoulBindingEffect> SOUL_BINDING_EFFECT =
            MOB_EFFECTS.register("soul_binding", SoulBindingEffect::new);

    // Personality Excretion Potion (2s = 40 ticks Blindness V + Nausea II + Excretion trigger for faster ejection)
    public static final DeferredHolder<Potion, Potion> PERSONALITY_EXCRETION_POTION =
            POTIONS.register("personality_excretion", () -> new Potion("personality_excretion",
                    new MobEffectInstance(MobEffects.BLINDNESS, 40, 4),
                    new MobEffectInstance(MobEffects.CONFUSION, 40, 1),
                    new MobEffectInstance(EXCRETION_EFFECT, 40, 0)
            ));

    public static final DeferredHolder<Potion, Potion> PRANK_EXCRETION_POTION =
            POTIONS.register("prank_personality_excretion", () -> new Potion("prank_personality_excretion",
                    new MobEffectInstance(MobEffects.BLINDNESS, 40, 4),
                    new MobEffectInstance(MobEffects.CONFUSION, 40, 1),
                    new MobEffectInstance(PRANK_EXCRETION_EFFECT, 40, 0)
            ));

    // Aphrodisiac Potions (30s = 600 ticks Climax I & Climax II; automatically covers drinkable, splash, and lingering potions)
    public static final DeferredHolder<Potion, Potion> APHRODISIAC_POTION_1 =
            POTIONS.register("aphrodisiac_1", () -> new Potion("aphrodisiac_1",
                    new MobEffectInstance(CLIMAX_EFFECT, 600, 0)
            ));

    public static final DeferredHolder<Potion, Potion> APHRODISIAC_POTION_2 =
            POTIONS.register("aphrodisiac_2", () -> new Potion("aphrodisiac_2",
                    new MobEffectInstance(CLIMAX_EFFECT, 600, 1)
            ));

    // Hidden custom crafting recipe for Wonder Totem (invisible to JEI and Recipe Book)
    public static final DeferredHolder<RecipeSerializer<?>, SimpleCraftingRecipeSerializer<WonderTotemRecipe>> WONDER_TOTEM_RECIPE =
            RECIPE_SERIALIZERS.register("wonder_totem_crafting", () -> new SimpleCraftingRecipeSerializer<>(WonderTotemRecipe::new));

    public static final DeferredHolder<RecipeSerializer<?>, SimpleCraftingRecipeSerializer<BlackHoleTotemRecipe>> BLACK_HOLE_TOTEM_RECIPE =
            RECIPE_SERIALIZERS.register("black_hole_totem_crafting", () -> new SimpleCraftingRecipeSerializer<>(BlackHoleTotemRecipe::new));

    public static final DeferredHolder<RecipeSerializer<?>, SimpleCraftingRecipeSerializer<LewdTotemRecipe>> LEWD_TOTEM_RECIPE =
            RECIPE_SERIALIZERS.register("lewd_totem_crafting", () -> new SimpleCraftingRecipeSerializer<>(LewdTotemRecipe::new));

    public YsmBodyMod(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
        ENTITIES.register(modEventBus);
        DATA_COMPONENTS.register(modEventBus);
        ATTACHMENTS.register(modEventBus);
        MOB_EFFECTS.register(modEventBus);
        POTIONS.register(modEventBus);
        RECIPE_SERIALIZERS.register(modEventBus);
        MENUS.register(modEventBus);

        modEventBus.addListener(NetworkHandler::register);
        modEventBus.addListener(this::addCreative);
        modEventBus.addListener(this::registerAttributes);
        modEventBus.addListener(this::registerSpawnPlacements);
    }

    private void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(HOLLOW_BODY_ENTITY.get(), HollowBodyEntity.createAttributes().build());
    }

    private void registerSpawnPlacements(RegisterSpawnPlacementsEvent event) {
        event.register(
                HOLLOW_BODY_ENTITY.get(),
                SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                HollowBodyEntity::checkHollowSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE
        );
    }

    private void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(SOUL_SALVAGE);
            event.accept(VIBRATOR_EGG);
            event.accept(REMOTE_VIBRATOR_EGG);
            event.accept(REMOTE_CONTROLLER);
            event.accept(APHRODISIAC_CHARM_1);
            event.accept(APHRODISIAC_CHARM_2);
            event.accept(FORCED_APHRODISIAC_CHARM_1);
            event.accept(FORCED_APHRODISIAC_CHARM_2);
            event.accept(DISPEL_CHARM);
        }
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(HOLLOW_BODY_SPAWN_EGG);
        }
    }
}
