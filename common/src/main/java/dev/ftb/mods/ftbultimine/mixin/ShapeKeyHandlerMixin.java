package dev.ftb.mods.ftbultimine.mixin;

import dev.ftb.mods.ftbultimine.client.FTBUltimineClient;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// Keyboard hooks common to both platforms: shape selection hotkeys swallow the key press while Ultimine is active
/// (so that any other keybind sharing the same key, e.g. hotbar slots, doesn't also fire), and next/prev shape
/// cycling is checked once vanilla has updated the key mapping states. NeoForge has no cancellable in-game key event,
/// hence the mixin.
@Mixin(KeyboardHandler.class)
public abstract class ShapeKeyHandlerMixin {
    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void ftbultimine$onShapeKey(long handle, int action, KeyEvent keyEvent, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (handle == mc.getWindow().handle() && FTBUltimineClient.getInstance().onShapeKeyPress(action, keyEvent)) {
            ci.cancel();
        }
    }

    @Inject(method = "keyPress", at = @At("RETURN"))
    private void ftbultimine$afterKeyPress(long handle, int action, KeyEvent keyEvent, CallbackInfo ci) {
        if (handle == Minecraft.getInstance().getWindow().handle()) {
            FTBUltimineClient.getInstance().onKeyPress();
        }
    }
}
