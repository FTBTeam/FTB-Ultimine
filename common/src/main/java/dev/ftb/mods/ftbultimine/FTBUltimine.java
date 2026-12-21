package dev.ftb.mods.ftbultimine;

import dev.architectury.event.EventResult;
import dev.architectury.event.events.common.*;
import dev.architectury.hooks.level.entity.PlayerHooks;
import dev.architectury.networking.NetworkManager;
import dev.architectury.registry.ReloadListenerRegistry;
import dev.architectury.utils.value.IntValue;
import dev.ftb.mods.ftblibrary.config.manager.ConfigManager;
import dev.ftb.mods.ftblibrary.util.Lazy;
import dev.ftb.mods.ftbultimine.api.FTBUltimineAPI;
import dev.ftb.mods.ftbultimine.api.blockbreaking.RegisterBlockBreakHandlerEvent;
import dev.ftb.mods.ftbultimine.api.blockselection.RegisterBlockSelectionHandlerEvent;
import dev.ftb.mods.ftbultimine.api.crop.RegisterCropLikeEvent;
import dev.ftb.mods.ftbultimine.api.restriction.RegisterRestrictionHandlerEvent;
import dev.ftb.mods.ftbultimine.api.rightclick.RegisterRightClickHandlerEvent;
import dev.ftb.mods.ftbultimine.api.shape.RegisterShapeEvent;
import dev.ftb.mods.ftbultimine.api.shape.Shape;
import dev.ftb.mods.ftbultimine.api.shape.ShapeContext;
import dev.ftb.mods.ftbultimine.api.util.CanUltimineResult;
import dev.ftb.mods.ftbultimine.api.util.ItemCollector;
import dev.ftb.mods.ftbultimine.config.FTBUltimineClientConfig;
import dev.ftb.mods.ftbultimine.config.FTBUltimineServerConfig;
import dev.ftb.mods.ftbultimine.crops.CropLikeRegistry;
import dev.ftb.mods.ftbultimine.crops.VanillaCropLikeHandler;
import dev.ftb.mods.ftbultimine.integration.IntegrationHandler;
import dev.ftb.mods.ftbultimine.integration.acceldecay.AcceleratedDecay;
import dev.ftb.mods.ftbultimine.integration.acceldecay.LogBreakTracker;
import dev.ftb.mods.ftbultimine.net.FTBUltimineNet;
import dev.ftb.mods.ftbultimine.net.SendShapePacket;
import dev.ftb.mods.ftbultimine.net.SyncUltimineTimePacket;
import dev.ftb.mods.ftbultimine.net.SyncUltimineTimePacket.TimeType;
import dev.ftb.mods.ftbultimine.registry.ModAttributes;
import dev.ftb.mods.ftbultimine.rightclick.*;
import dev.ftb.mods.ftbultimine.shape.*;
import dev.ftb.mods.ftbultimine.utils.PlatformUtil;
import dev.ftb.mods.ftbultimine.utils.XPUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.function.Predicate;

public class FTBUltimine {
	private static FTBUltimine instance;

	public static final Logger LOGGER = LogManager.getLogger();

	private Map<UUID, FTBUltiminePlayerData> cachedDataMap;
	private final DropsAccumulator dropsAccumulator = new DropsAccumulator();

	public static final TagKey<Item> DENY_TAG = TagKey.create(Registries.ITEM, FTBUltimineAPI.id("excluded_tools"));
	public static final TagKey<Item> STRICT_DENY_TAG = TagKey.create(Registries.ITEM, FTBUltimineAPI.id("excluded_tools/strict"));
	public static final TagKey<Item> ALLOW_TAG = TagKey.create(Registries.ITEM, FTBUltimineAPI.id("included_tools"));

