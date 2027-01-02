package com.example.piglin;

import com.example.advancement.ModAdvancements;
import com.example.entity.NetherBandMember;
import com.example.siege.SiegeNight;
import com.example.threat.ThreatScale;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A band from the Nether that walks to the player's bed in the overworld.
 * Gold piglins, hell berserks with no armor, and adult hoglins that stay hoglins.
 * They do not fight each other. Piglins attack even if the player is wearing gold.
 *
 * <p>FIXED. The threat scale does not change this. The wait is its own counter:
 * one trip into the Nether is 14–18 days, the second cuts that to 4–6, the third to 1–2,
 * and the fourth brings them on the way home. Breaking the portal does not cancel the wait.
 *
 * <p>Spawn, the trip counter, and the walk live here.
 * Mixins only stop friendly fire, hoglin hunting, and the gold truce.
 */
public final class NetherBand {

	// ===================== SETTINGS (change these numbers) =====================

	/** False — no new bands. Ones already walking still finish the trip. */
	public static final boolean ENABLED = true;

	/**
	 * Days after the first Nether trip of a cycle. 14 and 18 = two to three weeks.
	 * One game day is 20 minutes, and sleeping counts. Lower = they come sooner after a single trip.
	 */
	public static final int FIRST_DAYS_MIN = 14;
	public static final int FIRST_DAYS_MAX = 18;

	/**
	 * The second trip replaces the wait with this many days from today, if that is sooner.
	 * 4 and 6 = under a week. A wait that was already shorter stays shorter.
	 */
	public static final int SECOND_DAYS_MIN = 4;
	public static final int SECOND_DAYS_MAX = 6;

	/**
	 * The third trip. 1 and 2 = tomorrow or the day after, if that is sooner than the current wait.
	 */
	public static final int THIRD_DAYS_MIN = 1;
	public static final int THIRD_DAYS_MAX = 2;

	/** Ordinary piglins in the band. 3 and 4 = three or four crossbows in gold. */
	public static final int PIGLIN_MIN = 3;
	public static final int PIGLIN_MAX = 4;

	/** Hell berserks. 1 and 2 = one or two. They wear no armor. The Nether spawn chance is unchanged. */
	public static final int BERSERK_MIN = 1;
	public static final int BERSERK_MAX = 2;

	/** Adult hoglins. 1 and 2 = one or two. They do not become zoglins. */
	public static final int HOGLIN_MIN = 1;
	public static final int HOGLIN_MAX = 2;

	/**
	 * Chance (0.0–1.0) that a band owed now is the skeleton band, not the piglin band.
	 * Rolled once when the wait ends, then kept until the band appears. 0.5 = even. 0 = piglins only. 1 = skeletons only.
	 */
	public static final float WITHER_BAND_CHANCE = 0.5f;

	/** Wither skeletons in the skeleton band. Always this many. No armor; the game gives them a stone sword. */
	public static final int WITHER_SKELETON_COUNT = 5;

	/**
	 * Health of each wither skeleton in the skeleton band, in half-hearts. 60 = 30 hearts.
	 * Vanilla is 20 (10 hearts). Higher = they take longer to cut down.
	 */
	public static final float WITHER_SKELETON_HEALTH = 60.0f;

	/**
	 * How far from the bed (or from the player, if there is no bed) they appear, in blocks.
	 * 32 and 48 = close enough to see, far enough that the world can finish drawing.
	 * Never closer than the minimum, including the tick they step out of a portal.
	 */
	public static final int SPAWN_DISTANCE_MIN = 32;
	public static final int SPAWN_DISTANCE_MAX = 48;

	/**
	 * A spawn spot farther than this from the player is rejected.
	 * 96 keeps them inside the distance where the game instantly deletes a mob (128).
	 * If the bed is farther away than this allows, the band waits until the player walks closer.
	 */
	public static final int SPAWN_DISTANCE_FROM_PLAYER_MAX = 96;

	/**
	 * How close to the remembered point counts as arrived, in blocks.
	 * 12 = the yard, not one block under the pillow. Lower = they crowd the bed.
	 */
	public static final int ARRIVE_BLOCKS = 12;

	/**
	 * Walk speed toward the point, as a fraction of that mob's own speed.
	 * 1.0 = normal walk. 1.5 = half again faster. 0.6 = a slow march.
	 */
	public static final float MARCH_SPEED = 1.0f;

