package dev.ftb.mods.ftbultimine.neoforge;

import dev.ftb.mods.ftbultimine.api.FTBUltimineAPI;
import dev.ftb.mods.ftbultimine.client.FTBUltimineClient;
import dev.ftb.mods.ftbultimine.event.LevelRenderLastEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = FTBUltimineAPI.MOD_ID, dist = Dist.CLIENT)
public class FTBUltimineNeoForgeClient {
    public FTBUltimineNeoForgeClient(IEventBus modBus) {
        FTBUltimineClient client = new FTBUltimineClient();

        // Per-shape hotkeys: all mods are constructed by the time this fires, so all shape listeners exist
        modBus.addListener(RegisterKeyMappingsEvent.class, event ->
                client.createShapeKeyMappings().forEach(event::register));

        NeoForge.EVENT_BUS.<RenderLevelStageEvent>addListener(event -> {
            if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
                LevelRenderLastEvent.EVENT.invoker().onRenderLast(event.getPoseStack());
            }
        });
    }
}