	public static final TagKey<Block> EXCLUDED_BLOCKS = TagKey.create(Registries.BLOCK, FTBUltimineAPI.id("excluded_blocks"));
	public static final TagKey<Block> BLOCK_WHITELIST = TagKey.create(Registries.BLOCK, FTBUltimineAPI.id("block_whitelist"));
	public static final TagKey<Block> TILLABLE_TAG = TagKey.create(Registries.BLOCK, FTBUltimineAPI.id("farmland_tillable"));
	public static final TagKey<Block> FLATTENABLE_TAG = TagKey.create(Registries.BLOCK, FTBUltimineAPI.id("shovel_flattenable"));
	public static final TagKey<Block> SINGLE_CROP_HARVESTING_BLACKLIST = TagKey.create(Registries.BLOCK, FTBUltimineAPI.id("single_crop_harvesting_blacklist"));

	private static boolean shapesRegistered = false;

	private static Predicate<Player> permissionOverride = player -> true;

	public static void setPermissionOverride(Predicate<Player> p) {
		permissionOverride = p;
	}

	public FTBUltimine() {
		instance = this;

		FTBUltimineAPI._init(FTBUltimineAPIImpl.INSTANCE);

		ConfigManager.getInstance().registerClientConfig(FTBUltimineClientConfig.CONFIG, FTBUltimineAPI.MOD_ID + ".client_settings");
		ConfigManager.getInstance().registerServerConfig(FTBUltimineServerConfig.CONFIG, FTBUltimineAPI.MOD_ID + ".server_settings",
				true, FTBUltimineServerConfig::onConfigChanged);

		FTBUltimineNet.init();
		ModAttributes.init();
		IntegrationHandler.init();

		ReloadListenerRegistry.register(PackType.SERVER_DATA, new DataReloadListener());

		LifecycleEvent.SETUP.register(this::commonSetup);
		PlayerEvent.PLAYER_JOIN.register(this::playerJoined);
		LifecycleEvent.SERVER_BEFORE_START.register(this::serverStarting);
		LifecycleEvent.SERVER_STOPPING.register(this::serverStopping);
		BlockEvent.BREAK.register(this::blockBroken);
		InteractionEvent.RIGHT_CLICK_BLOCK.register(this::blockRightClick);
		TickEvent.PLAYER_PRE.register(this::playerTick);
		EntityEvent.ADD.register(this::entityJoinedWorld);
		CommandRegistrationEvent.EVENT.register(FTBUltimineCommands::registerCommands);

		RegisterRightClickHandlerEvent.REGISTER.register(this::registerBuiltinHandlers);
		RegisterShapeEvent.REGISTER.register(this::registerBuiltinShapes);
		RegisterCropLikeEvent.REGISTER.register(this::registerCropHandlers);
	}

    public static FTBUltimine getInstance() {
        return instance;
    }

	private void commonSetup() {
		RegisterRestrictionHandlerEvent.REGISTER.invoker().register(RestrictionHandlerRegistry.INSTANCE);
		registerShapes();
	}

	/**
	 * Fire the shape registration event, once only. On a client this is called early, when key mappings are being
	 * registered, since the per-shape hotkeys need the full shape list by then; the later common setup call is a no-op.
	 */
	public static synchronized void registerShapes() {
		if (!shapesRegistered) {
			shapesRegistered = true;
			RegisterShapeEvent.REGISTER.invoker().register(ShapeRegistry.INSTANCE);
		}
	}

	private void registerBuiltinShapes(RegisterShapeEvent.Registry shapeRegistry) {
		shapeRegistry.register(new ShapelessShape());
		shapeRegistry.register(new SmallTunnelShape());
		shapeRegistry.register(new SmallSquareShape());
		shapeRegistry.register(new LargeTunnelShape());
		shapeRegistry.register(new MiningTunnelShape());
		shapeRegistry.register(new EscapeTunnelShape());
	}

	private void registerCropHandlers(RegisterCropLikeEvent.Dispatcher dispatcher) {
		dispatcher.registerHandler(VanillaCropLikeHandler.INSTANCE);
	}