	/**
	 * Once a player has been this close, the mob may despawn normally after the player leaves.
	 * 48 = they have been seen. Before that they stay, so a far bed does not lose the band.
	 */
	public static final double RELEASE_BLOCKS = 48.0;

	/**
	 * If a band member is already this close to the player, a second band does not appear.
	 * 96 = the yard is still busy. They wait until it is clear.
	 */
	public static final double NEARBY_BLOCKS = 96.0;

	/** How many directions to try on the ring. 16 = every 22 degrees. */
	public static final int RING_SLICES = 16;

	/** How many times to look for a spot for one member beside the first. */
	public static final int MEMBER_TRIES = 12;

	/** How far members may stand from the first spot, in blocks. 4 = a tight group. */
	public static final int CLUSTER_RADIUS = 4;

	// ========================================================================

	private NetherBand() {
	}

	/** End of an overworld tick. Nether and End do not run this. */
	public static void tick(ServerLevel level) {
		if (level.dimension() != Level.OVERWORLD) {
			return;
		}
		march(level);
		if (!ENABLED) {
			return;
		}
		NetherBandData data = NetherBandData.get(level);
		long today = ThreatScale.worldDay(level);
		if (!data.owed && data.dueDay >= 0L && today >= data.dueDay) {
			data.owed = true;
			data.withers = rollWithers(level.getRandom());
			data.setDirty();
		}
		if (!data.owed) {
			return;
		}
		if (trySpawn(level, data)) {
			data.resetCycle();
		}
	}

	/**
	 * A player stepped from the overworld into the Nether.
	 * The way home does not count again. Breaking the portal later does not undo this.
	 */
	public static void onEnterNether(ServerPlayer player) {
		if (!ENABLED || !(player.level() instanceof ServerLevel level)) {
			return;
		}
		ServerLevel overworld = level.getServer().overworld();
		NetherBandData data = NetherBandData.get(overworld);
		int next = data.entries + 1;
		if (next > 4) {
			next = 4;
		}
		data.entries = next;
		data.traveler = player.getUUID();
		long today = ThreatScale.worldDay(overworld);
		RandomSource random = overworld.getRandom();
		if (next == 1) {
			data.dueDay = today + rollDays(random, FIRST_DAYS_MIN, FIRST_DAYS_MAX);
			data.owed = false;
			data.immediate = false;
		} else if (next == 2) {
			data.dueDay = NetherBandSchedule.shorten(data.dueDay, today, rollDays(random, SECOND_DAYS_MIN, SECOND_DAYS_MAX));
		} else if (next == 3) {
			data.dueDay = NetherBandSchedule.shorten(data.dueDay, today, rollDays(random, THIRD_DAYS_MIN, THIRD_DAYS_MAX));
		} else {
			data.owed = true;
			data.immediate = true;
			data.dueDay = today;
			data.withers = rollWithers(random);
		}
		data.setDirty();
	}

	/** One line for the test command. */
	public static String status(ServerLevel level) {
		NetherBandData data = NetherBandData.get(level);
		long today = ThreatScale.worldDay(level.getServer().overworld());
		if (data.immediate && data.owed) {
			return "Nether band: " + data.entries + " trips, they appear on the way home (today " + today + ")";
		}
		if (data.owed) {
			return "Nether band: " + data.entries + " trips, overdue since day " + data.dueDay + " (today " + today + ")";
		}
		if (data.dueDay < 0L) {
			return "Nether band: no trip yet this cycle";
		}
		long left = data.dueDay - today;
		return "Nether band: " + data.entries + " trips, due world day " + data.dueDay
				+ " (" + left + " days, today " + today + ")";
	}

	/**
	 * Test command. Ignores the wait, the time of day, and a siege.
	 * Still will not stand on the player.
	 *
	 * @return false when there is no ground for them
	 */
	public static boolean summonFor(ServerLevel level, ServerPlayer player, boolean withers) {
		if (level.dimension() != Level.OVERWORLD) {
			return false;
		}
		return spawnFor(level, player, player.blockPosition(), withers);
	}

	/** Which band is owed: a coin with {@link #WITHER_BAND_CHANCE}. true = skeletons of the wither. */
	private static boolean rollWithers(RandomSource random) {
		return random.nextFloat() < WITHER_BAND_CHANCE;
	}

