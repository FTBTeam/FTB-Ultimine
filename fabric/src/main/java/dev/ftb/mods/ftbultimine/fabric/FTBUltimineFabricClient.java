package dev.ftb.mods.ftbultimine.fabric;

import dev.ftb.mods.ftblibrary.platform.client.PlatformClient;
import dev.ftb.mods.ftbultimine.api.FTBUltimineAPI;
import dev.ftb.mods.ftbultimine.client.FTBUltimineClient;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.KeyMapping;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;

public class FTBUltimineFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        FTBUltimineClient client = new FTBUltimineClient();

        // All main entrypoints (where addons normally register shape listeners) have run by now
        PlatformClient.get().input().registerKeyMapping(FTBUltimineAPI.MOD_ID,
                client.createShapeKeyMappings().toArray(KeyMapping[]::new));
        ClientTickEvents.START_CLIENT_TICK.register(client::clientTick);

        HudElementRegistry.attachElementAfter(VanillaHudElements.SUBTITLES, FTBUltimineClient.GUI_OVERLAY_ID, client::renderGameOverlay);
        LevelRenderEvents.AFTER_TRANSLUCENT_FEATURES.register(context -> client.renderInGame(context.poseStack()));

        // see MouseHandlerMixin for mouse "events"; key events are handled by the common ShapeKeyHandlerMixin
    }
}