	private void registerBuiltinHandlers(RegisterRightClickHandlerEvent.Dispatcher dispatcher) {
		dispatcher.registerHandler(AxeStripping.INSTANCE);
		dispatcher.registerHandler(ShovelFlattening.INSTANCE);
		dispatcher.registerHandler(FarmlandConversion.INSTANCE);
		dispatcher.registerHandler(CropHarvesting.INSTANCE);
	}

	@NotNull
	public FTBUltiminePlayerData getOrCreatePlayerData(Player player) {
		return cachedDataMap.computeIfAbsent(player.getUUID(), FTBUltiminePlayerData::new);
	}

	private void playerJoined(ServerPlayer serverPlayer) {
		NetworkManager.sendToPlayer(serverPlayer, new SyncUltimineTimePacket(FTBUltimineServerConfig.getUltimineCooldown(serverPlayer), TimeType.COOLDOWN));
	}

	private void serverStarting(MinecraftServer server) {
		cachedDataMap = new HashMap<>();
		RegisterRightClickHandlerEvent.REGISTER.invoker().register(RightClickDispatcher.getInstance());
		RegisterCropLikeEvent.REGISTER.invoker().register(CropLikeRegistry.getInstance());
		RegisterBlockBreakHandlerEvent.REGISTER.invoker().register(BlockBreakingRegistry.getInstance());
		RegisterBlockSelectionHandlerEvent.REGISTER.invoker().register(BlockSelectionRegistry.getInstance());
	}

	private void serverStopping(MinecraftServer server) {
		RightClickDispatcher.getInstance().clear();
		CropLikeRegistry.getInstance().clear();
		BlockBreakingRegistry.getInstance().clear();
		BlockSelectionRegistry.getInstance().clear();
	}

	public void setKeyPressed(ServerPlayer player, boolean pressed) {
		FTBUltiminePlayerData data = getOrCreatePlayerData(player);
		data.setPressed(pressed);
		data.clearCache();

		if (!data.isPressed()) {
			NetworkManager.sendToPlayer(player, SendShapePacket.adjustShapeOnly(data.getCurrentShapeIndex()));
		}
	}

	public void shapeSelected(ServerPlayer player, int shapeIndex) {
		if (shapeIndex >= 0 && shapeIndex < ShapeRegistry.INSTANCE.shapeCount()) {
			FTBUltiminePlayerData data = getOrCreatePlayerData(player);
			data.setShapeIndex(shapeIndex);
			data.clearCache();
			NetworkManager.sendToPlayer(player, SendShapePacket.adjustShapeOnly(data.getCurrentShapeIndex()));
		}
	}

	public void modeChanged(ServerPlayer player, boolean next) {
		FTBUltiminePlayerData data = getOrCreatePlayerData(player);
		data.cycleShape(next);
		data.clearCache();
		NetworkManager.sendToPlayer(player, SendShapePacket.adjustShapeOnly(data.getCurrentShapeIndex()));
	}

	/**
	 * Validates if a tool is correct to use. If the required tool config is on, we have to be either a {@link TieredItem}
	 * or have a max damage, or be added to the ALLOW_TAG.
	 *
	 * @param player player being checked
	 *
	 * @return if the player's equipped tool is valid to be used
	 */
	public static boolean isValidTool(Player player, BlockPos pos, BlockState state) {
		ItemStack mainHand = player.getMainHandItem();

		boolean hasAnyTool = !FTBUltimineServerConfig.REQUIRE_TOOL.get()
				|| !mainHand.isEmpty() && (mainHand.getItem() instanceof TieredItem || mainHand.isDamageableItem() || mainHand.is(ALLOW_TAG));
		if (!hasAnyTool) {
			return false;
		}

        //noinspection ConstantValue
        return !FTBUltimineServerConfig.REQUIRE_VALID_TOOL_FOR_BLOCK.get()
				|| !state.requiresCorrectToolForDrops()
				|| PlatformUtil.playerHasCorrectTool(player, pos, state);
	}

