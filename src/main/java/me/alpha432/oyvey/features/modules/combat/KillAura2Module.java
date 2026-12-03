/*
 * Adapted from Meteor Client's KillAura, Copyright (c) Meteor Development.
 * Modified for OyVey and Minecraft 1.21.11, 2026. GPL-3.0-only.
 */
package me.alpha432.oyvey.features.modules.combat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import me.alpha432.oyvey.OyVey;
import me.alpha432.oyvey.event.impl.entity.player.TickEvent;
import me.alpha432.oyvey.event.system.Subscribe;
import me.alpha432.oyvey.features.modules.Module;
import me.alpha432.oyvey.features.settings.Setting;
import me.alpha432.oyvey.util.models.Angles;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.util.Mth;

public class KillAura2Module extends Module {
    private final Setting<Weapon> weapon = mode("Weapon", Weapon.All);
    private final Setting<Rotation> rotate = mode("Rotate", Rotation.Always);
    private final Setting<Boolean> autoSwitch = bool("AutoSwitch", false);
    private final Setting<Boolean> swapBack = bool("SwapBack", false);
    private final Setting<Boolean> onlyClick = bool("OnlyOnClick", false);
    private final Setting<Boolean> onlyLook = bool("OnlyOnLook", false);
    private final Setting<Shield> shield = mode("ShieldMode", Shield.Break);
    private final Setting<Boolean> players = bool("Players", true);
    private final Setting<Boolean> hostile = bool("HostileMobs", false);
    private final Setting<Boolean> animals = bool("Animals", false);
    private final Setting<Priority> priority = mode("Priority", Priority.ClosestAngle);
    private final Setting<Integer> maxTargets = num("MaxTargets", 1, 1, 5);
    private final Setting<Float> range = num("Range", 4.5f, 0f, 6f);
    private final Setting<Float> wallsRange = num("WallsRange", 3.5f, 0f, 6f);
    private final Setting<Boolean> ignoreNamed = bool("IgnoreNamed", false);
    private final Setting<Age> age = mode("MobAge", Age.Adult);
    private final Setting<Boolean> pauseUse = bool("PauseOnUse", false);
    private final Setting<Boolean> pauseLag = bool("PauseOnLag", true);
    private final Setting<Boolean> tpsSync = bool("TPSSync", true);
    private final Setting<Boolean> customDelay = bool("CustomDelay", false);
    private final Setting<Integer> hitDelay = num("HitDelay", 11, 0, 60);
    private final Setting<Integer> switchDelay = num("SwitchDelay", 0, 0, 10);
    private int hitTimer, switchTimer, previousSlot = -1;

    public KillAura2Module() {
        super("KillAura2", "Kill Aura from Meteor client - attacks selected entities with configurable targeting and timing.", Category.COMBAT);
    }

    @Override
    public void onDisable() {
        restoreSlot();
        hitTimer = 0;
        switchTimer = 0;
    }

    @Subscribe
    public void onPreTick(TickEvent.Pre event) {
        if (nullCheck() || mc.gameMode == null || !mc.player.isAlive() || mc.player.isSpectator()
                || (pauseUse.getValue() && (mc.player.isUsingItem() || mc.gameMode.isDestroying()))
                || (pauseLag.getValue() && OyVey.serverManager.isServerNotResponding())
                || (onlyClick.getValue() && !mc.options.keyAttack.isDown())) {
            restoreSlot();
            return;
        }
        List<LivingEntity> targets = new ArrayList<>();
        if (onlyLook.getValue()) {
            if (mc.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity living && valid(living)) targets.add(living);
        } else {
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (entity instanceof LivingEntity living && valid(living)) targets.add(living);
            }
            targets.sort(comparator());
            if (targets.size() > maxTargets.getValue()) targets.subList(maxTargets.getValue(), targets.size()).clear();
        }
        if (targets.isEmpty()) {
            restoreSlot();
            return;
        }
        if (rotate.getValue() == Rotation.Always) {
            OyVey.rotationManager.motion(Angles.entity(targets.getFirst()), 0, null);
        }

