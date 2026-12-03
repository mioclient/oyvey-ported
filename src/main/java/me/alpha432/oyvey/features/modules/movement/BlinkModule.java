/*
 * Adapted from Meteor Client's Blink, Copyright (c) Meteor Development.
 * Modified for OyVey and Minecraft 1.21.11, 2026. GPL-3.0-only.
 */
package me.alpha432.oyvey.features.modules.movement;

import me.alpha432.oyvey.event.impl.network.PacketEvent;
import me.alpha432.oyvey.event.impl.input.KeyInputEvent;
import me.alpha432.oyvey.event.impl.input.MouseInputEvent;
import me.alpha432.oyvey.event.system.Subscribe;
import me.alpha432.oyvey.features.modules.Module;
import me.alpha432.oyvey.features.settings.Bind;
import me.alpha432.oyvey.features.settings.Setting;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.Connection;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public class BlinkModule extends Module {
    private final Setting<Integer> pulseDelay = num("PulseDelay", 0, 0, 200);
    private final Setting<Bind> cancelBind = key("CancelBlink", Bind.none());
    private final List<ServerboundMovePlayerPacket> packets = new ArrayList<>();
    private Connection connection;
    private boolean sending;
    private int ticks;
    private Vec3 start;
    private boolean cancelled;

    public BlinkModule() {
        super("Blink", "Buffers movement packets until disabled (Meteor).", Category.MOVEMENT);
    }

    @Override
    public void onEnable() {
        synchronized (packets) {
            packets.clear();
            connection = mc.getConnection() == null ? null : mc.getConnection().getConnection();
            ticks = 0;
            start = mc.player == null ? null : mc.player.position();
            cancelled = false;
        }
    }

    @Subscribe
    public void onPacket(PacketEvent.Send event) {
        if (!(event.getPacket() instanceof ServerboundMovePlayerPacket packet)) return;
        synchronized (packets) {
            if (sending || connection == null) return;
            packets.add(packet);
            event.cancel();
        }
    }

    @Override
    public void onTick() {
        if (connection == null && mc.getConnection() != null) {
            connection = mc.getConnection().getConnection();
            start = mc.player == null ? null : mc.player.position();
        }
        if (connection != null && (mc.getConnection() == null || mc.getConnection().getConnection() != connection)) {
            synchronized (packets) { packets.clear(); connection = null; }
            disable();
            return;
        }
        if (pulseDelay.getValue() > 0 && ++ticks >= pulseDelay.getValue()) {
            flush();
            if (mc.player != null) start = mc.player.position();
        }
    }

    @Override
    public void onDisable() {
        if (cancelled) {
            synchronized (packets) { packets.clear(); }
            if (mc.player != null && start != null && mc.getConnection() != null
                    && mc.getConnection().getConnection() == connection) {
                mc.player.setPos(start.x, start.y, start.z);
                mc.player.setDeltaMovement(Vec3.ZERO);
            }
        } else flush();
        connection = null;
        start = null;
        cancelled = false;
    }

    @Subscribe(priority = 1000)
    public void onKey(KeyInputEvent event) {
        if (mc.screen == null && !cancelBind.getValue().isEmpty()
                && event.getKey() == cancelBind.getValue().getKey()) cancel(event);
    }

    @Subscribe(priority = 1000)
    public void onMouse(MouseInputEvent event) {
        if (mc.screen == null && event.getAction() == 1 && cancelBind.getValue().isMouse()
                && -event.getButton() - 2 == cancelBind.getValue().getKey()) cancel(event);
    }

    private void cancel(me.alpha432.oyvey.event.Event event) {
        cancelled = true;
        event.cancel();
        disable();
    }

    private void flush() {
        synchronized (packets) {
            sending = true;
            try {
                if (connection != null && connection.isConnected()
                        && mc.getConnection() != null && mc.getConnection().getConnection() == connection) {
                    for (ServerboundMovePlayerPacket packet : packets) connection.send(packet);
                }
                packets.clear();
                ticks = 0;
            } finally {
                sending = false;
            }
        }
    }
}
