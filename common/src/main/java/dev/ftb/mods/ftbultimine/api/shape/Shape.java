package dev.ftb.mods.ftbultimine.api.shape;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.ApiStatus;

import java.util.List;

public interface Shape {
	/// {@return a unique identifier for this shape, in your mod's namespace}
	Identifier getName();

	/// Compute the actual blocks which should be broken in this ultimining operation.
	/// @param context the shape context, which provides information about this operation
	/// @return a list of block positions to attempt to break
	List<BlockPos> getBlocks(ShapeContext context);

	/// Most shapes have a specific layout, e.g. 3x3, or 3x3 tunnel. If this is a "shapeless" shape, i.e. the actual
	/// blocks matched depend on the block being broken, override this to return true.
	///
	/// @return true if the effective blocks chosen depend on the initial broken block type, false if the shape never changes
	default boolean isIndeterminateShape() {
		return false;
	}

	/// The name of the keybind used to select this shape. Keybinds are in the `ftbultimine:shapes` category.
	@ApiStatus.NonExtendable
	default String getKeybindName() {
		return "select_shape." + getName().toLanguageKey();
	}

	/// The translation key for this shape's name. This is shared with the shape's selection keybind, so there is only
	/// one translation to provide per shape: `key.ftbultimine.shapes.select_shape.<namespace>.<path>`
	@ApiStatus.NonExtendable
	default String getTranslationKey() {
		return "key.ftbultimine.shapes." + getKeybindName();
	}

	@ApiStatus.NonExtendable
	default MutableComponent getDisplayName() {
		return Component.translatable(getTranslationKey());
	}

	@ApiStatus.NonExtendable
	default boolean isDefault() {
		return false;
	}
}