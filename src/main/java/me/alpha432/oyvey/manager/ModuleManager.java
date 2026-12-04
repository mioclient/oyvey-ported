package me.alpha432.oyvey.manager;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import me.alpha432.oyvey.OyVey;
import me.alpha432.oyvey.event.impl.render.Render2DEvent;
import me.alpha432.oyvey.features.gui.OyVeyGui;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import me.alpha432.oyvey.event.impl.render.Render3DEvent;
import me.alpha432.oyvey.features.Feature;
import me.alpha432.oyvey.features.commands.ModuleCommand;
import me.alpha432.oyvey.features.modules.Module;
import me.alpha432.oyvey.features.modules.client.ClickGuiModule;
import me.alpha432.oyvey.features.modules.client.HudEditorModule;
import me.alpha432.oyvey.features.modules.client.NotificationsModule;
import me.alpha432.oyvey.features.modules.combat.KillAuraModule;
import me.alpha432.oyvey.features.modules.combat.CriticalsModule;
import me.alpha432.oyvey.features.modules.combat.KeyPearlModule;
import me.alpha432.oyvey.features.modules.combat.AutoTotemModule;
import me.alpha432.oyvey.features.modules.combat.KillAura2Module;
import me.alpha432.oyvey.features.modules.movement.BlinkModule;
import me.alpha432.oyvey.features.modules.movement.GuiMoveModule;
import me.alpha432.oyvey.features.modules.combat.SurroundModule;
import me.alpha432.oyvey.features.modules.combat.CrystalAuraModule;
import me.alpha432.oyvey.features.modules.movement.JesusModule;
import me.alpha432.oyvey.features.modules.hud.ArrayListHudModule;
import me.alpha432.oyvey.features.modules.hud.CoordinatesHudModule;
import me.alpha432.oyvey.features.modules.hud.WatermarkHudModule;
import me.alpha432.oyvey.features.modules.misc.AntiVanishModule;
import me.alpha432.oyvey.features.modules.misc.AutoSignModule;
import me.alpha432.oyvey.features.modules.misc.AutoWitherModule;
import me.alpha432.oyvey.features.modules.misc.MCFModule;
import me.alpha432.oyvey.features.modules.misc.TreeAuraModule;
import me.alpha432.oyvey.features.modules.movement.FastAccelModule;
import me.alpha432.oyvey.features.modules.movement.ReverseStepModule;
import me.alpha432.oyvey.features.modules.movement.StepModule;
import me.alpha432.oyvey.features.modules.player.AutoExtinguishModule;
import me.alpha432.oyvey.features.modules.player.FastPlaceModule;
import me.alpha432.oyvey.features.modules.player.NoFallModule;
import me.alpha432.oyvey.features.modules.player.ScaffoldModule;
import me.alpha432.oyvey.features.modules.player.VelocityModule;
import me.alpha432.oyvey.features.modules.render.BlockHighlightModule;
import me.alpha432.oyvey.features.modules.render.NewChunksModule;
import me.alpha432.oyvey.util.traits.Jsonable;
import me.alpha432.oyvey.util.traits.Util;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.stream.Stream;

public class ModuleManager implements Jsonable, Util {
    private static final Logger LOGGER = LoggerFactory.getLogger("ModuleManager");

    private final Map<Class<? extends Module>, Module> fastRegistry = new HashMap<>();
    private final List<Module> modules = new ArrayList<>();

    public void init() {
        register(new WatermarkHudModule());
        register(new CoordinatesHudModule());
        register(new ArrayListHudModule());
        register(new HudEditorModule());
        register(new ClickGuiModule());
        register(new NotificationsModule());
        register(new CriticalsModule());
        register(new MCFModule());
        register(new StepModule());
        register(new ReverseStepModule());
        register(new FastPlaceModule());
        register(new VelocityModule());
        register(new BlockHighlightModule());
        register(new NoFallModule());
        register(new KeyPearlModule());
        register(new KillAuraModule());
        register(new FastAccelModule());
        register(new AutoTotemModule());
        register(new KillAura2Module());
        register(new BlinkModule());
        register(new GuiMoveModule());
        register(new SurroundModule());
        register(new JesusModule());
        register(new CrystalAuraModule());
        register(new AntiVanishModule());
        register(new AutoExtinguishModule());
        register(new AutoSignModule());
        register(new AutoWitherModule());
        register(new NewChunksModule());
        register(new ScaffoldModule());
        register(new TreeAuraModule());

        LOGGER.info("Registered {} modules", modules.size());

        for (Module module : modules) {
            OyVey.commandManager.register(new ModuleCommand(module));
        }

        OyVey.configManager.addConfig(this);
    }

    public void register(Module module) {
        getModules().add(module);
        fastRegistry.put(module.getClass(), module);
    }

    public List<Module> getModules() {
        return modules;
    }

    public Stream<Module> stream() {
        return getModules().stream();
    }

    @SuppressWarnings("unchecked")
    public <T extends Module> T getModuleByClass(Class<T> clazz) {
        return (T) fastRegistry.get(clazz);
    }

    public Module getModuleByName(String name) {
        return stream().filter(m -> m.getName().equalsIgnoreCase(name)).findFirst().orElse(null);
    }

    public Module getModuleByDisplayName(String display) {
        return stream().filter(m -> m.getDisplayName().equalsIgnoreCase(display)).findFirst().orElse(null);
    }

    public List<Module> getModulesByCategory(Module.Category category) {
        return stream().filter(m -> m.getCategory() == category).toList();
    }

    public List<Module.Category> getCategories() {
        return Arrays.asList(Module.Category.values());
    }

    public void onLoad() {
        getModules().forEach(Module::onLoad);
    }

    public void onTick() {
        stream().filter(Feature::isEnabled).forEach(Module::onTick);
    }

    public void onRender2D(Render2DEvent event) {
        stream().filter(Feature::isEnabled).forEach(module -> module.onRender2D(event));
    }

    public void onRender3D(Render3DEvent event) {
        stream().filter(Feature::isEnabled).forEach(module -> module.onRender3D(event));
    }

    public void onUnload() {
        getModules().forEach(EVENT_BUS::unregister);
        getModules().forEach(Module::onUnload);
    }

    public void onKeyPressed(int key) {
        if (key <= 0) return;
        if (mc.screen instanceof TitleScreen || mc.screen instanceof JoinMultiplayerScreen) {
            if (ClickGuiModule.getInstance().getBind().getKey() == key) {
                OyVeyGui.open(mc.screen);
            }
            return;
        }
        if (mc.screen != null) return;
        stream().filter(module -> module.getBind().getKey() == key).forEach(Module::toggle);
    }

    public void onMouseClicked(int button) {
        if (mc.screen != null) return;
        int key = -button - 2;
        stream().filter(module -> module.getBind().getKey() == key).forEach(Module::toggle);
    }

    @Override
    public JsonElement toJson() {
        JsonObject object = new JsonObject();
        for (Module module : getModules()) {
            object.add(module.getName(), module.toJson());
        }
        return object;
    }

    @Override
    public void fromJson(JsonElement element) {
        for (Module module : getModules()) {
            module.fromJson(element.getAsJsonObject().get(module.getName()));
        }
    }

    @Override
    public String getFileName() {
        return "modules.json";
    }
}