	/**
	 * Determines if the player is currently allowed to use Ultimine. Provides the reason it is not allowed as relevant.
	 * <p>
	 * Does not determine if there is a valid target for ultimine, hence the "ALLOWED" result pointing at the
	 * "no valid block" reason. If there is a result of ALLOWED and valid blocks returned from
	 * {@link FTBUltiminePlayerData#updateBlocks}, ultimine should be active and working.
	 *
	 * @param player Player to check status for
	 * @param state the blockstate being broken (or about to be broken)
	 * @return Result object with the reason that ultimine is not allowed.
	 */
	public CanUltimineResult canUltimine(Player player, BlockPos pos, BlockState state) {
		if (PlayerHooks.isFake(player) || player.getUUID() == null) {
			return CanUltimineResult.OTHER_RESTRICTION;
		}

		if (CooldownTracker.isOnCooldown(player)) {
			return CanUltimineResult.ON_COOLDOWN;
		}

		if (player.getFoodData().getFoodLevel() <= 0 && !player.isCreative()) {
			return CanUltimineResult.NO_FOOD;
		}

		if (!permissionOverride.test(player)) {
			return CanUltimineResult.NO_PERMISSION;
		}

		var mainHand = player.getMainHandItem();
		var offHand = player.getOffhandItem();
		/* Check if the current tool has a deny tag. strict deny applies to either hand. */
		if (mainHand.is(STRICT_DENY_TAG) || offHand.is(STRICT_DENY_TAG) || mainHand.is(DENY_TAG)) {
			return CanUltimineResult.BLOCKED_TOOL;
		}

        return isValidTool(player, pos, state) ?
				RestrictionHandlerRegistry.INSTANCE.canUltimine(player) :
				CanUltimineResult.NO_TOOL;
    }

	public EventResult blockBroken(Level world, BlockPos origPos, BlockState state, ServerPlayer player, @Nullable IntValue xp) {
		if (dropsAccumulator.isActive() || !canUltimine(player, origPos, state).isAllowed()) {
			return EventResult.pass();
		}
		FTBUltiminePlayerData data = getOrCreatePlayerData(player);

		if (!data.isPressed()) {
			return EventResult.pass();
		}

		HitResult hitResult = FTBUltiminePlayerData.rayTrace(player);
		if (!(hitResult instanceof BlockHitResult bhr) || hitResult.getType() != HitResult.Type.BLOCK) {
			return EventResult.pass();
		}

		data.clearCache();
		data.updateBlocks(player, origPos, bhr.getDirection(), false, FTBUltimineServerConfig.getMaxBlocks(player));

		if (!data.hasCachedPositions()) {
			return EventResult.pass();
		}

		double xpPerBlock = FTBUltimineServerConfig.getExperiencePerBlock(player);
		if (xpPerBlock > 0.0 && XPUtils.getPlayerXP(player) < Objects.requireNonNull(data.cachedPositions()).size() * xpPerBlock) {
			return EventResult.pass();
		}

		try {
			dropsAccumulator.start();
			breakBlocksInShape(world, origPos, state, player, bhr, data);
		} finally {
			dropsAccumulator.finish(player.serverLevel(), origPos);
		}

		data.clearCache();
		NetworkManager.sendToPlayer(player, SendShapePacket.adjustShapeAndBlockPos(data.getCurrentShapeIndex(), List.of()));

		return EventResult.interruptFalse();
	}

