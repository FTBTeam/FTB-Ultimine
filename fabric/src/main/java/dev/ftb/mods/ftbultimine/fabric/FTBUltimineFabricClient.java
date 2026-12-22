package dev.ftb.mods.ftbultimine.fabric;

import dev.ftb.mods.ftbultimine.client.FTBUltimineClient;
import dev.ftb.mods.ftbultimine.event.LevelRenderLastEvent;
import dev.architectury.registry.client.keymappings.KeyMappingRegistry;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

public class FTBUltimineFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        FTBUltimineClient client = new FTBUltimineClient();

        // All main entrypoints (where addons normally register shape listeners) have run by now
        client.createShapeKeyMappings().forEach(KeyMappingRegistry::register);

        WorldRenderEvents.AFTER_TRANSLUCENT.register((ctx) -> LevelRenderLastEvent.EVENT.invoker().onRenderLast(ctx.matrixStack()));
    }
}
