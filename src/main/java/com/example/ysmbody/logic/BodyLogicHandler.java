package com.example.ysmbody.logic;

import com.example.ysmbody.YsmBodyMod;
import com.example.ysmbody.data.BodyContents;
import com.example.ysmbody.data.PlayerBodyAttachment;
import com.example.ysmbody.data.RemoteEggData;
import com.example.ysmbody.data.ShopSavedData;
import com.example.ysmbody.entity.BodyEntity;
import com.example.ysmbody.entity.HollowBodyEntity;
import com.example.ysmbody.item.AphrodisiacCharmItem;
import com.example.ysmbody.item.BlackHoleTotemItem;
import com.example.ysmbody.item.LewdTotemItem;
import com.example.ysmbody.item.MysticTotemItem;
import com.example.ysmbody.menu.BodyStatusMenu;
import com.example.ysmbody.network.OpenArmorStandPosePayload;
import com.example.ysmbody.network.SyncArmorStandPayload;
import com.example.ysmbody.network.SyncBodyStatePayload;
import com.example.ysmbody.network.SyncShopStatePayload;
import com.example.ysmbody.network.UpdateArmorStandPosePayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

@EventBusSubscriber(modid = YsmBodyMod.MODID)
public class BodyLogicHandler {
    private static final ResourceLocation SLIME_SCALE_ID = ResourceLocation.fromNamespaceAndPath(YsmBodyMod.MODID, "slime_scale");
    private static final ResourceLocation CLIMAX1_SLOW_ID = ResourceLocation.fromNamespaceAndPath(YsmBodyMod.MODID, "climax1_slow");
    private static final ResourceLocation CLIMAX_IMMOBILIZE_ID = ResourceLocation.fromNamespaceAndPath(YsmBodyMod.MODID, "climax_immobilize");
    private static final ResourceLocation CLIMAX_JUMP_ID = ResourceLocation.fromNamespaceAndPath(YsmBodyMod.MODID, "climax_jump");
    private static final ResourceLocation HEELS_JUMP_ID = ResourceLocation.fromNamespaceAndPath(YsmBodyMod.MODID, "heels_jump");

    public static boolean hasLewdSpeech(Player player) {
        if (HollowBodyEntity.isBrainwashHelmet(player.getItemBySlot(EquipmentSlot.HEAD))) {
            return true;
        }
        PlayerBodyAttachment att = player.getData(YsmBodyMod.PLAYER_BODY);
        if (!att.hasBody()) return false;
        BodyContents contents = att.getEquippedBody().get(YsmBodyMod.BODY_CONTENTS.get());
        return contents != null && contents.lewdSpeechActive();
    }

    public static boolean hasSoulBinding(Player player) {
        return player.hasEffect(YsmBodyMod.SOUL_BINDING_EFFECT);
    }

    public static boolean cannotLeaveBody(Player player) {
        return hasBindingCurse(player) || hasSoulBinding(player);
    }

    public static boolean isWearingHollowBody(Player player) {
        PlayerBodyAttachment att = player.getData(YsmBodyMod.PLAYER_BODY);
        if (!att.hasBody()) return false;
        BodyContents contents = att.getEquippedBody().get(YsmBodyMod.BODY_CONTENTS.get());
        return contents != null && contents.hollowBody();
    }

    public static boolean hasBindingCurse(Player player) {
        PlayerBodyAttachment att = player.getData(YsmBodyMod.PLAYER_BODY);
        if (!att.hasBody()) return false;
        BodyContents contents = att.getEquippedBody().get(YsmBodyMod.BODY_CONTENTS.get());
        return contents != null && contents.bindingCursed();
    }

    public static RemoteEggData getActiveEggData(Player player) {
        PlayerBodyAttachment att = player.getData(YsmBodyMod.PLAYER_BODY);
        if (!att.hasBody()) return null;
        BodyContents contents = att.getEquippedBody().get(YsmBodyMod.BODY_CONTENTS.get());
        if (contents == null || contents.specialSlot().isEmpty()) return null;
        ItemStack special = contents.specialSlot();
        if (special.is(YsmBodyMod.VIBRATOR_EGG.get())) {
            // Default Vibrator Egg operates permanently at Gear 2
            return new RemoteEggData("", true, false, 2, false);
        }
        if (special.is(YsmBodyMod.REMOTE_VIBRATOR_EGG.get())) {
            RemoteEggData data = special.get(YsmBodyMod.REMOTE_EGG_DATA.get());
            if (data != null && data.enabled()) {
                return data;
            }
        }
        return null;
    }

    public static boolean hasEquippedVibratorEgg(Player player) {
        return getActiveEggData(player) != null;
    }

    public static int getEquippedCharmLevel(Player player) {
        PlayerBodyAttachment att = player.getData(YsmBodyMod.PLAYER_BODY);
        if (!att.hasBody()) return 0;
        BodyContents contents = att.getEquippedBody().get(YsmBodyMod.BODY_CONTENTS.get());
        if (contents == null || contents.specialSlot().isEmpty()) return 0;
        if (contents.specialSlot().getItem() instanceof AphrodisiacCharmItem charm) {
            return charm.getClimaxLevel();
        }
        return 0;
    }

    public static float getWearerBuzzVolume(int gear) {
        return switch (gear) {
            case 1 -> 0.03F;
            case 3 -> 0.20F;
            default -> 0.09F;
        };
    }

    public static void stopBuzzSoundAround(ServerPlayer player) {
        if (player == null) return;
        ServerLevel srvLevel = player.serverLevel();
        ClientboundStopSoundPacket stopPlayers = new ClientboundStopSoundPacket(
                SoundEvents.BEE_LOOP.getLocation(),
                SoundSource.PLAYERS
        );
        ClientboundStopSoundPacket stopAmbient = new ClientboundStopSoundPacket(
                SoundEvents.BEE_LOOP.getLocation(),
                SoundSource.AMBIENT
        );
        for (ServerPlayer listener : srvLevel.players()) {
            if (listener == player || listener.distanceToSqr(player) <= 36.0) {
                listener.connection.send(stopPlayers);
                listener.connection.send(stopAmbient);
            }
        }
    }