	/** True when this mob was placed in a Nether band. */
	public static boolean isMember(Entity entity) {
		return entity instanceof NetherBandMember member && member.evolvingthreats$isNetherBand();
	}

	private static boolean trySpawn(ServerLevel level, NetherBandData data) {
		if (level.getDifficulty() == Difficulty.PEACEFUL) {
			return false;
		}
		// The fourth-trip band ignores a siege. Scheduled bands still wait for the siege to end.
		if (!data.immediate && SiegeNight.isWindowOpen(level)) {
			return false;
		}
		if (!data.immediate && !level.isBrightOutside()) {
			return false;
		}
		ServerPlayer player = pickPlayer(level, data);
		if (player == null) {
			return false;
		}
		if (bandNearby(level, player)) {
			return false;
		}
		Home home = homeOf(level, player);
		// Bed chunk not loaded: do not wait. The band comes out around the player, same as when there is no bed.
		BlockPos destination = home.pos != null ? home.pos : player.blockPosition();
		// Fourth trip, and the bed is too far for a spot near the player: the band comes out around the player instead.
		double farFromBed = (double) SPAWN_DISTANCE_FROM_PLAYER_MAX * SPAWN_DISTANCE_FROM_PLAYER_MAX;
		if (data.immediate && home.pos != null && home.pos.distSqr(player.blockPosition()) > farFromBed) {
			destination = player.blockPosition();
		}
		return spawnAround(level, player, destination, data.withers) > 0;
	}

	private static boolean spawnFor(ServerLevel level, ServerPlayer player, BlockPos fallback, boolean withers) {
		Home home = homeOf(level, player);
		BlockPos destination = home.pos != null ? home.pos : fallback;
		return spawnAround(level, player, destination, withers) > 0;
	}

	@Nullable
	private static ServerPlayer pickPlayer(ServerLevel level, NetherBandData data) {
		ServerPlayer traveler = traveler(level, data.traveler);
		if (data.immediate) {
			return eligible(traveler, level) ? traveler : null;
		}
		if (eligible(traveler, level)) {
			return traveler;
		}
		List<ServerPlayer> home = new ArrayList<>();
		for (ServerPlayer player : level.players()) {
			if (eligible(player, level)) {
				home.add(player);
			}
		}
		if (home.isEmpty()) {
			return null;
		}
		return home.get(level.getRandom().nextInt(home.size()));
	}

	@Nullable
	private static ServerPlayer traveler(ServerLevel level, @Nullable UUID id) {
		if (id == null) {
			return null;
		}
		return level.getServer().getPlayerList().getPlayer(id);
	}

	private static boolean eligible(@Nullable ServerPlayer player, ServerLevel overworld) {
		return player != null
				&& player.isAlive()
				&& player.level() == overworld
				&& !player.isSpectator()
				&& !player.isCreative();
	}

	private static boolean bandNearby(ServerLevel level, ServerPlayer player) {
		AABB area = player.getBoundingBox().inflate(NEARBY_BLOCKS);
		return !level.getEntitiesOfClass(Mob.class, area, NetherBand::isMember).isEmpty();
	}

	/**
	 * The player's overworld bed or a charged respawn anchor, if that block is still there.
	 * A broken bed is not a home. World spawn is not a home.
	 * Unloaded bed: wait, do not pretend there is no bed.
	 */
	private static Home homeOf(ServerLevel level, ServerPlayer player) {
		ServerPlayer.RespawnConfig config = player.getRespawnConfig();
		if (config == null) {
			return Home.none();
		}
		LevelData.RespawnData respawn = config.respawnData();
		if (respawn.dimension() != Level.OVERWORLD) {
			return Home.none();
		}
		BlockPos pos = respawn.pos();
		if (!level.isLoaded(pos)) {
			return Home.unloaded();
		}
		BlockState state = level.getBlockState(pos);
		if (state.getBlock() instanceof BedBlock) {
			return Home.ready(pos);
		}
		if (state.getBlock() instanceof RespawnAnchorBlock
				&& state.getValue(RespawnAnchorBlock.CHARGE) > 0) {
			return Home.ready(pos);
		}
		return Home.none();
	}

