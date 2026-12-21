package dev.ftb.mods.ftbultimine.mixin;

import dev.ftb.mods.ftbultimine.client.FTBUltimineClient;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lets the shape selection hotkeys swallow the key press while Ultimine is active, so that any other keybind
 * sharing the same key (e.g. hotbar slots) doesn't also fire. NeoForge has no cancellable in-game key event, hence
 * the mixin (common to both platforms).
 */
@Mixin(KeyboardHandler.class)
public abstract class ShapeKeyHandlerMixin {
    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void ftbultimine$onShapeKey(long handle, int key, int scanCode, int action, int modifiers, CallbackInfo ci) {
        if (handle == Minecraft.getInstance().getWindow().getWindow()
                && FTBUltimineClient.getInstance().onShapeKeyPress(key, scanCode, action, modifiers)) {
            ci.cancel();
        }
    }
}