	private static void breakBlocksInShape(Level world, BlockPos origPos, BlockState state, ServerPlayer player, BlockHitResult bhr, FTBUltiminePlayerData data) {
		boolean hadItem = !player.getMainHandItem().isEmpty();
		Shape shape = data.getCurrentShape();
		float baseSpeed = state.getDestroySpeed(world, origPos);
		int blocksMined = 0;
		// snapshot the selected blocks, so we can detect positions altered by earlier breaks in this operation
		Map<BlockPos, Block> selectedBlocks = new HashMap<>();
		data.cachedPositions().forEach(p -> selectedBlocks.put(p, world.getBlockState(p).getBlock()));
		for (BlockPos pos : data.cachedPositions()) {
			BlockState state1 = world.getBlockState(pos);

			if (AcceleratedDecay.available && state1.is(BlockTags.LEAVES) && LogBreakTracker.INSTANCE.playerRecentlyBrokeLog(player, 1500L)) {
				// A kludge: if player recently mined a block and now leaves are breaking, and Accelerated Decay is installed,
				//   then this is almost certainly leaf decay, and not directly broken by the player
				// https://github.com/FTBTeam/FTB-Modpack-Issues/issues/7713
				world.destroyBlock(pos, true, player);
				continue;
			}

			if (state1.isAir() || !state1.is(selectedBlocks.get(pos))) {
				// block was removed or replaced as a side effect of an earlier break (multiblocks, block entities...)
				continue;
			}

			// Ignore hardness comparison when there's a shapeless match - this allows vein-mining of ores of different
			// hardness (e.g. iron ore & deepslate iron ore), but still prevents e.g. breaking obsidian by breaking an
			// adjacent stone block with a 3x3 shape.
			float destroySpeed = state1.getDestroySpeed(world, pos);
			boolean hardnessOK = destroySpeed >= 0 &&
					(destroySpeed <= baseSpeed || FTBUltimineServerConfig.MERGE_TAGS_SHAPELESS.match(state, state1));
            if (!player.isCreative() && (!hardnessOK || !isValidTool(player, pos, state1))) {
				continue;
			}
			if (!tryBreakOneBlock(player, pos, state1, shape, bhr) && FTBUltimineServerConfig.CANCEL_ON_BLOCK_BREAK_FAIL.get()) {
				break;
			}

			if (!player.isCreative()) {
				player.causeFoodExhaustion((float) (FTBUltimineServerConfig.getExhaustionPerBlock(player) * 0.005D));
				if (FTBUltimineAPI.isTooExhausted(player)) {
					break;
				}
			}

			ItemStack stack = player.getMainHandItem();
			if (hadItem && stack.isEmpty()) {
				break;
				// TODO update this if & when Tinkers updates to 1.21+
//			} else if (hadItem && stack.hasTag() && stack.getTag().getBoolean("tic_broken")) {
//				break;
			} else if (hadItem && FTBUltimineServerConfig.isToolTooDamagedToContinue(stack)) {
				break;
			}

			blocksMined++;
		}

		BlockBreakingRegistry.INSTANCE.getHandlers().forEach(h -> h.postBreak(player));

		if (!player.isCreative()) {
			CooldownTracker.setLastUltimineTime(player, System.currentTimeMillis());
			data.addPendingXPCost(player, Math.max(0, blocksMined - 1));
		}
	}

	private static boolean tryBreakOneBlock(ServerPlayer player, BlockPos pos, BlockState state, Shape shape, BlockHitResult bhr) {
		try {
			for (var handler : BlockBreakingRegistry.INSTANCE.getHandlers()) {
				switch (handler.breakBlock(player, pos, state, shape, bhr)) {
					case SUCCESS:
						return true;
					case FAIL:
						return false;
				}
			}
			return player.gameMode.destroyBlock(pos);
		} catch (Exception | StackOverflowError ex) {
			FTBUltimine.LOGGER.error("caught exception while trying to break block {} @ {} / {}",
					state, player.level().dimension().location(), pos, ex);
			return false;
		}
	}