        boolean axeNeeded = shield.getValue() == Shield.Break
                && targets.stream().anyMatch(entity -> entity instanceof Player p && p.isBlocking());
        if (autoSwitch.getValue()) {
            int slot = findWeapon(axeNeeded);
            if (slot < 0 && axeNeeded) slot = findWeapon(false);
            if (slot >= 0 && slot != mc.player.getInventory().getSelectedSlot()) {
                if (previousSlot < 0) previousSlot = mc.player.getInventory().getSelectedSlot();
                mc.player.getInventory().setSelectedSlot(slot);
                switchTimer = switchDelay.getValue();
            }
        }
        if (!matches(mc.player.getMainHandItem(), weapon.getValue()) && !(axeNeeded && mc.player.getMainHandItem().is(ItemTags.AXES))) return;
        if (switchTimer > 0) { switchTimer--; return; }
        hitTimer++;
        float serverFactor = OyVey.serverManager.getTpsFactor();
        float factor = tpsSync.getValue() && Float.isFinite(serverFactor) ? Math.clamp(serverFactor, 1f, 4f) : 1f;
        if (customDelay.getValue() ? hitTimer < hitDelay.getValue() * factor
                : mc.player.getAttackStrengthScale(0.5f / factor) < 1f) return;
        hitTimer = 0;
        for (LivingEntity target : targets) {
            Runnable attack = () -> {
                if (!isEnabled() || nullCheck() || !valid(target)) return;
                mc.gameMode.attack(mc.player, target);
                mc.player.swing(InteractionHand.MAIN_HAND);
            };
            if (rotate.getValue() == Rotation.None) attack.run();
            else OyVey.rotationManager.motion(Angles.entity(target), 0, attack);
        }
    }

    private boolean valid(LivingEntity entity) {
        if (entity == mc.player || !entity.isAlive() || entity.isRemoved() || mc.player.distanceTo(entity) > range.getValue()) return false;
        if (ignoreNamed.getValue() && entity.hasCustomName()) return false;
        if (!mc.player.hasLineOfSight(entity) && mc.player.distanceTo(entity) > wallsRange.getValue()) return false;
        if (entity instanceof Player player) {
            return players.getValue() && !player.isCreative() && !player.isSpectator()
                    && !OyVey.friendManager.isFriend(player) && !(shield.getValue() == Shield.Ignore && player.isBlocking());
        }
        if (entity instanceof Animal animal) {
            return animals.getValue() && (age.getValue() == Age.Both || animal.isBaby() == (age.getValue() == Age.Baby));
        }
        return hostile.getValue() && entity instanceof Enemy;
    }

    private Comparator<LivingEntity> comparator() {
        return switch (priority.getValue()) {
            case LowestHealth -> Comparator.comparingDouble(LivingEntity::getHealth);
            case HighestHealth -> Comparator.comparingDouble((LivingEntity e) -> e.getHealth()).reversed();
            case ClosestAngle -> Comparator.comparingDouble(e -> Math.abs(Mth.wrapDegrees(Angles.entity(e).yRot() - mc.player.getYRot())));
            case Closest -> Comparator.comparingDouble(e -> mc.player.distanceToSqr(e));
        };
    }

    private int findWeapon(boolean axe) {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (axe ? stack.is(ItemTags.AXES) : matches(stack, weapon.getValue())) return i;
        }
        return -1;
    }

    private boolean matches(ItemStack stack, Weapon selected) {
        return switch (selected) {
            case Sword -> stack.is(ItemTags.SWORDS);
            case Axe -> stack.is(ItemTags.AXES);
            case Mace -> stack.is(Items.MACE);
            case Trident -> stack.is(Items.TRIDENT);
            case All -> stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES) || stack.is(Items.MACE) || stack.is(Items.TRIDENT);
            case Any -> true;
        };
    }

    private void restoreSlot() {
        if (previousSlot >= 0 && swapBack.getValue() && mc.player != null) mc.player.getInventory().setSelectedSlot(previousSlot);
        previousSlot = -1;
    }

    public enum Weapon { Sword, Axe, Mace, Trident, All, Any }
    public enum Rotation { Always, OnHit, None }
    public enum Shield { Ignore, Break, None }
    public enum Priority { ClosestAngle, Closest, LowestHealth, HighestHealth }
    public enum Age { Baby, Adult, Both }
}
