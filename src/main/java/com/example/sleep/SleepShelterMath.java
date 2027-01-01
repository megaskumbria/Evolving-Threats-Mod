package com.example.sleep;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * How well a bed is defended against the night.
 *
 * <p>Three scores, each with its own ceiling, so one cheap trick cannot buy full safety:
 * <ul>
 * <li>House: what stands between the bed and the open sky.</li>
 * <li>Yard: what the night has to get past on top of that: fences, walls, moats.</li>
 * <li>Light: how much of the ground around the house is lit.</li>
 * </ul>
 * Chance to be woken = 100% - house - yard - light, never below {@link #MIN_PERCENT}.
 * With nothing at all in the way it is 100%, whatever the light.
 *
 * <p>Examples: a villager hut 15 → 85%. A stone house with an iron door 25 → 75%.
 * The same house with a stone wall, a moat, and a lit yard: 25 + 40 + 25 → 10%.
 *
 * <p>Obstacles are counted, not blocks: a wall one block thick and six blocks thick is one obstacle.
 * Only the weakest way counts. The search starts at the bed and takes the cheapest route outward,
 * so a gap in a fence or an open door is what the night uses. It is done twice: the cheapest way to
 * the open sky is the house, and whatever the cheapest complete way costs on top of that is the yard.
 * A house wall that is also the outer wall of the base therefore counts like any other wall.
 *
 * <p>No Minecraft types here, so the numbers can be tested without starting the game.
 * What each block counts as is decided in {@link SleepShelter}.
 */
public final class SleepShelterMath {

	// ===================== SETTINGS (change these numbers) =====================

	/** false — beds work as in the normal game. */
	public static final boolean ENABLED = true;

	// ----- The three scores, in percent taken off the wake chance -----

	/**
	 * Most the house can take off.
	 * 25 = one stone wall or iron door is already the ceiling: a house alone goes down to 75%.
	 * Higher = a house alone protects better. Lower = you need a yard and light.
	 */
	public static final double HOUSE_MAX = 25.0;

	/**
	 * Most the fences, walls, and moats around the house can take off.
	 * 40 = two lines, for example a stone wall (25) and a moat (15).
	 * Higher = rings around the base matter more.
	 */
	public static final double YARD_MAX = 40.0;

	/**
	 * Most light can take off when the yard has a barrier.
	 * 25 = a fully lit yard behind a fence or wall. Half of the ground lit = about 13.
	 */
	public static final double LIGHT_MAX = 25.0;

	/**
	 * Most light can take off when the yard has no barrier.
	 * 10 = torches around a bare hut help, but do not replace a wall.
	 * 0 = light only counts behind a fence, wall, or moat.
	 */
	public static final double LIGHT_MAX_NO_YARD = 10.0;

	/**
	 * The chance of being woken never goes below this percent.
	 * 10 = a fortress still fails about one night in ten. It does not become zero.
	 */
	public static final double MIN_PERCENT = 10.0;

	// ----- What one obstacle is worth, in percent -----

	/** Fence, cobblestone wall block, glass pane, iron bars, closed gate. 15 = like a wooden door. */
	public static final double FENCE_POINTS = 15.0;

	/** Closed door that opens by hand. 15 = a villager hut is 85%. Higher = the hut is safer. */
	public static final double WOOD_DOOR_POINTS = 15.0;

	/** Closed iron door. 25 = as good as stone. Stone walls with a wooden door are only worth the door. */
	public static final double IRON_DOOR_POINTS = 25.0;

	/** Wall, roof, or floor of earth, wood, sand, or glass. 15 = 85%. */
	public static final double SOFT_WALL_POINTS = 15.0;

	/** Stone or brick (anything mined with a pickaxe). 25 = 75%. */
	public static final double STONE_WALL_POINTS = 25.0;

	/** Obsidian or bedrock. Above HOUSE_MAX it only matters in the yard. Never broken. */
	public static final double TOUGH_WALL_POINTS = 30.0;

	/** A ditch, deep water, or lava that has to be jumped over. 15 = like a fence. */
	public static final double MOAT_POINTS = 15.0;

	// ----- Where the house ends and the yard begins -----

	/**
	 * The house ends at the first open sky that is at least this big, in blocks of ground.
	 * 40 = a hole in the roof or a small roofless pen is still the house. A 7x7 courtyard is yard.
	 * Higher = a fence needs more open room between it and the house to count as a yard fence.
	 */
	public static final int OPEN_AREA = 40;

	// ----- Shape of the search -----

	/**
	 * How far from the bed the yard reaches, in blocks.
	 * 60 = a fence at the edge of a large plot still counts.
	 */
	public static final int RADIUS = 60;

	/**
	 * How far up and down from the bed the path may go, in blocks.
	 * 384 = the whole world height, so the way from the surface into a deep dugout is always found.
	 * Depth does not protect: a lid of any thickness is one obstacle.
	 */
	public static final int VERTICAL = 384;

	/**
	 * Thickest wall that can still be broken through sideways, in blocks.
	 * 8 = a wall up to 8 thick is one obstacle, and the night does not tunnel through a hill.
	 * The lid straight above the bed has no such limit.
	 */
	public static final int MAX_THICK = 8;

	/**
	 * Thickest floor that can be broken through from below, in blocks.
	 * 2 = an upper floor, or a floor with a hollow right under it, is a way in.
	 * A cave deeper than that does not count, so it cannot get around a yard wall.
	 */
	public static final int MAX_FLOOR = 2;

	/**
	 * Widest ditch, water, or lava that can be jumped over, in blocks.
	 * 4 = a wider moat cannot be crossed at all. It still counts as one moat.
	 */
	public static final int MAX_GAP = 4;

	/**
	 * How far a mob can drop down on the way in, in blocks.
	 * 3 = higher ground next to a wall lets them over it, and an open pit is no protection.
	 */
	public static final int MAX_DROP = 3;

	// ----- Light -----

	/**
	 * Ground this bright counts as lit.
	 * 8 = within about 6 blocks of a torch. Open night ground is about 4.
	 */
	public static final int LIT_LIGHT = 8;

	/**
	 * Light is measured on the ground from this far from the bed...
	 * 6 = the floor of a small house is left out.
	 */
	public static final int LIGHT_FROM = 6;

	/**
	 * ...out to this far, in blocks.
	 * 24 = about 1700 blocks of ground. Higher = more torches are needed for the same bonus.
	 */
	public static final int LIGHT_RADIUS = 24;

	// ========================================================================

	/** Enough for the ground inside the circle, plus ladders and a few cave floors. */
	private static final int VISIT_CAP = 80_000;

	/** One crossing never looks farther than this. Only a guard against endless wall-ditch patterns. */
	private static final int CROSS_CAP = 64;

	/** Added to walls and fences so that when one is worth the same as a door, the door is what breaks. */
	private static final double TIE = 0.001;

	private static final int[][] DIRECTIONS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

	private SleepShelterMath() {
	}

	public enum Kind {
		AIR,
		SOFT,
		STONE,
		TOUGH,
		FENCE,
		WOOD_DOOR,
		IRON_DOOR,
		/** Ladder. Walked, not broken. */
		CLIMB,
		/** Not a floor and not a wall. It is jumped over, like a ditch. */
		LAVA,
		/** Chunk not loaded. The search ends here so it does not load chunks. */
		UNLOADED
	}

	/** What the search is allowed to ask about the world. Coordinates are real block positions. */
	public interface View {
		int NO_GROUND = Integer.MIN_VALUE;

		Kind kind(int x, int y, int z);

		/** Torch light on this block, 0–15. The sky is not counted: it is night. */
		int light(int x, int y, int z);

		/** First empty block above the highest thing in this column. Leaves do not count. */
		int topY(int x, int z);

		/** Height a mob would stand at on top of the land here, or NO_GROUND (water, lava, not loaded). */
		int groundY(int x, int z);
	}

	/**
	 * The first door, fence, or wall on the way in, counted from the bed. At most two blocks.
	 * A door stores both halves. A wall stores the inner block and the one above it
	 * when that block is solid, otherwise the next block along the path.
	 * Null when there was nothing to break (open ground, a moat).
	 */
	public record Breach(int x, int y, int z, int x2, int y2, int z2, boolean second) {
		static Breach one(int x, int y, int z) {
			return new Breach(x, y, z, 0, Integer.MIN_VALUE, 0, false);
		}

		static Breach two(int x, int y, int z, int x2, int y2, int z2) {
			return new Breach(x, y, z, x2, y2, z2, true);
		}
	}

	/**
	 * The finished score for one bed.
	 *
	 * @param house    percent taken off by the house, 0 to HOUSE_MAX
	 * @param yard     percent taken off by fences, walls, and moats on top of the house, 0 to YARD_MAX
	 * @param light    percent taken off by light, 0 to LIGHT_MAX
	 * @param litShare share of the ground around the house that is lit, 0.0–1.0
	 * @param breach   the door or wall that gives way on a failed night, or null
	 */
	public record Defense(double house, double yard, double light, double litShare, Breach breach) {
		public double wakeChance() {
			return SleepShelterMath.wakeChance(house, yard, light);
		}
	}

	/**
	 * Chance that the night wakes the sleeper, from 0.10 to 1.0.
	 * Nothing in the way → 1.0. House 15 → 0.85. House 25, yard 25, light 22 → 0.28.
	 */
	public static double wakeChance(double house, double yard, double light) {
		if (house <= 0.0 && yard <= 0.0) {
			return 1.0;
		}
		return Math.max(MIN_PERCENT, 100.0 - house - yard - light) / 100.0;
	}

	public static Defense evaluate(View view, int ox, int oy, int oz) {
		Route house = new Search(view, ox, oy, oz, false).run();
		Route whole = new Search(view, ox, oy, oz, true).run();
		// A walk that never gets away (a pillar, a very wide moat) is worth one more moat.
		// For the house that only happens if it never even reached the sky.
		double housePoints = house.points() + (house.sealed() && !house.outside() ? MOAT_POINTS : 0.0);
		double wholePoints = whole.points() + (whole.sealed() ? MOAT_POINTS : 0.0);
		double houseScore = Math.round(Math.min(housePoints, HOUSE_MAX));
		double yardScore = Math.round(Math.max(0.0, Math.min(wholePoints - housePoints, YARD_MAX)));

		double litShare = litShare(view, ox, oz);
		double light = 0.0;
		if (houseScore > 0.0 || yardScore > 0.0) {
			double ceiling = yardScore > 0.0 ? LIGHT_MAX : LIGHT_MAX_NO_YARD;
			light = Math.round(Math.min(ceiling, LIGHT_MAX * litShare));
		}
		// What gives way is on the weakest complete way, not just the weakest way out of the house.
		Breach breach = whole.breach() != null ? whole.breach() : house.breach();
		return new Defense(houseScore, yardScore, light, litShare, breach);
	}

	/** Share of the ground around the house that is lit, 0.0–1.0. */
	private static double litShare(View view, int ox, int oz) {
		int lit = 0;
		int ground = 0;
		for (int dx = -LIGHT_RADIUS; dx <= LIGHT_RADIUS; dx++) {
			for (int dz = -LIGHT_RADIUS; dz <= LIGHT_RADIUS; dz++) {
				double away = horizontal(dx, dz);
				if (away <= LIGHT_FROM || away > LIGHT_RADIUS) {
					continue;
				}
				int y = view.groundY(ox + dx, oz + dz);
				if (y == View.NO_GROUND) {
					continue;
				}
				ground++;
				if (view.light(ox + dx, y, oz + dz) >= LIT_LIGHT) {
					lit++;
				}
			}
		}
		return ground == 0 ? 0.0 : (double) lit / ground;
	}

	/**
	 * Out in the open: sky above, and at least OPEN_AREA blocks of open sky connected to it.
	 * A hole in a roof or a small roofless pen is not the outside.
	 */
	private static boolean outdoors(View view, int x, int y, int z) {
		// y + 1: the bed itself is in its own column.
		if (view.topY(x, z) > y + 1) {
			return false;
		}
		ArrayDeque<int[]> next = new ArrayDeque<>();
		Set<Long> seen = new HashSet<>();
		next.add(new int[] {x, z});
		seen.add(key(x, 0, z));
		int area = 0;
		while (!next.isEmpty()) {
			int[] column = next.removeFirst();
			if (++area >= OPEN_AREA) {
				return true;
			}
			for (int[] direction : DIRECTIONS) {
				int nx = column[0] + direction[0];
				int nz = column[1] + direction[1];
				// Roofs and walls two high stop the spread by height. Fences and doors are low, so by kind.
				if (view.topY(nx, nz) > y + 1 || isThin(view.kind(nx, y, nz)) || !seen.add(key(nx, 0, nz))) {
					continue;
				}
				next.add(new int[] {nx, nz});
			}
		}
		return false;
	}

	/**
	 * The cheapest way one walk found.
	 *
	 * @param sealed  nothing gets all the way out; points is what stands on the way that gets farthest
	 * @param outside that way had been under the open sky
	 */
	private record Route(double points, boolean sealed, boolean outside, Breach breach) {
	}

	/**
	 * One walk outward from the bed to the edge of the yard, looking for the cheapest way.
	 * The walk for the whole way pays for every obstacle.
	 * The house walk pays only until it first gets out under open sky. After that it pays nothing but
	 * has to stay under the sky, so it cannot go up through a roof, come back down into the house, and
	 * leave by the door for free. It still has to reach the edge, so a roof nobody can climb is no way out.
	 */
	private static final class Search {
		private final View view;
		private final int ox;
		private final int oy;
		private final int oz;
		/** true: the whole way, everything is paid for. false: only the house is. */
		private final boolean whole;
		private final PriorityQueue<Node> queue = new PriorityQueue<>();
		/** Cheapest cost per block, kept apart for "still indoors" and "has been outside". */
		private final Map<Long, Double> bestIndoors = new HashMap<>();
		private final Map<Long, Double> bestOutside = new HashMap<>();

		Search(View view, int ox, int oy, int oz, boolean whole) {
			this.view = view;
			this.ox = ox;
			this.oy = oy;
			this.oz = oz;
			this.whole = whole;
		}

		Route run() {
			offer(ox, oy, oz, 0.0, null, outdoors(view, ox, oy, oz), false);
			int popped = 0;
			Node farthest = null;
			while (!queue.isEmpty()) {
				Node node = queue.poll();
				if (node.cost > best(node.outside).getOrDefault(node.key, Double.POSITIVE_INFINITY) + 1.0e-9) {
					continue;
				}
				if (node.exit) {
					return new Route(node.cost, false, node.outside, node.breach);
				}
				if (++popped > VISIT_CAP) {
					// Gave up while the cheap paths were still open. Treat that as no defense
					// rather than as a sealed room.
					return new Route(0.0, false, false, null);
				}
				// A way that got out under the sky beats a longer dead end in a cave.
				if (farthest == null || (node.outside == farthest.outside ? node.away > farthest.away : node.outside)) {
					farthest = node;
				}
				for (int[] direction : DIRECTIONS) {
					step(node, direction[0], direction[1]);
				}
				climb(node);
				if (node.x == ox && node.z == oz) {
					column(node, 1);
					column(node, -1);
				}
			}
			// The first node is the bed itself, so there is always a farthest one.
			return new Route(farthest.cost, true, farthest.outside, farthest.breach);
		}

		/** One step: level, one up or down, a drop from higher ground, or through something. */
		private void step(Node from, int dx, int dz) {
			int x = from.x + dx;
			int y = from.y;
			int z = from.z + dz;
			Kind kind = view.kind(x, y, z);
			if (kind == Kind.UNLOADED) {
				offer(x, y, z, from.cost, from.breach, from.outside, true);
				return;
			}
			boolean walked = stand(from, x, y, z, from.cost, from.breach);
			walked |= stand(from, x, y + 1, z, from.cost, from.breach);
			walked |= stand(from, x, y - 1, z, from.cost, from.breach);
			// Higher ground next to us: they can drop from it onto the cell we are in.
			for (int up = 2; up <= MAX_DROP; up++) {
				if (!roomy(view.kind(from.x, y + up, from.z)) || !roomy(view.kind(from.x, y + up + 1, from.z))) {
					break;
				}
				stand(from, x, y + up, z, from.cost, from.breach);
			}
			if (isObstacle(kind) || !walked) {
				cross(from, x, y, z, dx, dz);
			}
		}

		/** A ladder joins the floors. It is not a wall. */
		private void climb(Node from) {
			Kind here = view.kind(from.x, from.y, from.z);
			if (here == Kind.CLIMB || view.kind(from.x, from.y + 1, from.z) == Kind.CLIMB) {
				stand(from, from.x, from.y + 1, from.z, from.cost, from.breach);
			}
			if (here == Kind.CLIMB || view.kind(from.x, from.y - 1, from.z) == Kind.CLIMB) {
				stand(from, from.x, from.y - 1, from.z, from.cost, from.breach);
			}
		}

		/**
		 * Straight on through whatever is in the way: a fence, a door, a wall, a ditch.
		 * One unbroken run of blocks is one obstacle, priced by its strongest block.
		 * One ditch is one obstacle. It ends at the first place a person can stand.
		 */
		private void cross(Node from, int x, int y, int z, int dx, int dz) {
			double cost = from.cost;
			Breach breach = from.breach;
			double wall = 0.0;
			int thick = 0;
			int wide = 0;
			for (int i = 0; i < CROSS_CAP; i++, x += dx, z += dz) {
				Kind kind = view.kind(x, y, z);
				if (kind == Kind.UNLOADED) {
					offer(x, y, z, cost + wall, breach, from.outside, true);
					return;
				}
				if (isObstacle(kind)) {
					// A ledge on the far side of a ditch: they can land on top of it.
					if (wide > 0) {
						stand(from, x, y + 1, z, cost, breach);
						wide = 0;
					}
					if (++thick > MAX_THICK) {
						return;
					}
					if (charged(from)) {
						wall = Math.max(wall, price(kind));
						if (breach == null) {
							breach = holeFor(view, x, y, z, kind, dx, 0, dz);
						}
					}
					continue;
				}
				cost += wall;
				wall = 0.0;
				thick = 0;
				boolean landed = stand(from, x, y, z, cost, breach);
				landed |= stand(from, x, y + 1, z, cost, breach);
				landed |= stand(from, x, y - 1, z, cost, breach);
				if (landed || !isGap(view, x, y, z)) {
					return;
				}
				if (wide == 0 && charged(from)) {
					cost += MOAT_POINTS;
				}
				if (++wide > MAX_GAP) {
					return;
				}
			}
		}

		/**
		 * Straight up or down the bed's own column, through a lid or a floor.
		 * Stops at the first place a person can stand, and the walk continues from there.
		 * Upward there is no thickness limit: depth does not protect a dugout.
		 * Downward only a floor up to MAX_FLOOR thick is broken.
		 */
		private void column(Node from, int dir) {
			double cost = from.cost;
			double layer = 0.0;
			int thick = 0;
			Breach breach = from.breach;
			for (int y = from.y + dir; Math.abs(y - oy) <= VERTICAL; y += dir) {
				Kind kind = view.kind(from.x, y, from.z);
				if (kind == Kind.UNLOADED) {
					return;
				}
				if (canStand(view, from.x, y, from.z)) {
					stand(from, from.x, y, from.z, cost + layer, breach);
					return;
				}
				if (isObstacle(kind) || kind == Kind.LAVA) {
					if (dir < 0 && ++thick > MAX_FLOOR) {
						return;
					}
					if (charged(from)) {
						layer = Math.max(layer, price(kind));
						if (breach == null && isObstacle(kind)) {
							breach = holeFor(view, from.x, y, from.z, kind, 0, dir, 0);
						}
					}
					continue;
				}
				cost += layer;
				layer = 0.0;
				thick = 0;
			}
		}

		/** The house walk stops paying once it has been out in the open. */
		private boolean charged(Node from) {
			return whole || !from.outside;
		}

		/** Stand here and keep walking. @return false when there is no room to stand */
		private boolean stand(Node from, int x, int y, int z, double cost, Breach breach) {
			if (Math.abs(y - oy) > VERTICAL || !canStand(view, x, y, z)) {
				return false;
			}
			// Once out, the house walk does not go back under a roof.
			if (!whole && from.outside && view.topY(x, z) > y + 1) {
				return true;
			}
			boolean outside = from.outside || outdoors(view, x, y, z);
			offer(x, y, z, cost, breach, outside, horizontal(x - ox, z - oz) > RADIUS);
			return true;
		}

		private void offer(int x, int y, int z, double cost, Breach breach, boolean outside, boolean exit) {
			long key = key(x, y, z);
			if (cost >= best(outside).getOrDefault(key, Double.POSITIVE_INFINITY) - 1.0e-9) {
				return;
			}
			best(outside).put(key, cost);
			queue.add(new Node(key, cost, x, y, z, horizontal(x - ox, z - oz), breach, outside, exit));
		}

		private Map<Long, Double> best(boolean outside) {
			return outside ? bestOutside : bestIndoors;
		}
	}

	private static boolean canStand(View view, int x, int y, int z) {
		if (!roomy(view.kind(x, y, z)) || !roomy(view.kind(x, y + 1, z))) {
			return false;
		}
		Kind below = view.kind(x, y - 1, z);
		return isSolid(below) || below == Kind.CLIMB;
	}

	/** Air, or a ladder, which a body can occupy. */
	private static boolean roomy(Kind kind) {
		return kind == Kind.AIR || kind == Kind.CLIMB;
	}

	private static boolean isSolid(Kind kind) {
		return kind == Kind.SOFT || kind == Kind.STONE || kind == Kind.TOUGH;
	}

	/** A barrier that is low or narrow: a fence or a door. */
	private static boolean isThin(Kind kind) {
		return kind == Kind.FENCE || kind == Kind.WOOD_DOOR || kind == Kind.IRON_DOOR;
	}

	/** Something that has to be broken to get past. */
	private static boolean isObstacle(Kind kind) {
		return isSolid(kind) || isThin(kind);
	}

	/** Nothing to walk on but open above: a ditch, deep water, or lava. It can be jumped, not broken. */
	private static boolean isGap(View view, int x, int y, int z) {
		if (!roomy(view.kind(x, y + 1, z))) {
			return false;
		}
		Kind feet = view.kind(x, y, z);
		Kind below = view.kind(x, y - 1, z);
		return feet == Kind.LAVA || (roomy(feet) && (roomy(below) || below == Kind.LAVA));
	}

	private static double price(Kind kind) {
		return switch (kind) {
			case FENCE -> FENCE_POINTS + TIE;
			case WOOD_DOOR -> WOOD_DOOR_POINTS;
			case IRON_DOOR -> IRON_DOOR_POINTS;
			case SOFT -> SOFT_WALL_POINTS + TIE;
			case STONE -> STONE_WALL_POINTS + TIE;
			case TOUGH -> TOUGH_WALL_POINTS + TIE;
			case LAVA -> MOAT_POINTS;
			default -> 0.0;
		};
	}

	/** A door is both halves. A fence is the block they step through, plus another fence above it. */
	private static Breach opening(View view, int x, int y, int z, Kind kind) {
		if (kind == Kind.WOOD_DOOR || kind == Kind.IRON_DOOR) {
			return Breach.two(x, y, z, x, y + 1, z);
		}
		if (isThin(view.kind(x, y + 1, z))) {
			return Breach.two(x, y, z, x, y + 1, z);
		}
		return Breach.one(x, y, z);
	}

	/**
	 * The first block on the way in, and a second one so the hole is about as tall as a player.
	 * The second block is the one above when the barrier is tall, otherwise the next block along the path.
	 */
	private static Breach holeFor(View view, int x, int y, int z, Kind kind, int dx, int dy, int dz) {
		if (isThin(kind)) {
			return opening(view, x, y, z, kind);
		}
		if (isSolid(view.kind(x, y + 1, z))) {
			return Breach.two(x, y, z, x, y + 1, z);
		}
		int nx = x + dx;
		int ny = y + dy;
		int nz = z + dz;
		if (isSolid(view.kind(nx, ny, nz))) {
			return Breach.two(x, y, z, nx, ny, nz);
		}
		return Breach.one(x, y, z);
	}

	private static double horizontal(int dx, int dz) {
		return Math.sqrt((double) dx * dx + (double) dz * dz);
	}

	private static long key(int x, int y, int z) {
		return (((long) x & 0x3FFFFFFL) << 38) | (((long) y & 0xFFFL) << 26) | ((long) z & 0x3FFFFFFL);
	}

	private static final class Node implements Comparable<Node> {
		final long key;
		final double cost;
		final int x;
		final int y;
		final int z;
		/** Sideways distance from the bed. */
		final double away;
		final Breach breach;
		/** The path to here has already been out in the open. */
		final boolean outside;
		final boolean exit;

		Node(long key, double cost, int x, int y, int z, double away, Breach breach, boolean outside, boolean exit) {
			this.key = key;
			this.cost = cost;
			this.x = x;
			this.y = y;
			this.z = z;
			this.away = away;
			this.breach = breach;
			this.outside = outside;
			this.exit = exit;
		}

		/** Cheapest first. Among equal ones the farthest first, so an open way out is found quickly. */
		@Override
		public int compareTo(Node other) {
			int byCost = Double.compare(this.cost, other.cost);
			return byCost != 0 ? byCost : Double.compare(other.away, this.away);
		}
	}
}