	/** @return how many mobs actually appeared; 0 = no ground on the ring, or every spawn failed */
	private static int spawnAround(ServerLevel level, ServerPlayer player, BlockPos destination, boolean withers) {
		BlockPos center = findRingSpot(level, player, destination);
		if (center == null) {
			return 0;
		}
		RandomSource random = level.getRandom();
		List<EntityType<? extends Mob>> members = rollMembers(level, random, withers);
		int spawned = 0;
		boolean centerUsed = false;
		for (EntityType<? extends Mob> type : members) {
			BlockPos pos;
			if (!centerUsed) {
				pos = center;
				centerUsed = true;
			} else {
				pos = findMemberSpot(level, player, center, type);
			}
			if (pos == null) {
				continue;
			}
			if (spawnOne(level, pos, destination, type)) {
				spawned++;
			}
		}
		// One mark on the card: piglin band or wither band. The test command uses this same spawn.
		if (spawned > 0) {
			ModAdvancements.onNetherBand(player, withers);
		}
		return spawned;
	}

	private static List<EntityType<? extends Mob>> rollMembers(ServerLevel level, RandomSource random, boolean withers) {
		List<EntityType<? extends Mob>> members = new ArrayList<>();
		if (withers) {
			for (int i = 0; i < WITHER_SKELETON_COUNT; i++) {
				members.add(net.minecraft.world.entity.EntityTypes.WITHER_SKELETON);
			}
			return members;
		}
		int piglins = rollCount(random, PIGLIN_MIN, PIGLIN_MAX);
		int berserks = rollCount(random, BERSERK_MIN, BERSERK_MAX);
		int hoglins = rollCount(random, HOGLIN_MIN, HOGLIN_MAX);
		for (int i = 0; i < piglins; i++) {
			members.add(net.minecraft.world.entity.EntityTypes.PIGLIN);
		}
		for (int i = 0; i < berserks; i++) {
			if (HellBerserk.TYPE != null && com.example.extended.ExtendedFeatures.enabled(level)) {
				members.add(HellBerserk.TYPE);
			} else {
				members.add(net.minecraft.world.entity.EntityTypes.PIGLIN_BRUTE);
			}
		}
		for (int i = 0; i < hoglins; i++) {
			members.add(net.minecraft.world.entity.EntityTypes.HOGLIN);
		}
		return members;
	}

	@Nullable
	private static BlockPos findRingSpot(ServerLevel level, ServerPlayer player, BlockPos destination) {
		int slices = Math.max(4, RING_SLICES);
		int min = Math.max(1, SPAWN_DISTANCE_MIN);
		int max = Math.max(min, SPAWN_DISTANCE_MAX);
		BlockPos best = null;
		double bestAway = -1.0;
		for (int ring = 0; ring < 3; ring++) {
			double distance = max - ring * ((max - min) / 2.0);
			for (int slice = 0; slice < slices; slice++) {
				double angle = slice * (Math.PI * 2.0 / slices);
				int x = Mth.floor(destination.getX() + 0.5 + Math.cos(angle) * distance);
				int z = Mth.floor(destination.getZ() + 0.5 + Math.sin(angle) * distance);
				BlockPos surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
				if (!allowedSpot(level, player, surface, net.minecraft.world.entity.EntityTypes.PIGLIN)) {
					continue;
				}
				double away = player.distanceToSqr(Vec3.atBottomCenterOf(surface));
				if (away > bestAway) {
					best = surface;
					bestAway = away;
				}
			}
			if (best != null) {
				return best;
			}
		}
		return null;
	}

	@Nullable
	private static BlockPos findMemberSpot(ServerLevel level, ServerPlayer player, BlockPos center, EntityType<?> type) {
		RandomSource random = level.getRandom();
		int radius = Math.max(1, CLUSTER_RADIUS);
		for (int attempt = 0; attempt < MEMBER_TRIES; attempt++) {
			int dx = random.nextInt(radius * 2 + 1) - radius;
			int dz = random.nextInt(radius * 2 + 1) - radius;
			BlockPos surface = level.getHeightmapPos(
					Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
					center.offset(dx, 0, dz));
			if (allowedSpot(level, player, surface, type)) {
				return surface;
			}
		}
		return null;
	}

