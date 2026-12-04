package me.alpha432.oyvey.mixin.render.gui;

import me.alpha432.oyvey.OyVey;
import me.alpha432.oyvey.features.modules.misc.AutoSignModule;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static me.alpha432.oyvey.util.traits.Util.mc;

@Mixin(AbstractSignEditScreen.class)
public abstract class MixinAbstractSignEditScreen {
    @Shadow
    @Final
    protected SignBlockEntity sign;

    @Shadow
    @Final
    private boolean isFrontText;

    @Shadow
    private int line;

    @Invoker("setMessage")
    protected abstract void oyvey$setMessage(String message);

    @Invoker("onDone")
    protected abstract void oyvey$finish();

    @Unique
    private AutoSignModule oyvey$autoSign;

    @Inject(method = "init", at = @At("TAIL"))
    private void fillSign(CallbackInfo ci) {
        if (OyVey.moduleManager == null) return;
        AutoSignModule module = OyVey.moduleManager.getModuleByClass(AutoSignModule.class);
        if (module == null || !module.isEnabled()) return;
        String[] text = module.textFor(sign, isFrontText);
        if (text == null) return;
        int previous = line;
        for (int index = 0; index < text.length; index++) {
            line = index;
            String value = text[index].strip().replace('\r', ' ').replace('\n', ' ');
            if (value.length() > 384) value = value.substring(0, 384);
            oyvey$setMessage(mc.font.plainSubstrByWidth(value, sign.getMaxTextLineWidth()));
        }
        line = previous;
        oyvey$autoSign = module;
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void submitSign(CallbackInfo ci) {
        AutoSignModule module = oyvey$autoSign;
        oyvey$autoSign = null;
        if (module == null || !module.isEnabled()) return;
        module.afterEditing(sign, isFrontText);
        oyvey$finish();
        ci.cancel();
    }
}