    public static void syncBoundBlackHoleModeAcrossServer(MinecraftServer server, String bodyUuid, int newMode) {
        if (server == null || bodyUuid == null || bodyUuid.isBlank()) return;
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            boolean changed = false;
            PlayerBodyAttachment att = sp.getData(YsmBodyMod.PLAYER_BODY);
            if (att.hasBody()) {
                ItemStack body = att.getEquippedBody();
                BodyContents c = body.get(YsmBodyMod.BODY_CONTENTS.get());
                if (c != null && bodyUuid.equals(c.bodyUuid()) && c.blackHoleActive()) {
                    ItemStack updated = body.copy();
                    updated.set(YsmBodyMod.BODY_CONTENTS.get(), c.withBlackHoleMode(newMode));
                    att.setEquippedBody(updated);
                    changed = true;
                }
            }
            Inventory inv = sp.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack st = inv.getItem(i);
                if (st.is(YsmBodyMod.BODY_SHELL.get())) {
                    BodyContents c = st.get(YsmBodyMod.BODY_CONTENTS.get());
                    if (c != null && bodyUuid.equals(c.bodyUuid()) && c.blackHoleActive()) {
                        st.set(YsmBodyMod.BODY_CONTENTS.get(), c.withBlackHoleMode(newMode));
                        changed = true;
                    }
                }
            }
            if (changed) {
                syncPlayerState(sp);
                sp.inventoryMenu.broadcastChanges();
            }
        }
        for (ServerLevel lvl : server.getAllLevels()) {
            for (Entity entity : lvl.getAllEntities()) {
                if (entity instanceof BodyEntity bodyEnt) {
                    ItemStack st = bodyEnt.getBodyStack().copy();
                    BodyContents c = st.get(YsmBodyMod.BODY_CONTENTS.get());
                    if (c != null && bodyUuid.equals(c.bodyUuid()) && c.blackHoleActive()) {
                        st.set(YsmBodyMod.BODY_CONTENTS.get(), c.withBlackHoleMode(newMode));
                        bodyEnt.setBodyStack(st);
                    }
                } else if (entity instanceof ArmorStand stand && stand.getPersistentData().contains("YsmBodyItem")) {
                    ItemStack st = ItemStack.parseOptional(lvl.registryAccess(), stand.getPersistentData().getCompound("YsmBodyItem"));
                    BodyContents c = st.get(YsmBodyMod.BODY_CONTENTS.get());
                    if (c != null && bodyUuid.equals(c.bodyUuid()) && c.blackHoleActive()) {
                        st.set(YsmBodyMod.BODY_CONTENTS.get(), c.withBlackHoleMode(newMode));
                        stand.getPersistentData().put("YsmBodyItem", st.save(lvl.registryAccess()));
                        String anim = stand.getPersistentData().getString("YsmStandAnim");
                        if (anim.isEmpty()) anim = "idle";
                        int frame = stand.getPersistentData().getInt("YsmStandFrame");
                        syncArmorStandToClients(stand, st, anim, frame);
                    }
                }
            }
        }
    }

    public static int getRandomCooldownForGear(ServerLevel level, int gear) {
        return switch (gear) {
            // Gear 1: 3 - 5 minutes (3600 - 6000 ticks)
            case 1 -> 3600 + level.random.nextInt(2401);
            // Gear 3: within 30 seconds (1 - 600 ticks)
            case 3 -> 1 + level.random.nextInt(600);
            // Gear 2: 30 seconds - 3 minutes (600 - 3600 ticks)
            default -> 600 + level.random.nextInt(3001);
        };
    }

    public static void syncLinkedRemoteEggAcrossServer(MinecraftServer server, RemoteEggData updatedData) {
        if (server == null || updatedData == null || !updatedData.isBound()) return;
        String targetUuid = updatedData.linkUuid();

        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            boolean playerChanged = false;

            // 1. Check player's currently equipped body's special accessory slot
            PlayerBodyAttachment att = sp.getData(YsmBodyMod.PLAYER_BODY);
            if (att.hasBody()) {
                ItemStack body = att.getEquippedBody();
                BodyContents contents = body.get(YsmBodyMod.BODY_CONTENTS.get());
                if (contents != null && !contents.specialSlot().isEmpty()
                        && contents.specialSlot().is(YsmBodyMod.REMOTE_VIBRATOR_EGG.get())) {
                    RemoteEggData cur = contents.specialSlot().get(YsmBodyMod.REMOTE_EGG_DATA.get());
                    if (cur != null && targetUuid.equals(cur.linkUuid())) {
                        ItemStack newEgg = contents.specialSlot().copy();
                        newEgg.set(YsmBodyMod.REMOTE_EGG_DATA.get(), updatedData);
                        ItemStack newBody = body.copy();
                        newBody.set(YsmBodyMod.BODY_CONTENTS.get(), contents.withSpecialSlot(newEgg));
                        att.setEquippedBody(newBody);
                        playerChanged = true;

                        // Always stop old BEE_LOOP instance immediately when power or gear changes
                        stopBuzzSoundAround(sp);
                        // If aphrodisiac was turned off, immediately clear permanent Climax II
                        if (!updatedData.aphrodisiac()) {
                            MobEffectInstance cInst = sp.getEffect(YsmBodyMod.CLIMAX_EFFECT);
                            if (cInst != null && cInst.getAmplifier() >= 1) {
                                sp.removeEffect(YsmBodyMod.CLIMAX_EFFECT);
                            }
                        }
                        // If turned off, clear active climax & reset cooldown immediately
                        if (!updatedData.enabled()) {
                            att.setClimaxCooldownTicks(-1);
                            att.setEggClimaxSustained(false);
                            sp.removeEffect(YsmBodyMod.CLIMAX_EFFECT);
                        }
                    }
                }
            }

            // 2. Check player's inventory (loose Remote Egg or BodyShell containing the Remote Egg)
            Inventory inv = sp.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack st = inv.getItem(i);
                if (updateEggInItemStack(st, targetUuid, updatedData)) {
                    playerChanged = true;
                }
            }
            if (updateEggInItemStack(sp.containerMenu.getCarried(), targetUuid, updatedData)) {
                playerChanged = true;
            }

            if (playerChanged) {
                syncPlayerState(sp);
                if (sp.containerMenu instanceof BodyStatusMenu bsm) {
                    bsm.refreshFromAttachment();
                    bsm.broadcastChanges();
                } else {
                    sp.inventoryMenu.broadcastChanges();
                }
            }
        }

        // 3. Also check dropped BodyEntity and ArmorStand entities in all loaded levels
        for (ServerLevel lvl : server.getAllLevels()) {
            for (Entity entity : lvl.getAllEntities()) {
                if (entity instanceof BodyEntity bodyEnt) {
                    ItemStack st = bodyEnt.getBodyStack().copy();
                    if (updateEggInItemStack(st, targetUuid, updatedData)) {
                        bodyEnt.setBodyStack(st);
                        if (!updatedData.enabled()) {
                            ClientboundStopSoundPacket stopPlayers = new ClientboundStopSoundPacket(
                                    SoundEvents.BEE_LOOP.getLocation(),
                                    SoundSource.PLAYERS
                            );
                            for (ServerPlayer listener : lvl.players()) {
                                if (listener.distanceToSqr(bodyEnt) <= 36.0) {
                                    listener.connection.send(stopPlayers);
                                }
                            }
                        }
                    }
                } else if (entity instanceof ArmorStand stand && stand.getPersistentData().contains("YsmBodyItem")) {
                    ItemStack st = ItemStack.parseOptional(lvl.registryAccess(), stand.getPersistentData().getCompound("YsmBodyItem"));
                    if (updateEggInItemStack(st, targetUuid, updatedData)) {
                        stand.getPersistentData().put("YsmBodyItem", st.save(lvl.registryAccess()));
                        String anim = stand.getPersistentData().getString("YsmStandAnim");
                        if (anim.isEmpty()) anim = "idle";
                        int frame = stand.getPersistentData().getInt("YsmStandFrame");
                        syncArmorStandToClients(stand, st, anim, frame);
                    }
                }
            }
        }
    }

    private static boolean updateEggInItemStack(ItemStack stack, String targetUuid, RemoteEggData updatedData) {
        if (stack == null || stack.isEmpty()) return false;
        if (stack.is(YsmBodyMod.REMOTE_VIBRATOR_EGG.get())) {
            RemoteEggData cur = stack.get(YsmBodyMod.REMOTE_EGG_DATA.get());
            if (cur != null && targetUuid.equals(cur.linkUuid())) {
                stack.set(YsmBodyMod.REMOTE_EGG_DATA.get(), updatedData);
                return true;
            }
        } else if (stack.is(YsmBodyMod.BODY_SHELL.get())) {
            BodyContents contents = stack.get(YsmBodyMod.BODY_CONTENTS.get());
            if (contents != null && !contents.specialSlot().isEmpty()
                    && contents.specialSlot().is(YsmBodyMod.REMOTE_VIBRATOR_EGG.get())) {
                RemoteEggData cur = contents.specialSlot().get(YsmBodyMod.REMOTE_EGG_DATA.get());
                if (cur != null && targetUuid.equals(cur.linkUuid())) {
                    ItemStack newEgg = contents.specialSlot().copy();
                    newEgg.set(YsmBodyMod.REMOTE_EGG_DATA.get(), updatedData);
                    stack.set(YsmBodyMod.BODY_CONTENTS.get(), contents.withSpecialSlot(newEgg));
                    return true;
                }
            }
        }
        return false;
    }

    public static void playBlackHoleAbsorbSound(ServerPlayer player) {
        // Wet, tight, erotic suction & slurp sound combination when a black-hole body sucks in a slime player
        player.level().playSound(null, player.blockPosition(), SoundEvents.HONEY_DRINK, SoundSource.PLAYERS, 1.25F, 1.15F);
        player.level().playSound(null, player.blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 1.15F, 1.38F);
        player.level().playSound(null, player.blockPosition(), SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.PLAYERS, 1.35F, 0.82F);
        player.level().playSound(null, player.blockPosition(), SoundEvents.POINTED_DRIPSTONE_DRIP_WATER, SoundSource.PLAYERS, 1.0F, 0.90F);
    }

    public static void playEnterBodySlimeSound(ServerPlayer player) {
        player.level().playSound(null, player.blockPosition(), SoundEvents.SLIME_ATTACK, SoundSource.PLAYERS, 1.0F, 1.35F);
        player.level().playSound(null, player.blockPosition(), SoundEvents.SLIME_JUMP, SoundSource.PLAYERS, 0.85F, 1.45F);
    }

    public static void playDetachBodySlimeSound(ServerPlayer player) {
        player.level().playSound(null, player.blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 1.1F, 0.72F);
        player.level().playSound(null, player.blockPosition(), SoundEvents.SLIME_BLOCK_BREAK, SoundSource.PLAYERS, 0.9F, 0.85F);
    }

    @SubscribeEvent
    public static void onRegisterBrewing(RegisterBrewingRecipesEvent event) {
        // Awkward Potion + Slime Ball -> Personality Excretion Potion
        event.getBuilder().addMix(Potions.AWKWARD, Items.SLIME_BALL, YsmBodyMod.PERSONALITY_EXCRETION_POTION);
        // Personality Excretion Potion + Fermented Spider Eye -> Prank Personality Excretion Potion (no blockage)
        event.getBuilder().addMix(YsmBodyMod.PERSONALITY_EXCRETION_POTION, Items.FERMENTED_SPIDER_EYE, YsmBodyMod.PRANK_EXCRETION_POTION);
        // Awkward Potion + Pink Dye -> Aphrodisiac Potion 1 (30s Climax I)
        event.getBuilder().addMix(Potions.AWKWARD, Items.PINK_DYE, YsmBodyMod.APHRODISIAC_POTION_1);
        // Aphrodisiac Potion 1 + Glowstone Dust -> Aphrodisiac Potion 2 (30s Climax II)
        event.getBuilder().addMix(YsmBodyMod.APHRODISIAC_POTION_1, Items.GLOWSTONE_DUST, YsmBodyMod.APHRODISIAC_POTION_2);
    }

    @SubscribeEvent
    public static void onExcretionEffectAdded(MobEffectEvent.Added event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        MobEffectInstance inst = event.getEffectInstance();
        if (inst != null && (inst.getEffect().equals(YsmBodyMod.EXCRETION_EFFECT) || inst.getEffect().equals(YsmBodyMod.PRANK_EXCRETION_EFFECT))) {
            if (cannotLeaveBody(player)) {
                player.sendSystemMessage(Component.translatable("message.ysmbody.excretion_cursed_ineffective").withStyle(ChatFormatting.DARK_PURPLE));
            }
        }
    }

    @SubscribeEvent
    public static void onFinishUseItem(LivingEntityUseItemEvent.Finish event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getItem().is(Items.MILK_BUCKET)) {
            RemoteEggData egg = getActiveEggData(player);
            if (egg != null) {
                int slowAmp = egg.clampedGear() - 1;
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, slowAmp, true, false, true));
            }
        }
    }

    @SubscribeEvent
    public static void onEffectRemoved(MobEffectEvent.Remove event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getEffect().equals(MobEffects.MOVEMENT_SLOWDOWN)) {
            RemoteEggData egg = getActiveEggData(player);
            if (egg != null) {
                int slowAmp = egg.clampedGear() - 1;
                player.server.execute(() -> {
                    RemoteEggData curEgg = getActiveEggData(player);
                    if (curEgg != null) {
                        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, curEgg.clampedGear() - 1, true, false, true));
                    }
                });
            }
        }
    }

    public static void enterBody(ServerPlayer player, ItemStack bodyStack) {
        if (bodyStack == null || bodyStack.isEmpty()) return;
        if (player.hasEffect(YsmBodyMod.BLOCKAGE_EFFECT)) {
            player.displayClientMessage(Component.translatable("message.ysmbody.blocked_enter").withStyle(ChatFormatting.RED), true);
            return;
        }
        PlayerBodyAttachment att = player.getData(YsmBodyMod.PLAYER_BODY);
        if (att.hasBody()) return;

        ItemStack bodySingle = bodyStack.copyWithCount(1);
        BodyContents contents = bodySingle.get(YsmBodyMod.BODY_CONTENTS.get());
        if (contents == null) {
            contents = BodyContents.createFresh("default", "-", "默认模型", player.getGameProfile().getName());
            bodySingle.set(YsmBodyMod.BODY_CONTENTS.get(), contents);
        }

        loadBodySlotsIntoPlayer(player, contents);
        att.setEquippedBody(bodySingle);
        applyBodyVisuals(player, contents);
        syncPlayerState(player);
        player.inventoryMenu.broadcastChanges();
        playEnterBodySlimeSound(player);
    }

    public static boolean detachBodyToWorldEntity(ServerPlayer player, Vec3 spawnPos) {
        return detachBodyInternal(player, spawnPos, false);
    }

    public static boolean forceExcreteBodyToWorldEntity(ServerPlayer player, Vec3 spawnPos) {
        return detachBodyInternal(player, spawnPos, false);
    }

    private static boolean detachBodyInternal(ServerPlayer player, Vec3 spawnPos, boolean ignoreCurse) {
        PlayerBodyAttachment att = player.getData(YsmBodyMod.PLAYER_BODY);
        ItemStack bodyStack = att.getEquippedBody();
        if (bodyStack.isEmpty()) return false;

        BodyContents contents = bodyStack.get(YsmBodyMod.BODY_CONTENTS.get());
        if (!ignoreCurse && (hasSoulBinding(player) || (contents != null && contents.bindingCursed()))) {
            return false;
        }

        att.setEquippedBody(ItemStack.EMPTY);
        att.setClimaxCooldownTicks(-1);

        if (contents == null) {
            contents = BodyContents.createFresh("default", "-", "默认模型", player.getGameProfile().getName());
        }

        Inventory inv = player.getInventory();
        List<ItemStack> savedSlots = new ArrayList<>(BodyContents.STORED_SIZE);
        for (int i = 0; i < 27; i++) {
            savedSlots.add(inv.getItem(9 + i).copy());
            inv.setItem(9 + i, ItemStack.EMPTY);
        }
        for (int i = 0; i < 4; i++) {
            savedSlots.add(inv.armor.get(i).copy());
            inv.armor.set(i, ItemStack.EMPTY);
        }
        // Slime can equip items in offhand, so leave player's offhand intact and store empty placeholder in slot 31
        savedSlots.add(ItemStack.EMPTY);

        // Preserve the body's special accessory slot item on the detached BodyStack
        ItemStack packedBody = bodyStack.copyWithCount(1);
        packedBody.set(YsmBodyMod.BODY_CONTENTS.get(), contents.withStoredSlots(savedSlots));

        applySlimeVisuals(player);
        syncPlayerState(player);
        player.inventoryMenu.broadcastChanges();
        playDetachBodySlimeSound(player);

        ServerLevel level = player.serverLevel();
        if (contents.hollowBody()) {
            // Remove hollow-body permanent debuffs immediately upon detaching
            player.removeEffect(MobEffects.WEAKNESS);
            player.removeEffect(MobEffects.DIG_SLOWDOWN);
            // Hollow body vanishes and drops normal stored items (brainwash cursed armor & fixed egg vanish and cannot be obtained)
            for (ItemStack slotItem : savedSlots) {
                if (!slotItem.isEmpty() && !HollowBodyEntity.isBrainwashArmor(slotItem)) {
                    ItemEntity drop = new ItemEntity(level, spawnPos.x, spawnPos.y + 0.5, spawnPos.z, slotItem.copy());
                    drop.setDefaultPickUpDelay();
                    level.addFreshEntity(drop);
                }
            }
            level.sendParticles(ParticleTypes.POOF, spawnPos.x, spawnPos.y + 0.9, spawnPos.z, 18, 0.35, 0.5, 0.35, 0.04);
            return true;
        }

        BodyEntity entity = new BodyEntity(YsmBodyMod.BODY_ENTITY.get(), level);
        entity.moveTo(spawnPos.x, spawnPos.y, spawnPos.z, player.getYRot(), 0.0F);
        entity.setBodyStack(packedBody);
        entity.setOwnerUUID(player.getUUID());
        level.addFreshEntity(entity);
        return true;
    }

    private static void loadBodySlotsIntoPlayer(ServerPlayer player, BodyContents contents) {
        Inventory inv = player.getInventory();
        List<ItemStack> stored = contents.storedSlots();
        for (int i = 0; i < 27; i++) {
            inv.setItem(9 + i, i < stored.size() ? stored.get(i).copy() : ItemStack.EMPTY);
        }
        for (int i = 0; i < 4; i++) {
            int idx = 27 + i;
            inv.armor.set(i, idx < stored.size() ? stored.get(idx).copy() : ItemStack.EMPTY);
        }
        ItemStack savedOffhand = 31 < stored.size() ? stored.get(31).copy() : ItemStack.EMPTY;
        if (!savedOffhand.isEmpty()) {
            if (inv.offhand.get(0).isEmpty()) {
                inv.offhand.set(0, savedOffhand);
            } else {
                inv.placeItemBackInInventory(savedOffhand);
            }
        }
    }

    public static void applyBodyVisuals(ServerPlayer player, BodyContents contents) {
        AttributeInstance scaleAttr = player.getAttribute(Attributes.SCALE);
        if (scaleAttr != null) {
            scaleAttr.removeModifier(SLIME_SCALE_ID);
        }
        player.refreshDisplayName();
        player.refreshTabListName();
        YsmBridge.applyModelToPlayer(player, contents.modelId(), contents.textureId());
    }

    public static void applySlimeVisuals(ServerPlayer player) {
        AttributeInstance scaleAttr = player.getAttribute(Attributes.SCALE);
        if (scaleAttr != null && !scaleAttr.hasModifier(SLIME_SCALE_ID)) {
            scaleAttr.addTransientModifier(new AttributeModifier(SLIME_SCALE_ID, -0.62, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        player.refreshDisplayName();
        player.refreshTabListName();
    }

    public static void syncPlayerState(ServerPlayer player) {
        PlayerBodyAttachment att = player.getData(YsmBodyMod.PLAYER_BODY);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                player,
                new SyncBodyStatePayload(player.getId(), att.getEquippedBody())
        );
    }

    public static void syncShopState(ServerPlayer player) {
        ShopSavedData shop = ShopSavedData.get(player.serverLevel());
        PacketDistributor.sendToPlayer(player, new SyncShopStatePayload(
                shop.getPriceForPlayer(player.getUUID()),
                !shop.hasClaimedFree(player.getUUID()),
                shop.getPurchasedOwners()
        ));
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        PlayerBodyAttachment att = player.getData(YsmBodyMod.PLAYER_BODY);
        ServerLevel srvLevel = player.serverLevel();

        // Handle Personality Excretion Potion countdown (5s Blindness + Nausea -> eject uncursed body + 15s Blockage buff)
        MobEffectInstance excretionInst = player.getEffect(YsmBodyMod.EXCRETION_EFFECT);
        if (excretionInst != null) {
            att.setExcretionActive(true);
            att.setExcretionLastDuration(excretionInst.getDuration());
        } else if (att.isExcretionActive()) {
            boolean completedNaturally = att.getExcretionLastDuration() <= 2;
            att.setExcretionActive(false);
            att.setExcretionLastDuration(0);
            if (completedNaturally && att.hasBody() && !cannotLeaveBody(player)) {
                if (detachBodyToWorldEntity(player, player.position())) {
                    player.addEffect(new MobEffectInstance(YsmBodyMod.BLOCKAGE_EFFECT, 300, 0));
                }
            }
        }

        // Handle Prank Personality Excretion Potion countdown (same as above, NO Blockage buff)
        MobEffectInstance prankInst = player.getEffect(YsmBodyMod.PRANK_EXCRETION_EFFECT);
        if (prankInst != null) {
            att.setPrankExcretionActive(true);
            att.setPrankExcretionLastDuration(prankInst.getDuration());
        } else if (att.isPrankExcretionActive()) {
            boolean completedNaturally = att.getPrankExcretionLastDuration() <= 2;
            att.setPrankExcretionActive(false);
            att.setPrankExcretionLastDuration(0);
            if (completedNaturally && att.hasBody() && !cannotLeaveBody(player)) {
                detachBodyToWorldEntity(player, player.position());
            }
        }

        // Permanent Weakness V (amp 4) and Mining Fatigue V (amp 4) while wearing a Hollow Body
        if (isWearingHollowBody(player)) {
            MobEffectInstance weak = player.getEffect(MobEffects.WEAKNESS);
            if (weak == null || weak.getAmplifier() < 4 || weak.getDuration() <= 10) {
                player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 4, true, false, true));
            }
            MobEffectInstance fatigue = player.getEffect(MobEffects.DIG_SLOWDOWN);
            if (fatigue == null || fatigue.getAmplifier() < 4 || fatigue.getDuration() <= 10) {
                player.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 40, 4, true, false, true));
            }
        }
        // 洗脑员高跟鞋: 不可疾跑 + 跳跃高度上限为 0.5 格
        boolean wearingHeels = HollowBodyEntity.isBrainwashBoots(player.getItemBySlot(EquipmentSlot.FEET));
        if (wearingHeels) {
            if (player.isSprinting()) {
                player.setSprinting(false);
            }
        }
        AttributeInstance heelsJumpAttr = player.getAttribute(Attributes.JUMP_STRENGTH);
        if (heelsJumpAttr != null) {
            if (wearingHeels) {
                if (!heelsJumpAttr.hasModifier(HEELS_JUMP_ID)) {
                    heelsJumpAttr.addTransientModifier(new AttributeModifier(HEELS_JUMP_ID, -0.4086, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                }
            } else if (heelsJumpAttr.hasModifier(HEELS_JUMP_ID)) {
                heelsJumpAttr.removeModifier(HEELS_JUMP_ID);
            }
        }

        RemoteEggData activeEgg = getActiveEggData(player);
        int charmLevel = getEquippedCharmLevel(player);
        MobEffectInstance climaxInst = player.getEffect(YsmBodyMod.CLIMAX_EFFECT);

        // Req 3: 10-second (200 ticks) post-climax refractory cooldown after every climax ends
        int immunityTicks = att.getPostClimaxImmunityTicks();
        if (immunityTicks > 0) {
            att.setPostClimaxImmunityTicks(immunityTicks - 1);
            if (climaxInst != null) {
                player.removeEffect(YsmBodyMod.CLIMAX_EFFECT);
                climaxInst = null;
            }
        } else if (immunityTicks == -1 && climaxInst == null) {
            // Climax just ended -> start 10-second (200 ticks) post-climax cooldown!
            att.setPostClimaxImmunityTicks(200);
            immunityTicks = 200;
        }
        boolean inPostClimaxCooldown = att.getPostClimaxImmunityTicks() > 0;

        // 1. Handle Aphrodisiac Charm (催情符): immediately grant & sustain Climax I/II while equipped (outside 10s post-climax cooldown); remove immediately when unequipped
        if (charmLevel > 0 && !inPostClimaxCooldown) {
            int targetAmp = charmLevel - 1;
            att.setCharmClimaxActive(true);
            if (climaxInst == null || climaxInst.getAmplifier() != targetAmp || climaxInst.getDuration() <= 40) {
                if (climaxInst != null && climaxInst.getAmplifier() != targetAmp) {
                    player.removeEffect(YsmBodyMod.CLIMAX_EFFECT);
                }
                player.addEffect(new MobEffectInstance(YsmBodyMod.CLIMAX_EFFECT, 400, targetAmp, false, true, true));
                climaxInst = player.getEffect(YsmBodyMod.CLIMAX_EFFECT);
            }
        } else if (att.isCharmClimaxActive()) {
            att.setCharmClimaxActive(false);
            if (climaxInst != null) {
                player.removeEffect(YsmBodyMod.CLIMAX_EFFECT);
                climaxInst = null;
            }
        }

        // 2. If egg was unequipped or turned off while under sustained Gear 3 / Remote Aphrodisiac mode, clear sustained climax
        if (climaxInst != null && activeEgg == null && charmLevel == 0 && att.isEggClimaxSustained()) {
            att.setEggClimaxSustained(false);
            player.removeEffect(YsmBodyMod.CLIMAX_EFFECT);
            climaxInst = null;
        }

        // 3. Remote Egg Aphrodisiac Mode / Gear 3 sustained climax (ONLY sustained while egg is active and mode/gear is on!)
        if (activeEgg != null && activeEgg.aphrodisiac() && climaxInst != null) {
            att.setEggClimaxSustained(true);
            if (climaxInst.getAmplifier() < 1 || climaxInst.getDuration() <= 40) {
                player.addEffect(new MobEffectInstance(YsmBodyMod.CLIMAX_EFFECT, 400, 1, false, true, true));
                climaxInst = player.getEffect(YsmBodyMod.CLIMAX_EFFECT);
            }
        } else if (activeEgg != null && activeEgg.clampedGear() == 3 && climaxInst != null) {
            att.setEggClimaxSustained(true);
            if (climaxInst.getDuration() <= 40) {
                player.addEffect(new MobEffectInstance(YsmBodyMod.CLIMAX_EFFECT, 400, climaxInst.getAmplifier(), false, true, true));
                climaxInst = player.getEffect(YsmBodyMod.CLIMAX_EFFECT);
            }
        } else if (att.isEggClimaxSustained()) {
            att.setEggClimaxSustained(false);
            if (climaxInst != null && charmLevel == 0) {
                player.removeEffect(YsmBodyMod.CLIMAX_EFFECT);
                climaxInst = null;
            }
        }

        if (player.isSpectator() && climaxInst != null) {
            player.removeEffect(YsmBodyMod.CLIMAX_EFFECT);
            climaxInst = null;
        }
        boolean isClimaxing = climaxInst != null && !player.isSpectator();
        boolean isClimaxLevel2 = climaxInst != null && climaxInst.getAmplifier() >= 1;
        if (isClimaxing) {
            // Sentinel -1 indicates climax is currently active so ending triggers the 10s cooldown
            att.setPostClimaxImmunityTicks(-1);
        }

        // 4. Forced sneaking during BOTH Climax I and Climax II
        if (isClimaxing && !player.isShiftKeyDown()) {
            player.setShiftKeyDown(true);
        }

        // 5. Movement speed control:
        //    - Climax II (amplifier >= 1): completely immobilized (-100% speed)
        //    - Climax I  (amplifier == 0): Slowness III movement speed (-45% speed, matching vanilla Slowness III)
        AttributeInstance moveSpeedAttr = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (moveSpeedAttr != null) {
            if (isClimaxLevel2) {
                if (moveSpeedAttr.hasModifier(CLIMAX1_SLOW_ID)) {
                    moveSpeedAttr.removeModifier(CLIMAX1_SLOW_ID);
                }
                if (!moveSpeedAttr.hasModifier(CLIMAX_IMMOBILIZE_ID)) {
                    moveSpeedAttr.addTransientModifier(new AttributeModifier(CLIMAX_IMMOBILIZE_ID, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                }
                Vec3 vel = player.getDeltaMovement();
                if (vel.x != 0.0 || vel.z != 0.0) {
                    player.setDeltaMovement(0.0, vel.y, 0.0);
                    player.hurtMarked = true;
                }
            } else if (isClimaxing) {
                if (moveSpeedAttr.hasModifier(CLIMAX_IMMOBILIZE_ID)) {
                    moveSpeedAttr.removeModifier(CLIMAX_IMMOBILIZE_ID);
                }
                if (!moveSpeedAttr.hasModifier(CLIMAX1_SLOW_ID)) {
                    moveSpeedAttr.addTransientModifier(new AttributeModifier(CLIMAX1_SLOW_ID, -0.45, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                }
            } else {
                if (moveSpeedAttr.hasModifier(CLIMAX_IMMOBILIZE_ID)) {
                    moveSpeedAttr.removeModifier(CLIMAX_IMMOBILIZE_ID);
                }
                if (moveSpeedAttr.hasModifier(CLIMAX1_SLOW_ID)) {
                    moveSpeedAttr.removeModifier(CLIMAX1_SLOW_ID);
                }
            }
        }

        // Climax jump height capped to ~0.1 blocks (default JUMP_STRENGTH 0.42 * 0.215 = 0.0903 -> ~0.10 block peak)
        AttributeInstance jumpAttr = player.getAttribute(Attributes.JUMP_STRENGTH);
        if (jumpAttr != null) {
            if (isClimaxing) {
                if (!jumpAttr.hasModifier(CLIMAX_JUMP_ID)) {
                    jumpAttr.addTransientModifier(new AttributeModifier(CLIMAX_JUMP_ID, -0.785, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                }
            } else if (jumpAttr.hasModifier(CLIMAX_JUMP_ID)) {
                jumpAttr.removeModifier(CLIMAX_JUMP_ID);
            }
        }

        // Handle Climax I & Climax II particles and crotch water drip sound
        if (isClimaxing) {
            double crotchY = player.getY() + (player.isShiftKeyDown() ? 0.56 : 0.72);
            int dropCount = isClimaxLevel2 ? 8 : 4;
            int dripSoundInterval = isClimaxLevel2 ? 4 : 7;
            float dripSoundVol = isClimaxLevel2 ? 1.0F : 0.75F;

            srvLevel.sendParticles(
                    ParticleTypes.FALLING_DRIPSTONE_WATER,
                    player.getX(), crotchY, player.getZ(),
                    dropCount, 0.16, 0.02, 0.16, 0.0
            );
            if (player.tickCount % dripSoundInterval == 0) {
                srvLevel.playSound(
                        null,
                        player.getX(), crotchY, player.getZ(),
                        SoundEvents.POINTED_DRIPSTONE_DRIP_WATER,
                        SoundSource.PLAYERS,
                        dripSoundVol,
                        0.95F + srvLevel.random.nextFloat() * 0.25F
                );
            }
            if (isClimaxLevel2) {
                // Continuous abundant heart particles around head & body during Climax II
                srvLevel.sendParticles(
                        ParticleTypes.HEART,
                        player.getX(), player.getY() + player.getBbHeight() + 0.35, player.getZ(),
                        4, 0.42, 0.25, 0.42, 0.03
                );
            } else if (player.tickCount % 3 == 0) {
                srvLevel.sendParticles(
                        ParticleTypes.HEART,
                        player.getX(), player.getY() + player.getBbHeight() + 0.35, player.getZ(),
                        2, 0.28, 0.18, 0.28, 0.02
                );
            }
        }

        // Handle active Vibrator Egg / Remote Vibrator Egg equipped in current body's special accessory slot
        if (activeEgg != null) {
            int gear = activeEgg.clampedGear();
            int slowAmp = gear - 1; // Gear 1 -> Slowness I (0), Gear 2 -> Slowness II (1), Gear 3 -> Slowness III (2)

            MobEffectInstance slow = player.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
            if (slow == null || slow.getAmplifier() != slowAmp || slow.getDuration() <= 10) {
                if (slow != null && slow.getAmplifier() != slowAmp) {
                    player.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
                }
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, slowAmp, true, false, true));
            }

            double crotchY = player.getY() + (player.isShiftKeyDown() ? 0.56 : 0.72);

            // Multiplayer proximity buzzing: nearby players within 6.5 blocks hear 3D positional buzzing from the wearer's crotch position (closer = clearer, strictly capped below wearer's own volume)
            if (player.tickCount % 14 == 0) {
                float wearerVol = getWearerBuzzVolume(gear);
                float buzzPitch = 0.45F;
                double maxHearDist = 6.5;
                long seed = srvLevel.random.nextLong();
                for (ServerPlayer listener : srvLevel.players()) {
                    if (listener != player && listener.level() == srvLevel) {
                        double dist = listener.distanceTo(player);
                        if (dist <= maxHearDist) {
                            float proximity = Math.max(0.18F, 1.0F - (float) (dist / maxHearDist));
                            // Scale 3D world volume cleanly while capping strictly below wearer's own perceived volume
                            float base3dVol = switch (gear) {
                                case 1 -> 0.16F;
                                case 3 -> 0.42F;
                                default -> 0.28F;
                            };
                            float nearbyVol = Math.min(wearerVol * 0.95F, base3dVol * proximity);
                            // Ensure audible 3D volume floor so OpenAL doesn't cull it while still staying below wearerVol
                            nearbyVol = Math.min(wearerVol * 0.95F, Math.max(nearbyVol, wearerVol * 0.55F * proximity));
                            listener.connection.send(new ClientboundSoundPacket(
                                    BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.BEE_LOOP),
                                    SoundSource.PLAYERS,
                                    player.getX(),
                                    crotchY,
                                    player.getZ(),
                                    nearbyVol,
                                    buzzPitch,
                                    seed
                            ));
                        }
                    }
                }
            }

            // Normal crotch drip particle & sound scaled by gear when not climaxing
            if (!isClimaxing) {
                int dripParticleInterval = (gear == 1) ? 16 : (gear == 3 ? 5 : 10);
                int dripSoundInterval = (gear == 1) ? 42 : (gear == 3 ? 16 : 28);
                float dripSoundVol = (gear == 1) ? 0.24F : (gear == 3 ? 0.45F : 0.32F);

                if (player.tickCount % dripParticleInterval == 0) {
                    srvLevel.sendParticles(
                            ParticleTypes.FALLING_DRIPSTONE_WATER,
                            player.getX(), crotchY, player.getZ(),
                            1, 0.05, 0.01, 0.05, 0.0
                    );
                }
                if (player.tickCount % dripSoundInterval == 0) {
                    srvLevel.playSound(
                            null,
                            player.getX(), crotchY, player.getZ(),
                            SoundEvents.POINTED_DRIPSTONE_DRIP_WATER,
                            SoundSource.PLAYERS,
                            dripSoundVol,
                            1.05F + srvLevel.random.nextFloat() * 0.2F
                    );
                }
            }

            // Climax trigger timer scaled by gear (paused during the 10s post-climax cooldown)
            if (!inPostClimaxCooldown && !isClimaxing) {
                int cd = att.getClimaxCooldownTicks();
                int maxCdForGear = (gear == 1) ? 6000 : (gear == 3 ? 600 : 3600);
                if (cd < 0 || cd > maxCdForGear) {
                    att.setClimaxCooldownTicks(getRandomCooldownForGear(srvLevel, gear));
                } else if (cd == 0) {
                    int amp = activeEgg.aphrodisiac() ? 1 : 0;
                    boolean sustained = activeEgg.aphrodisiac() || gear == 3;
                    int dur = sustained ? 400 : 200;
                    att.setEggClimaxSustained(sustained);
                    player.addEffect(new MobEffectInstance(YsmBodyMod.CLIMAX_EFFECT, dur, amp, false, true, true));
                    att.setClimaxCooldownTicks(getRandomCooldownForGear(srvLevel, gear));
                } else {
                    att.setClimaxCooldownTicks(cd - 1);
                }
            }
        } else {
            if (att.getClimaxCooldownTicks() != -1) {
                att.setClimaxCooldownTicks(-1);
                stopBuzzSoundAround(player);
            }
        }

        if (player.onGround() && player.getY() > player.level().getMinBuildHeight() + 2) {
            BlockPos below = player.blockPosition().below();
            if (!player.level().getBlockState(below).isAir()) {
                att.updateSafePos(player.blockPosition(), player.level().dimension().location().toString());
            }
        }

        if (att.hasBody()) {
            BodyContents worn = att.getEquippedBody().get(YsmBodyMod.BODY_CONTENTS.get());
            if (worn != null) {
                String srvModel = YsmBridge.getServerPlayerYsmModelId(player);
                String srvTex = YsmBridge.getServerPlayerYsmTextureId(player);
                String expectedTex = YsmBridge.normalizeTextureId(worn.textureId());
                if ((!srvModel.isEmpty() && !srvModel.equals(worn.modelId()))
                        || (!expectedTex.isEmpty() && !expectedTex.equals(srvTex))) {
                    YsmBridge.applyModelToPlayer(player, worn.modelId(), worn.textureId());
                }
            }
        } else {
            String srvModel = YsmBridge.getServerPlayerYsmModelId(player);
            if (!srvModel.isEmpty() && !"default".equals(srvModel)) {
                YsmBridge.applyModelToPlayer(player, "default", "-");
            }
            applySlimeVisuals(player);
            Inventory inv = player.getInventory();
            boolean ejectedAny = false;
            for (int i = 9; i < 36; i++) {
                ItemStack s = inv.getItem(i);
                if (!s.isEmpty()) {
                    inv.setItem(i, ItemStack.EMPTY);
                    player.drop(s, false);
                    ejectedAny = true;
                }
            }
            for (int i = 0; i < 4; i++) {
                ItemStack s = inv.armor.get(i);
                if (!s.isEmpty()) {
                    inv.armor.set(i, ItemStack.EMPTY);
                    player.drop(s, false);
                    ejectedAny = true;
                }
            }
            // Slime form is allowed to equip items in the offhand slot (slot 40)
            if (ejectedAny) {
                player.displayClientMessage(Component.translatable("message.ysmbody.slime_no_bag").withStyle(ChatFormatting.RED), true);
            }
            handleBlackHoleAttraction(player);
        }
    }

    private static double getRadiusForBlackHoleMode(int mode) {
        return switch (mode) {
            case 1, 2 -> 5.0;
            case 3, 4 -> 10.0;
            case 5 -> 20.0;
            default -> 0.0;
        };
    }

    private static int getBlackHoleModeFromStack(ItemStack stack) {
        if (stack == null || !stack.is(YsmBodyMod.BODY_SHELL.get())) return 0;
        BodyContents contents = stack.get(YsmBodyMod.BODY_CONTENTS.get());
        return contents != null ? contents.blackHoleMode() : 0;
    }

    private static void handleBlackHoleAttraction(ServerPlayer player) {
        if (!player.isAlive() || player.isDeadOrDying() || player.isSpectator()) {
            return;
        }
        PlayerBodyAttachment att = player.getData(YsmBodyMod.PLAYER_BODY);
        if (att.hasBody() || player.hasEffect(YsmBodyMod.BLOCKAGE_EFFECT)) {
            return;
        }

        ServerLevel level = player.serverLevel();
        double maxScanRadius = 20.5;
        AABB searchBox = player.getBoundingBox().inflate(maxScanRadius);

        Entity nearestTarget = null;
        int nearestMode = 0;
        double nearestDistSq = Double.MAX_VALUE;

        for (BodyEntity bodyEntity : level.getEntitiesOfClass(BodyEntity.class, searchBox)) {
            if (bodyEntity.isAlive()) {
                int mode = getBlackHoleModeFromStack(bodyEntity.getBodyStack());
                if (mode > 0) {
                    double r = getRadiusForBlackHoleMode(mode);
                    double dSq = bodyEntity.distanceToSqr(player);
                    if (dSq <= r * r && dSq < nearestDistSq) {
                        nearestDistSq = dSq;
                        nearestTarget = bodyEntity;
                        nearestMode = mode;
                    }
                }
            }
        }

        for (ArmorStand stand : level.getEntitiesOfClass(ArmorStand.class, searchBox)) {
            if (stand.isAlive() && stand.getPersistentData().contains("YsmBodyItem")) {
                ItemStack body = ItemStack.parseOptional(level.registryAccess(), stand.getPersistentData().getCompound("YsmBodyItem"));
                int mode = getBlackHoleModeFromStack(body);
                if (mode > 0) {
                    double r = getRadiusForBlackHoleMode(mode);
                    double dSq = stand.distanceToSqr(player);
                    if (dSq <= r * r && dSq < nearestDistSq) {
                        nearestDistSq = dSq;
                        nearestTarget = stand;
                        nearestMode = mode;
                    }
                }
            }
        }

        for (ItemEntity itemEntity : level.getEntitiesOfClass(ItemEntity.class, searchBox)) {
            if (itemEntity.isAlive()) {
                int mode = getBlackHoleModeFromStack(itemEntity.getItem());
                if (mode > 0) {
                    // Prevent black-hole/gravity body item entities from despawning
                    itemEntity.setUnlimitedLifetime();
                    double r = getRadiusForBlackHoleMode(mode);
                    double dSq = itemEntity.distanceToSqr(player);
                    if (dSq <= r * r && dSq < nearestDistSq) {
                        nearestDistSq = dSq;
                        nearestTarget = itemEntity;
                        nearestMode = mode;
                    }
                }
            }
        }

        for (HollowBodyEntity hollow : level.getEntitiesOfClass(HollowBodyEntity.class, searchBox)) {
            if (hollow.isAlive() && hollow.isBlackHoleActive() && !hollow.getBodyStack().isEmpty()) {
                // Hollow Body uses Mode 1: Small-Range Gravity (R=5.0 blocks)
                double r = 5.0;
                double dSq = hollow.distanceToSqr(player);
                if (dSq <= r * r && dSq < nearestDistSq) {
                    nearestDistSq = dSq;
                    nearestTarget = hollow;
                    nearestMode = 1;
                }
            }
        }

        if (nearestTarget == null || nearestMode <= 0) return;

        // Mode 1: Small Gravity (R=5.0), Mode 2: Small Black Hole (R=5.0), Mode 3: Large Gravity (R=10.0), Mode 4: Large Black Hole (R=10.0), Mode 5: Mega Black Hole (R=20.0)
        boolean isStrongSuction = (nearestMode == 2 || nearestMode == 4 || nearestMode == 5);
        double pullRadius = getRadiusForBlackHoleMode(nearestMode);
        double enterRadius = isStrongSuction ? 1.25 : 1.05;

        Vec3 targetPos = nearestTarget.position().add(0.0, Math.max(0.2, nearestTarget.getBbHeight() * 0.4), 0.0);
        Vec3 diff = targetPos.subtract(player.position());
        double dist = diff.length();
        if (dist > pullRadius) return;

        if (dist <= enterRadius) {
            boolean absorbed = false;
            if (nearestTarget instanceof BodyEntity bodyEntity) {
                ItemStack stack = bodyEntity.getBodyStack().copy();
                bodyEntity.discard();
                enterBody(player, stack);
                absorbed = true;
            } else if (nearestTarget instanceof ArmorStand stand) {
                ItemStack body = ItemStack.parseOptional(level.registryAccess(), stand.getPersistentData().getCompound("YsmBodyItem"));
                stand.getPersistentData().remove("YsmBodyItem");
                stand.getPersistentData().remove("YsmStandAnim");
                stand.getPersistentData().remove("YsmStandFrame");
                stand.setCustomName(null);
                stand.setCustomNameVisible(false);
                syncArmorStandToClients(stand, ItemStack.EMPTY, "idle", 0);
                if (!body.isEmpty()) {
                    enterBody(player, body);
                    absorbed = true;
                }
            } else if (nearestTarget instanceof ItemEntity itemEntity) {
                ItemStack stack = itemEntity.getItem().copyWithCount(1);
                itemEntity.getItem().shrink(1);
                if (itemEntity.getItem().isEmpty()) {
                    itemEntity.discard();
                }
                enterBody(player, stack);
                absorbed = true;
            } else if (nearestTarget instanceof HollowBodyEntity hollow) {
                hollow.setBlackHoleActive(false);
                ItemStack stack = hollow.getBodyStack().copy();
                BodyContents c = stack.get(YsmBodyMod.BODY_CONTENTS.get());
                if (c != null) {
                    String mId = c.modelId();
                    String tId = c.textureId();
                    String dName = c.modelDisplayName();
                    if ("default".equals(mId)) {
                        YsmModelCatalog.ModelEntry picked = YsmModelCatalog.pickRandomModel(level);
                        mId = picked.modelId();
                        tId = picked.textureId();
                        dName = mId;
                    }
                    BodyContents updatedContents = BodyContents.createFresh(mId, tId, dName, c.buyerName())
                            .withStoredSlots(c.storedSlots())
                            .withSpecialSlot(c.specialSlot())
                            .withBlackHoleMode(0)
                            .withHollowBody(true);
                    stack.set(YsmBodyMod.BODY_CONTENTS.get(), updatedContents);
                }
                hollow.discard();
                enterBody(player, stack);
                boolean hasBrainwashChest = HollowBodyEntity.isBrainwashChestplate(player.getItemBySlot(EquipmentSlot.CHEST));
                boolean hasBrainwashLegs = HollowBodyEntity.isBrainwashLeggings(player.getItemBySlot(EquipmentSlot.LEGS));
                int climaxDur = hasBrainwashChest ? 600 : 300;
                int soulBindDur = hasBrainwashChest ? 1200 : 600;
                int climaxAmp = hasBrainwashLegs ? 1 : 0;
                player.addEffect(new MobEffectInstance(YsmBodyMod.CLIMAX_EFFECT, climaxDur, climaxAmp, false, true, true));
                player.addEffect(new MobEffectInstance(YsmBodyMod.SOUL_BINDING_EFFECT, soulBindDur, 0, false, true, true));
                player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 4, true, false, true));
                player.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 40, 4, true, false, true));
                absorbed = true;
            }
            if (absorbed) {
                playBlackHoleAbsorbSound(player);
            }
            return;
        }

        Vec3 dir = diff.normalize();
        if (!isStrongSuction) {
            // Mode 1 & Mode 3 (引力): slow, gentle pull
            double pullStrength = 0.055 + (1.0 - Math.min(dist / pullRadius, 1.0)) * 0.055;
            Vec3 newMotion = player.getDeltaMovement().scale(0.82).add(dir.scale(pullStrength));
            player.setDeltaMovement(newMotion);
        } else {
            // Mode 2 & Mode 4 (黑洞吸力): strong suction
            double pullStrength = 0.25 + (1.0 - Math.min(dist / pullRadius, 1.0)) * 0.45;
            Vec3 newMotion = player.getDeltaMovement().scale(0.6).add(dir.scale(pullStrength));
            player.setDeltaMovement(newMotion);
        }
        player.hurtMarked = true;
        player.fallDistance = 0.0F;
    }


    private static final ThreadLocal<Boolean> UPGRADING_CLIMAX_GUARD = ThreadLocal.withInitial(() -> false);

    @SubscribeEvent
    public static void onBrainwashLeggingsClimaxUpgrade(MobEffectEvent.Added event) {
        if (UPGRADING_CLIMAX_GUARD.get()) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!isWearingHollowBody(player)) return;
        if (!HollowBodyEntity.isBrainwashLeggings(player.getItemBySlot(EquipmentSlot.LEGS))) return;
        MobEffectInstance inst = event.getEffectInstance();
        if (inst == null || !inst.is(YsmBodyMod.CLIMAX_EFFECT) || inst.getAmplifier() != 0) return;
        UPGRADING_CLIMAX_GUARD.set(true);
        try {
            player.addEffect(new MobEffectInstance(
                    YsmBodyMod.CLIMAX_EFFECT,
                    inst.getDuration(),
                    1,
                    inst.isAmbient(),
                    inst.isVisible(),
                    inst.showIcon()
            ));
        } finally {
            UPGRADING_CLIMAX_GUARD.set(false);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onServerChat(ServerChatEvent event) {
        ServerPlayer player = event.getPlayer();
        if (player == null) return;
        if (player.hasEffect(YsmBodyMod.CLIMAX_EFFECT)) {
            String raw = event.getRawText();
            int len = (raw == null) ? 1 : Math.max(1, raw.codePointCount(0, raw.length()));
            String transformed = buildClimaxMoanText(player.getRandom(), len);
            event.setCanceled(true);
            PlayerChatMessage sysMsg = PlayerChatMessage.system(transformed);
            player.server.getPlayerList().broadcastChatMessage(sysMsg, player, ChatType.bind(ChatType.CHAT, player));
        } else if (hasLewdSpeech(player)) {
            String transformed = LewdSpeechData.getRandomLine(player.getRandom());
            event.setCanceled(true);
            PlayerChatMessage sysMsg = PlayerChatMessage.system(transformed);
            player.server.getPlayerList().broadcastChatMessage(sysMsg, player, ChatType.bind(ChatType.CHAT, player));
        }
    }

    public static String buildClimaxMoanText(net.minecraft.util.RandomSource random, int originalLen) {
        int targetLen = Math.max(4, originalLen + 3);
        StringBuilder sb = new StringBuilder();
        int remaining = targetLen;
        while (remaining > 0) {
            boolean typeA = random.nextBoolean();
            // Decide segment length (minimum 3 chars so e.g. "嗯嗯♡" or "齁哦♡" has body + '♡')
            int segLen;
            if (remaining <= 7) {
                segLen = remaining;
            } else {
                int maxSeg = Math.min(8, remaining - 3);
                segLen = 4 + random.nextInt(Math.max(1, maxSeg - 3));
            }
            if (typeA && segLen >= 3) {
                sb.append("齁");
                sb.append("哦".repeat(segLen - 2));
                sb.append("♡");
            } else if (segLen >= 2) {
                sb.append("嗯".repeat(segLen - 1));
                sb.append("♡");
            } else {
                sb.append("♡");
            }
            remaining -= segLen;
        }
        return sb.toString();
    }

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlayerBodyAttachment att = player.getData(YsmBodyMod.PLAYER_BODY);
            if (att.hasBody()) {
                BodyContents contents = att.getEquippedBody().get(YsmBodyMod.BODY_CONTENTS.get());
                if (contents != null) applyBodyVisuals(player, contents);
            } else {
                applySlimeVisuals(player);
            }
            syncPlayerState(player);
            syncShopState(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlayerBodyAttachment att = player.getData(YsmBodyMod.PLAYER_BODY);
            if (att.hasBody()) {
                BodyContents contents = att.getEquippedBody().get(YsmBodyMod.BODY_CONTENTS.get());
                if (contents != null) applyBodyVisuals(player, contents);
            } else {
                applySlimeVisuals(player);
            }
            syncPlayerState(player);
        }
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof ServerPlayer target && event.getEntity() instanceof ServerPlayer viewer) {
            PlayerBodyAttachment att = target.getData(YsmBodyMod.PLAYER_BODY);
            PacketDistributor.sendToPlayer(
                    viewer,
                    new SyncBodyStatePayload(target.getId(), att.getEquippedBody())
            );
        }
    }

    @SubscribeEvent
    public static void onNameFormat(PlayerEvent.NameFormat event) {
        Player player = event.getEntity();
        PlayerBodyAttachment att = player.getData(YsmBodyMod.PLAYER_BODY);
        if (att.hasBody()) {
            BodyContents contents = att.getEquippedBody().get(YsmBodyMod.BODY_CONTENTS.get());
            if (contents != null) {
                event.setDisplayname(Component.literal(contents.getEffectiveOverheadName()));
                return;
            }
        }
        event.setDisplayname(Component.literal(player.getGameProfile().getName()));
    }

    @SubscribeEvent
    public static void onTabListNameFormat(PlayerEvent.TabListNameFormat event) {
        Player player = event.getEntity();
        PlayerBodyAttachment att = player.getData(YsmBodyMod.PLAYER_BODY);
        if (att.hasBody()) {
            BodyContents contents = att.getEquippedBody().get(YsmBodyMod.BODY_CONTENTS.get());
            if (contents != null) {
                event.setDisplayName(Component.literal(contents.getEffectiveOverheadName()));
                return;
            }
        }
        event.setDisplayName(Component.literal(player.getGameProfile().getName()));
    }

    @SubscribeEvent
    public static void onAnvilUpdate(AnvilUpdateEvent event) {
        ItemStack left = event.getLeft();
        if (left.is(YsmBodyMod.BODY_SHELL.get()) && event.getRight().isEmpty()) {
            String newName = event.getName();
            BodyContents contents = left.get(YsmBodyMod.BODY_CONTENTS.get());
            if (contents != null && newName != null && !newName.isBlank()) {
                ItemStack out = left.copy();
                BodyContents updated = contents.withCustomName(newName);
                out.set(YsmBodyMod.BODY_CONTENTS.get(), updated);
                out.set(DataComponents.CUSTOM_NAME, Component.literal(newName).withStyle(ChatFormatting.AQUA));
                event.setOutput(out);
                event.setCost(1);
                event.setMaterialCost(0);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onInteractArmorStandSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        if (!(event.getTarget() instanceof ArmorStand stand)) return;
        if (event.getLevel().isClientSide) return;
        if (handleArmorStandServer(event.getEntity(), stand, event.getHand())) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onInteractArmorStandGeneral(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof ArmorStand stand)) return;
        if (event.getLevel().isClientSide) return;
        if (handleArmorStandServer(event.getEntity(), stand, event.getHand())) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    private static boolean handleArmorStandServer(Player player, ArmorStand stand, InteractionHand hand) {
        if (!(player instanceof ServerPlayer serverPlayer)) return false;
        ItemStack held = serverPlayer.getItemInHand(hand);
        boolean hasStoredBody = stand.getPersistentData().contains("YsmBodyItem");

        // Block offhand from ever placing armor/items onto an ArmorStand that holds a body
        if (hand != InteractionHand.MAIN_HAND) {
            return hasStoredBody;
        }

        PlayerBodyAttachment att = serverPlayer.getData(YsmBodyMod.PLAYER_BODY);

        if (held.is(YsmBodyMod.BODY_SHELL.get())) {
            ItemStack existing = hasStoredBody
                    ? ItemStack.parseOptional(serverPlayer.registryAccess(), stand.getPersistentData().getCompound("YsmBodyItem"))
                    : ItemStack.EMPTY;

            ItemStack toPlace = held.copyWithCount(1);
            stand.getPersistentData().put("YsmBodyItem", toPlace.save(serverPlayer.registryAccess()));
            stand.getPersistentData().putString("YsmStandAnim", "idle");
            stand.getPersistentData().putInt("YsmStandFrame", 0);
            stand.setCustomName(null);
            stand.setCustomNameVisible(false);
            stand.setShowArms(true);

            if (!serverPlayer.getAbilities().instabuild) {
                held.shrink(1);
            }
            if (!existing.isEmpty()) {
                serverPlayer.getInventory().placeItemBackInInventory(existing);
            }
            syncArmorStandToClients(stand, toPlace, "idle", 0);
            serverPlayer.level().playSound(null, stand.blockPosition(), SoundEvents.ARMOR_STAND_PLACE, SoundSource.BLOCKS, 1.0F, 1.0F);
            return true;
        } else if (hasStoredBody) {
            // Black Hole Totem & Lewd Totem ONLY work when equipped in OFFHAND (bind/unbind like Mystic Totem)
            ItemStack offhandStack = serverPlayer.getOffhandItem();
            if (offhandStack.getItem() instanceof BlackHoleTotemItem) {
                ItemStack body = ItemStack.parseOptional(serverPlayer.registryAccess(), stand.getPersistentData().getCompound("YsmBodyItem"));
                ItemStack updated = BlackHoleTotemItem.tryToggleBlackHoleOnBodyStack(serverPlayer, offhandStack, body);
                if (updated != null) {
                    stand.getPersistentData().put("YsmBodyItem", updated.save(serverPlayer.registryAccess()));
                    String anim = stand.getPersistentData().getString("YsmStandAnim");
                    if (anim.isEmpty()) anim = "idle";
                    int frame = stand.getPersistentData().getInt("YsmStandFrame");
                    syncArmorStandToClients(stand, updated, anim, frame);
                }
                return true;
            }
            if (offhandStack.getItem() instanceof LewdTotemItem) {
                ItemStack body = ItemStack.parseOptional(serverPlayer.registryAccess(), stand.getPersistentData().getCompound("YsmBodyItem"));
                ItemStack updated = LewdTotemItem.tryToggleLewdOnBodyStack(serverPlayer, offhandStack, body);
                if (updated != null) {
                    stand.getPersistentData().put("YsmBodyItem", updated.save(serverPlayer.registryAccess()));
                    String anim = stand.getPersistentData().getString("YsmStandAnim");
                    if (anim.isEmpty()) anim = "idle";
                    int frame = stand.getPersistentData().getInt("YsmStandFrame");
                    syncArmorStandToClients(stand, updated, anim, frame);
                }
                return true;
            }
            // Whenever the ArmorStand has a body, NEVER allow vanilla equipment/item placement onto the stand!
            if (!att.hasBody()) {
                if (serverPlayer.hasEffect(YsmBodyMod.BLOCKAGE_EFFECT)) {
                    serverPlayer.displayClientMessage(Component.translatable("message.ysmbody.blocked_enter").withStyle(ChatFormatting.RED), true);
                    return true;
                }
                ItemStack body = ItemStack.parseOptional(serverPlayer.registryAccess(), stand.getPersistentData().getCompound("YsmBodyItem"));
                stand.getPersistentData().remove("YsmBodyItem");
                stand.getPersistentData().remove("YsmStandAnim");
                stand.getPersistentData().remove("YsmStandFrame");
                stand.setCustomName(null);
                stand.setCustomNameVisible(false);
                syncArmorStandToClients(stand, ItemStack.EMPTY, "idle", 0);
                if (!body.isEmpty()) {
                    enterBody(serverPlayer, body);
                }
                return true;
            } else if (serverPlayer.isShiftKeyDown()) {
                // Req 6: Sneak + right-click retrieves the body from the ArmorStand into player's inventory
                ItemStack body = ItemStack.parseOptional(serverPlayer.registryAccess(), stand.getPersistentData().getCompound("YsmBodyItem"));
                stand.getPersistentData().remove("YsmBodyItem");
                stand.getPersistentData().remove("YsmStandAnim");
                stand.getPersistentData().remove("YsmStandFrame");
                stand.setCustomName(null);
                stand.setCustomNameVisible(false);
                syncArmorStandToClients(stand, ItemStack.EMPTY, "idle", 0);
                if (!body.isEmpty()) {
                    serverPlayer.getInventory().placeItemBackInInventory(body);
                }
                serverPlayer.level().playSound(null, stand.blockPosition(), SoundEvents.ARMOR_STAND_HIT, SoundSource.BLOCKS, 1.0F, 1.2F);
                return true;
            } else {
                // Req 6: Normal right-click ONLY triggers Mystic Totem if held in offhand; otherwise no action (and blocks vanilla armor placement)
                ItemStack offhand = serverPlayer.getOffhandItem();
                if (offhand.getItem() instanceof MysticTotemItem) {
                    ItemStack body = ItemStack.parseOptional(serverPlayer.registryAccess(), stand.getPersistentData().getCompound("YsmBodyItem"));
                    ItemStack updated = MysticTotemItem.tryToggleCurseOnBodyStack(serverPlayer, offhand, body, stand.blockPosition());
                    if (updated != null) {
                        stand.getPersistentData().put("YsmBodyItem", updated.save(serverPlayer.registryAccess()));
                        String anim = stand.getPersistentData().getString("YsmStandAnim");
                        if (anim.isEmpty()) anim = "idle";
                        int frame = stand.getPersistentData().getInt("YsmStandFrame");
                        syncArmorStandToClients(stand, updated, anim, frame);
                    }
                }
                return true;
            }
        }
        return false;
    }

    public static void handleArmorStandPoseUpdate(ServerPlayer player, UpdateArmorStandPosePayload payload) {
        if (!(player.level() instanceof ServerLevel level)) return;
        Entity target = level.getEntity(payload.entityId());
        if (!(target instanceof ArmorStand stand)) return;
        if (!stand.getPersistentData().contains("YsmBodyItem")) return;

        ItemStack body = ItemStack.parseOptional(player.registryAccess(), stand.getPersistentData().getCompound("YsmBodyItem"));
        if (payload.retrieve()) {
            stand.getPersistentData().remove("YsmBodyItem");
            stand.getPersistentData().remove("YsmStandAnim");
            stand.getPersistentData().remove("YsmStandFrame");
            stand.setCustomName(null);
            stand.setCustomNameVisible(false);
            syncArmorStandToClients(stand, ItemStack.EMPTY, "idle", 0);
            if (!body.isEmpty()) {
                player.getInventory().placeItemBackInInventory(body);
            }
            level.playSound(null, stand.blockPosition(), SoundEvents.ARMOR_STAND_HIT, SoundSource.BLOCKS, 1.0F, 1.2F);
        } else {
            String anim = (payload.animName() == null || payload.animName().isBlank()) ? "idle" : payload.animName();
            int frame = Math.max(0, Math.min(200, payload.frameTick()));
            stand.getPersistentData().putString("YsmStandAnim", anim);
            stand.getPersistentData().putInt("YsmStandFrame", frame);
            stand.setYRot(payload.yaw());
            stand.setYBodyRot(payload.yaw());
            stand.setYHeadRot(payload.yaw());
            syncArmorStandToClients(stand, body, anim, frame);
            level.playSound(null, stand.blockPosition(), SoundEvents.ARMOR_STAND_PLACE, SoundSource.BLOCKS, 0.7F, 1.25F);
        }
    }

    public static void syncArmorStandToClients(ArmorStand stand, ItemStack bodyStack, String animName, int frameTick) {
        PacketDistributor.sendToPlayersTrackingEntity(
                stand,
                new SyncArmorStandPayload(stand.getId(), bodyStack, animName, frameTick)
        );
    }

    @SubscribeEvent
    public static void onTrackArmorStand(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof ArmorStand stand && event.getEntity() instanceof ServerPlayer viewer) {
            if (stand.getPersistentData().contains("YsmBodyItem")) {
                ItemStack body = ItemStack.parseOptional(stand.registryAccess(), stand.getPersistentData().getCompound("YsmBodyItem"));
                String anim = stand.getPersistentData().getString("YsmStandAnim");
                if (anim.isEmpty()) anim = "idle";
                int frame = stand.getPersistentData().getInt("YsmStandFrame");
                PacketDistributor.sendToPlayer(viewer, new SyncArmorStandPayload(stand.getId(), body, anim, frame));
            }
        }
    }

    @SubscribeEvent
    public static void onArmorStandRemoved(EntityLeaveLevelEvent event) {
        if (!(event.getEntity() instanceof ArmorStand stand)) return;
        if (stand.level().isClientSide || !(stand.level() instanceof ServerLevel serverLevel)) return;

        Entity.RemovalReason reason = stand.getRemovalReason();
        if (reason == null || !reason.shouldDestroy()) return;

        if (stand.getPersistentData().contains("YsmBodyItem")) {
            ItemStack body = ItemStack.parseOptional(
                    stand.registryAccess(),
                    stand.getPersistentData().getCompound("YsmBodyItem")
            );
            stand.getPersistentData().remove("YsmBodyItem");
            stand.getPersistentData().remove("YsmStandAnim");
            stand.getPersistentData().remove("YsmStandFrame");

            if (!body.isEmpty()) {
                syncArmorStandToClients(stand, ItemStack.EMPTY, "idle", 0);

                BodyEntity bodyEntity = new BodyEntity(YsmBodyMod.BODY_ENTITY.get(), serverLevel);
                bodyEntity.moveTo(stand.getX(), stand.getY(), stand.getZ(), stand.getYRot(), 0.0F);
                bodyEntity.setBodyStack(body.copyWithCount(1));
                serverLevel.addFreshEntity(bodyEntity);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onPlayerDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        PlayerBodyAttachment att = player.getData(YsmBodyMod.PLAYER_BODY);
        if (!att.hasBody()) return;

        // Only Mystic Totem Binding Curse keeps body attached on death; Soul Binding buff still detaches on death!
        if (hasBindingCurse(player)) {
            player.server.execute(() -> {
                if (player.isAlive() || player.isDeadOrDying()) {
                    player.sendSystemMessage(Component.translatable("message.ysmbody.cursed_cannot_leave").withStyle(ChatFormatting.DARK_PURPLE));
                }
            });
            return;
        }

        ServerLevel level = player.serverLevel();
        Vec3 spawnPos = player.position();
        boolean inVoid = event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || player.getY() < level.getMinBuildHeight();

        if (inVoid) {
            BlockPos safe = att.getLastSafePos();
            if (safe.equals(BlockPos.ZERO)) {
                safe = level.getSharedSpawnPos();
            }
            spawnPos = Vec3.atBottomCenterOf(safe.above());
            player.sendSystemMessage(Component.translatable(
                    "message.ysmbody.void_recovered",
                    safe.getX(), safe.getY() + 1, safe.getZ()
            ).withStyle(ChatFormatting.GOLD));
        } else {
            player.sendSystemMessage(Component.translatable(
                    "message.ysmbody.death_dropped",
                    (int) spawnPos.x, (int) spawnPos.y, (int) spawnPos.z
            ).withStyle(ChatFormatting.YELLOW));
        }

        detachBodyInternal(player, spawnPos, true);
    }

    @SubscribeEvent
    public static void onPlayerClone(PlayerEvent.Clone event) {
        if (!(event.getEntity() instanceof ServerPlayer newPlayer)) return;
        if (!(event.getOriginal() instanceof ServerPlayer oldPlayer)) return;

        PlayerBodyAttachment oldAtt = oldPlayer.getData(YsmBodyMod.PLAYER_BODY);
        PlayerBodyAttachment newAtt = newPlayer.getData(YsmBodyMod.PLAYER_BODY);
        newAtt.updateSafePos(oldAtt.getLastSafePos(), oldAtt.getLastSafeDim());

        if (event.isWasDeath() && oldAtt.hasBody() && hasBindingCurse(oldPlayer)) {
            newAtt.setEquippedBody(oldAtt.getEquippedBody().copy());
            BodyContents contents = newAtt.getEquippedBody().get(YsmBodyMod.BODY_CONTENTS.get());
            if (contents != null) {
                loadBodySlotsIntoPlayer(newPlayer, contents);
                applyBodyVisuals(newPlayer, contents);
            }
        } else {
            newAtt.setEquippedBody(ItemStack.EMPTY);
            applySlimeVisuals(newPlayer);
        }
        syncPlayerState(newPlayer);
        syncShopState(newPlayer);
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlayerBodyAttachment att = player.getData(YsmBodyMod.PLAYER_BODY);
            if (att.hasBody()) {
                BodyContents contents = att.getEquippedBody().get(YsmBodyMod.BODY_CONTENTS.get());
                if (contents != null) {
                    applyBodyVisuals(player, contents);
                }
            } else {
                applySlimeVisuals(player);
            }
            syncPlayerState(player);
            syncShopState(player);
        }
    }
}