	private static boolean allowedSpot(ServerLevel level, ServerPlayer player, BlockPos feet, EntityType<?> type) {
		if (!canStand(level, feet, type)) {
			return false;
		}
		double away = player.distanceToSqr(Vec3.atBottomCenterOf(feet));
		double min = SPAWN_DISTANCE_MIN;
		double max = SPAWN_DISTANCE_FROM_PLAYER_MAX;
		return away >= min * min && away <= max * max;
	}

	private static boolean canStand(ServerLevel level, BlockPos feet, EntityType<?> type) {
		if (!level.isLoaded(feet) || !level.getWorldBorder().isWithinBounds(feet)) {
			return false;
		}
		BlockPos ground = feet.below();
		BlockState groundState = level.getBlockState(ground);
		if (groundState.getCollisionShape(level, ground).isEmpty()) {
			return false;
		}
		FluidState fluid = level.getFluidState(feet);
		if (!fluid.isEmpty()) {
			return false;
		}
		AABB body = type.getDimensions().makeBoundingBox(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
		return level.noCollision(body);
	}

	private static boolean spawnOne(ServerLevel level, BlockPos pos, BlockPos destination, EntityType<? extends Mob> type) {
		Entity created = type.create(level, EntitySpawnReason.EVENT);
		if (!(created instanceof Mob mob)) {
			return false;
		}
		double x = pos.getX() + 0.5;
		double z = pos.getZ() + 0.5;
		float yaw = (float) (Mth.atan2(destination.getZ() - z, destination.getX() - x) * (180.0 / Math.PI)) - 90.0f;
		mob.snapTo(x, pos.getY(), z, yaw, 0.0f);
		mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.EVENT, null);
		mob.setBaby(false);
		if (mob instanceof net.minecraft.world.entity.monster.skeleton.WitherSkeleton) {
			// Health only. Sword and enchants came from finalizeSpawn, same as any wither skeleton in the Nether.
			var health = mob.getAttribute(Attributes.MAX_HEALTH);
			if (health != null) {
				health.setBaseValue(WITHER_SKELETON_HEALTH);
				mob.setHealth(WITHER_SKELETON_HEALTH);
			}
		}
		if (mob instanceof AbstractPiglin piglin) {
			piglin.setImmuneToZombification(true);
		}
		if (mob instanceof Hoglin hoglin) {
			hoglin.setImmuneToZombification(true);
		}
		if (mob instanceof Piglin) {
			equipGold(mob);
			mob.setCanPickUpLoot(false);
		}
		mob.setPersistenceRequired();
		if (mob instanceof NetherBandMember member) {
			member.evolvingthreats$setNetherBand(true);
			member.evolvingthreats$setBandDestination(destination);
			member.evolvingthreats$setBandPersist(true);
		}
		level.addFreshEntity(mob);
		return true;
	}