	public EventResult blockRightClick(Player player, InteractionHand hand, BlockPos clickPos, Direction face) {
		if (PlayerHooks.isFake(player) && CropLikeRegistry.checkForSingleCropHarvesting(player, clickPos)) {
			// minor kludge: we don't normally allow fake players for ultimining, but single crop harvesting is an exception
			return EventResult.interruptTrue();
		}

		if (!(player instanceof ServerPlayer serverPlayer) || PlayerHooks.isFake(player) || player.getUUID() == null) {
			return EventResult.pass();
		}

		FTBUltiminePlayerData data = getOrCreatePlayerData(player);
		if (!data.isPressed()) {
			if (CropLikeRegistry.checkForSingleCropHarvesting(player, clickPos)) {
				return EventResult.interruptTrue();
			} else {
				return EventResult.pass();
			}
		}

		if (player.getFoodData().getFoodLevel() <= 0 && !player.isCreative()) {
			return EventResult.pass();
		}

		HitResult result = FTBUltiminePlayerData.rayTrace(serverPlayer);
		if (!(result instanceof BlockHitResult blockHitResult) || result.getType() != HitResult.Type.BLOCK) {
			return EventResult.pass();
		}

		data.clearCache();

		ShapeContext shapeContext = data.updateBlocks(serverPlayer, clickPos, blockHitResult.getDirection(), false, FTBUltimineServerConfig.getMaxBlocks(serverPlayer));
		if (shapeContext == null || !data.hasCachedPositions()) {
			return EventResult.pass();
		}

		int didWork = RightClickDispatcher.INSTANCE.dispatchRightClick(shapeContext, hand, data);
		if (didWork > 0) {
			serverPlayer.swing(hand);
			if (!player.isCreative()) {
				CooldownTracker.setLastUltimineTime(player, System.currentTimeMillis());
				data.addPendingXPCost(serverPlayer, Math.max(0, didWork - 1));
			}
			return EventResult.interruptTrue();
		} else {
			return EventResult.pass();
		}
	}

	public void playerTick(Player player) {
		if (player instanceof ServerPlayer serverPlayer) {
			FTBUltiminePlayerData data = getOrCreatePlayerData(player);
			data.checkBlocks(serverPlayer, true, () -> FTBUltimineServerConfig.getMaxBlocks(serverPlayer));
			data.takePendingXP(serverPlayer);
		}
	}

	public EventResult entityJoinedWorld(Entity entity, Level level) {
		return dropsAccumulator.handleEntity(entity, level) ? EventResult.interruptFalse() : EventResult.pass();
	}

	private static class DataReloadListener implements ResourceManagerReloadListener {
		@Override
		public void onResourceManagerReload(ResourceManager resourceManager) {
			BlockMatcher.TagCache.onReload();
		}
	}

	/// Keeps track of blocks and exp orbs that are dropped while an ultimining operation is in progress.
	private static class DropsAccumulator {
		private boolean isBreakingBlock;
		private int tempBlockDroppedXp;
		private final Lazy<ItemCollector> tempBlockDropsList = Lazy.of(ItemCollector::new);

		public void start() {
			isBreakingBlock = true;
			tempBlockDroppedXp = 0;
			tempBlockDropsList.get().clear();
		}

		public void finish(ServerLevel level, BlockPos origPos) {
			isBreakingBlock = false;
			tempBlockDropsList.get().drop(level, origPos);
			tempBlockDropsList.get().clear();
			if (tempBlockDroppedXp > 0) {
				level.addFreshEntity(new ExperienceOrb(level, origPos.getX() + 0.5D, origPos.getY() + 0.5D, origPos.getZ() + 0.5D, tempBlockDroppedXp));
			}
		}

		public boolean handleEntity(Entity entity, Level level) {
			// Other mods may have already intercepted this event to do similar absorption;
			//  the only way to be sure if the entity is still valid is to check if it's alive,
			//  and hope other mods killed the entity if they've absorbed it.
			if (entity.isAlive() && level instanceof ServerLevel && isBreakingBlock) {
				if (entity instanceof ItemEntity item) {
					if (!item.getItem().isEmpty()) {
						tempBlockDropsList.get().add(item.getItem());
						item.setItem(ItemStack.EMPTY);
					}
					return true;
				} else if (entity instanceof ExperienceOrb orb) {
					tempBlockDroppedXp += orb.getValue();
					entity.kill();
					return true;
				}
			}
			return false;
		}

		public boolean isActive() {
			return isBreakingBlock;
		}
	}
}
