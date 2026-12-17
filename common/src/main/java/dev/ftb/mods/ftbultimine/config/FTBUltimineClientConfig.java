package dev.ftb.mods.ftbultimine.config;

import dev.ftb.mods.ftblibrary.config.value.*;
import dev.ftb.mods.ftblibrary.util.PanelPositioning;
import dev.ftb.mods.ftbultimine.api.FTBUltimineAPI;

import static dev.ftb.mods.ftbultimine.api.FTBUltimineAPI.MOD_ID;

public interface FTBUltimineClientConfig {
	String KEY = MOD_ID + "-client";

	Config CONFIG = Config.create(KEY).standardTopLevelComment(FTBUltimineAPI.MOD_NAME, KEY, true);

	Config GENERAL = CONFIG.addGroup("general");
	BooleanValue REQUIRE_ULTIMINE_KEY_FOR_CYCLING = GENERAL.addBoolean("require_ultimine_key_for_cycling", true)
			.comment("Does the player need to be holding the Ultimine key to cycle through shapes with the keyboard?");
	BooleanValue SHAPE_FEEDBACK_MESSAGE = GENERAL.addBoolean("shape_feedback_hotbar_message", false)
			.comment("When true, display the newly-selected shape as a hotbar message after an Ultimine shape change");
	IntValue DOUBLE_TAP_WINDOW_MS = GENERAL.addInt("double_tap_window_ms", 300, 0, 2000)
			.comment("Maximum time in milliseconds between two taps of the Ultimine key to latch Ultimine on",
					"(press the key again to turn it off). Set to 0 to disable double-tap latching.");

	Config RENDERING = CONFIG.addGroup("rendering");
	IntValue RENDER_OUTLINE = RENDERING.addInt("render_outline", 256)
			.range(0, Integer.MAX_VALUE)
			.comment("Maximum number of blocks the white outline should be rendered for",
					"Keep in mind this may get *very* laggy for large amounts of blocks!");
	IntValue PREVIEW_LINE_ALPHA = RENDERING.addInt("preview_line_alpha", 45, 0, 255)
			.comment("Alpha value (0-255) for dig preview lines which are 'inside' blocks");

	Config OVERLAY = CONFIG.addGroup("overlay");
	IntValue SHAPE_MENU_CONTEXT_LINES = OVERLAY.addInt("shape_menu_context_lines", 2)
			.range(1, 5)
			.comment("When displaying the shape selection menu by holding the Ultimine key",
					"and sneaking at the same time, the number of shape names to display",
					"above and below the selected shape");
	BooleanValue REQUIRE_SNEAK_FOR_MENU = OVERLAY.addBoolean("require_sneak_for_menu", false)
			.comment("When holding the Ultimine key, must the player also be sneaking to show the shapes menu?");
	EnumValue<PanelPositioning> OVERLAY_POS = OVERLAY.addEnum("overlay_pos", PanelPositioning.NAME_MAP, PanelPositioning.TOP_LEFT);
	IntValue OVERLAY_INSET_X = OVERLAY.addInt("overlay_inset_x", 2);
	IntValue OVERLAY_INSET_Y = OVERLAY.addInt("overlay_inset_y", 2);
	DoubleValue OVERLAY_SCALE = OVERLAY.addDouble("overlay_scale", 1.0);
}
