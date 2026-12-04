package me.alpha432.oyvey.features.modules.misc;

import me.alpha432.oyvey.features.modules.Module;
import me.alpha432.oyvey.features.settings.Setting;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class AntiVanishModule extends Module {
    private final Setting<Integer> interval = num("Interval", 100, 1, 300);
    private final Map<String, Integer> departures = new HashMap<>();
    private Map<UUID, String> visible = Map.of();
    private ClientPacketListener connection;
    private int tick;

    public AntiVanishModule() {
        super("AntiVanish", "Reports unannounced departures from the visible player list", Category.MISC);
    }

    @Override
    public void onDisable() {
        connection = null;
        visible = Map.of();
        departures.clear();
        tick = 0;
    }

    public void onSystemMessage(Component message) {
        if (connection != mc.getConnection()) return;
        if (message.getContents() instanceof TranslatableContents contents
                && contents.getKey().equals("multiplayer.player.left")
                && contents.getArgs().length > 0) {
            Object name = contents.getArgs()[0];
            departures.put(name instanceof Component component ? component.getString() : String.valueOf(name), tick);
        }
        for (Component sibling : message.getSiblings()) onSystemMessage(sibling);
    }

    @Override
    public void onTick() {
        ClientPacketListener current = mc.getConnection();
        if (current == null || mc.player == null) return;
        tick++;
        if (connection == current && tick % interval.getValue() != 0) return;

        Map<UUID, String> players = new HashMap<>();
        current.getListedOnlinePlayers().forEach(info -> {
            var profile = info.getProfile();
            if (!profile.id().equals(mc.player.getUUID())) players.put(profile.id(), profile.name());
        });
        if (connection == current) {
            visible.forEach((id, name) -> {
                if (!players.containsKey(id) && !departures.containsKey(name)) {
                    mc.player.displayClientMessage(Component.literal("[AntiVanish] " + name
                            + " disappeared from the player list without a leave message."), false);
                }
            });
        } else {
            connection = current;
            departures.clear();
        }
        departures.values().removeIf(received -> tick - received > interval.getValue());
        visible = players;
    }
}