	/**
	 * Four gold pieces. They do not drop. The crossbow from spawn is left alone. Berserks are not dressed.
	 * Gold is weaker than iron: a full set blocks less damage, so these piglins die sooner.
	 * The metal does not stop zombification. {@code setImmuneToZombification} does that.
	 */
	private static void equipGold(Mob mob) {
		mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
		mob.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.GOLDEN_CHESTPLATE));
		mob.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.GOLDEN_LEGGINGS));
		mob.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.GOLDEN_BOOTS));
		mob.setDropChance(EquipmentSlot.HEAD, 0.0f);
		mob.setDropChance(EquipmentSlot.CHEST, 0.0f);
		mob.setDropChance(EquipmentSlot.LEGS, 0.0f);
		mob.setDropChance(EquipmentSlot.FEET, 0.0f);
	}

	private static void march(ServerLevel level) {
		double reach = Math.max(NEARBY_BLOCKS, SPAWN_DISTANCE_FROM_PLAYER_MAX) + SPAWN_DISTANCE_MAX;
		for (ServerPlayer player : level.players()) {
			if (!player.isAlive()) {
				continue;
			}
			AABB area = player.getBoundingBox().inflate(reach);
			for (Mob mob : level.getEntitiesOfClass(Mob.class, area, NetherBand::isMember)) {
				guide(mob, player);
			}
		}
	}

	private static void guide(Mob mob, ServerPlayer player) {
		if (!(mob instanceof NetherBandMember member)) {
			return;
		}
		forgetAlly(mob);
		if (yieldsToFungus(mob)) {
			return;
		}
		BlockPos destination = member.evolvingthreats$getBandDestination();
		if (destination == null) {
			if (mob.distanceToSqr(player) <= RELEASE_BLOCKS * RELEASE_BLOCKS) {
				member.evolvingthreats$setBandPersist(false);
			}
			return;
		}
		if (mob.blockPosition().distSqr(destination) <= (double) ARRIVE_BLOCKS * ARRIVE_BLOCKS) {
			member.evolvingthreats$setBandDestination(null);
			return;
		}
		if (mob.getTarget() != null || fighting(mob)) {
			return;
		}
		rememberWalk(brainOf(mob), destination);
	}

	private static void forgetAlly(Mob mob) {
		LivingEntity target = mob.getTarget();
		if (isMember(target)) {
			mob.setTarget(null);
		}
		Brain<?> brain = brainOf(mob);
		if (brain == null) {
			return;
		}
		// getMemory throws if this mob's brain never registered that slot.
		// A hell berserk has an attack target and no "run away" memory.
		dropIfAlly(brain, MemoryModuleType.ATTACK_TARGET);
		dropIfAlly(brain, MemoryModuleType.AVOID_TARGET);
	}

	private static void dropIfAlly(Brain<?> brain, MemoryModuleType<LivingEntity> type) {
		if (!brain.hasMemoryValue(type)) {
			return;
		}
		brain.getMemory(type).ifPresent(remembered -> {
			if (isMember(remembered)) {
				brain.eraseMemory(type);
			}
		});
	}

	/** Warped fungus. The hoglin's own flee is left alone for that tick. */
	private static boolean yieldsToFungus(Mob mob) {
		Brain<?> brain = brainOf(mob);
		return brain != null && brain.hasMemoryValue(MemoryModuleType.NEAREST_REPELLENT);
	}

	private static boolean fighting(Mob mob) {
		Brain<?> brain = brainOf(mob);
		if (brain == null) {
			return false;
		}
		return brain.hasMemoryValue(MemoryModuleType.ATTACK_TARGET)
				|| brain.hasMemoryValue(MemoryModuleType.AVOID_TARGET);
	}

	private static void rememberWalk(@Nullable Brain<?> brain, BlockPos destination) {
		if (brain == null) {
			return;
		}
		brain.setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(destination, MARCH_SPEED, ARRIVE_BLOCKS));
	}

	@Nullable
	private static Brain<?> brainOf(Mob mob) {
		if (mob instanceof Piglin piglin) {
			return piglin.getBrain();
		}
		if (mob instanceof HellBerserk berserk) {
			return berserk.getBrain();
		}
		if (mob instanceof net.minecraft.world.entity.monster.piglin.PiglinBrute brute) {
			return brute.getBrain();
		}
		if (mob instanceof Hoglin hoglin) {
			return hoglin.getBrain();
		}
		return null;
	}

	/**
	 * Squad piglins attack a player in gold once they can see them.
	 * The brain would otherwise refuse. Called at the end of the piglin's own tick.
	 */
	public static void noticeGoldPlayer(Piglin piglin) {
		if (!isMember(piglin) || piglin.isBaby() || !(piglin.level() instanceof ServerLevel level)) {
			return;
		}
		Brain<Piglin> brain = piglin.getBrain();
		if (brain.hasMemoryValue(MemoryModuleType.ATTACK_TARGET)) {
			return;
		}
		double range = piglin.getAttributeValue(Attributes.FOLLOW_RANGE);
		Player player = level.getNearestPlayer(piglin, range);
		if (player == null || !piglin.canAttack(player) || !piglin.getSensing().hasLineOfSight(player)) {
			return;
		}
		brain.setMemory(MemoryModuleType.ATTACK_TARGET, (LivingEntity) player);
	}

	private static int rollDays(RandomSource random, int min, int max) {
		return rollCount(random, min, max);
	}

	private static int rollCount(RandomSource random, int min, int max) {
		int low = Math.max(0, min);
		int high = Math.max(low, max);
		return random.nextIntBetweenInclusive(low, high);
	}

	private record Home(boolean pending, @Nullable BlockPos pos) {
		static Home none() {
			return new Home(false, null);
		}

		static Home unloaded() {
			return new Home(true, null);
		}

		static Home ready(BlockPos pos) {
			return new Home(false, pos);
		}
	}
}
