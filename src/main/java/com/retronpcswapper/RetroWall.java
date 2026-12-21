/*
 * Copyright (c) 2026, AJD
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE LIABLE FOR
 * ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 * LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
 * ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.retronpcswapper;

import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import lombok.Getter;
import net.runelite.api.gameval.ObjectID;

/**
 * The live Varrock stone walls - and the buttresses against them - drawn in the 2005 brick texture, and how each definition builds its
 * model: the model per wall type and the definition's own mirror, contour, scale, offset,
 * recolors and lighting, which the client applies after the quarter turns. ObjectComposition exposes none of
 * this, so it is listed here; {@code RetroWallTableTest} checks it against the live cache.
 * <p>
 * The repainted meshes are bundled at {@link com.retronpcswapper.inject.RetroAssetBundle#REPAINTED_WALL_KEY_BASE}
 * plus the {@link #meshKey}.
 */
@Getter
public final class RetroWall
{
	/** A town's walls, each with its own toggle and its own idea of which colors are its stone. */
	public enum Family
	{
		/** Gray stone, unsaturated. */
		VARROCK
		{
			@Override
			public boolean isStone(int color)
			{
				return saturation(color) == 0;
			}
		},
		/**
		 * Varrock's poor quarter, a dirtier brick on both sides in 2005: the grays, the tinted grays
		 * laid over them and the room side's plaster, 8377 upstairs.
		 */
		VARROCK_POOR
		{
			@Override
			public boolean isStone(int color)
			{
				int hue = color >> 10 & 63;
				int light = color & 127;
				return saturation(color) == 0 || hue == 10 && saturation(color) == 1 && light <= 39 || color == 8377;
			}

			@Override
			public int texture()
			{
				return 23;
			}

			@Override
			public int capColor()
			{
				return 9098;
			}

			@Override
			public int keyOffset()
			{
				return 500_000;
			}
		},
		/**
		 * Falador's warm white stone. Its rooms are plastered a near-white gray and skirted a darker
		 * beige, l61, both kept.
		 */
		FALADOR
		{
			@Override
			public boolean isStone(int color)
			{
				int hue = color >> 10 & 63;
				int light = color & 127;
				return saturation(color) == 1 && hue >= 5 && hue <= 8 && light >= 64;
			}
		},
		/**
		 * Varrock's roofs: nothing repainted, the shingle swapped for what {@link RetroRoofMaterials}
		 * holds for the tile.
		 */
		VARROCK_ROOF
		{
			@Override
			public boolean isStone(int color)
			{
				return false;
			}

			@Override
			public int texture()
			{
				return SHINGLE_TEXTURE;
			}
		},
		/**
		 * Gypsy Aris' tent: no stone and no texture, its canvas and trim recoloured to the 2005
		 * tent's white and red.
		 */
		VARROCK_TENT
		{
			@Override
			public boolean isStone(int color)
			{
				return false;
			}

			@Override
			public int keyOffset()
			{
				return 1_000_000;
			}

			@Override
			public int repainted(int color)
			{
				switch ((short) color)
				{
					case -27442:
					case -27421:
					case -27417:
						return TENT_CANVAS;
					case -22109:
					case -21990:
					case -21855:
					case -6615:
					case -1493:
						return TENT_STRIPE;
					default:
						return color;
				}
			}
		};

		/** Whether an unlit face colour, packed HSL, is the stone that is repainted. */
		public abstract boolean isStone(int color);

		/** The texture the stone is repainted in. */
		public int texture()
		{
			return 2;
		}

		/** The colour of the flat tops, which take no texture. */
		public int capColor()
		{
			return 24;
		}

		/** Added to a model id for its mesh key: apart where a model is repainted two ways. */
		public int keyOffset()
		{
			return 0;
		}

		/** A face colour as the family's 2005 look has it, for the colours it changes outright. */
		public int repainted(int color)
		{
			return color;
		}

		private static int saturation(int color)
		{
			return color >> 7 & 7;
		}
	}

	/**
	 * A 2005 window: the wall decorations that hung outside and inside, by 2005 object id. Live
	 * cuts its windows into the wall itself.
	 */
	@Getter
	public enum Window
	{
		PLAIN(1821, 1821),
		CURTAINED(1823, 1823),
		SHUTTERED(1826, 1826),
		/** Latticed, with curtains in the colours the house hung. */
		HOUSE(1828, 1830),
		CASTLE(1828, 1832),
		CHURCH(1848, 1848),
		ARROW_SLIT(1938, 1938);

		private final int outside;
		private final int inside;

		Window(int outside, int inside)
		{
			this.outside = outside;
			this.inside = inside;
		}
	}

	/** Added to a {@link #meshKey} for the same wall with its 2005 window. */
	public static final int WINDOW_KEY_OFFSET = 250_000;

	/**
	 * Added to a key, once per step, for a variant of the same mesh: a wall with arrow slits on its
	 * faces, by {@link #SLIT_FRONT} and {@link #SLIT_BACK}, or the tent wall with its pole.
	 */
	public static final int VARIANT_KEY_STEP = 2_000_000;

	/** The 2005 arrow slit, a wall decoration, by 2005 object id. */
	public static final int ARROW_SLIT = 1938;

	/** A slit on the face a wall turns to its own tile, and on the one it turns away. */
	public static final int SLIT_FRONT = 1;
	public static final int SLIT_BACK = 2;

	/** The 2005 tent's white canvas and red stripe. */
	public static final int TENT_CANVAS = 103;
	public static final int TENT_STRIPE = 914;

	/** The 2005 tent pole, a model of its own, leaning on each straight wall but the middle of a side. */
	public static final int TENT_POLE = 1998;
	public static final int TENT_POLE_VARIANT = 1;
	/** Quarter turns from a tent wall's own frame to its pole's. */
	public static final int TENT_POLE_TURNS = 3;
	/** The middle of the tent. */
	public static final int TENT_X = 3203;
	public static final int TENT_Y = 3424;

	/** The wall placement types a definition can carry a model for, in {@link #models} order. */
	public static final int[] TYPES = {0, 1, 2, 3, 9};

	static final int TYPE_CORNER = 2;
	static final int TYPE_DIAGONAL = 9;
	static final int TYPE_CENTREPIECE = 10;

	/** Roof pieces, placement types 12 to 21: one model per type, like a wall's. */
	public static final int FIRST_ROOF = 12;
	public static final int LAST_ROOF = 21;

	/** The live roofs' shingle, which no 2005 roof wore. */
	public static final int SHINGLE_TEXTURE = 45;

	private static final int[] NONE = {-1, -1, -1, -1, -1};

	/** Parts bundled as they are, not repainted: the buttress's grass tuft, grey until recoloured green. */
	private static final Set<Integer> KEPT = Collections.singleton(24643);

	/** Slitted walls with no back face to hang a slit on. */
	private static final Set<Integer> BACKLESS = new java.util.HashSet<>(Arrays.asList(24671, 24674, 24675, 24684));

	private static final List<RetroWall> WALLS = Collections.unmodifiableList(Arrays.asList(
		wall(ObjectID.FAI_VARROCK_CASTLE_INTERIOR, new int[]{15235, 15238, 15239, -1, 15240}).offset(0, 1, 0).slits(),
		wall(ObjectID.FAI_VARROCK_CASTLE_INTERIOR_TERM, new int[]{15247, -1, -1, -1, 15248}).slits(),
		wall(ObjectID.FAI_VARROCK_CASTLE_INTERIOR_MIRROR, new int[]{15246, 24652, -1, -1, 24653}).slits(),
		wall(ObjectID.FAI_VARROCK_CASTLE_INTERIOR_OFFSET, new int[]{15235, 15238, 15239, -1, 15240}).offset(0, -56, 0).slits(),
		wall(ObjectID.FAI_VARROCK_CASTLE_INTERIOR_RESIZE, new int[]{15235, 15238, 15239, -1, 15240}).scaled(128, 130, 128).offset(0, 2, 0).slits(),
		wall(ObjectID.FAI_VARROCK_CASTLE_INTERIOR_TERM_RESIZE, new int[]{15247, -1, -1, -1, 15248}).scaled(128, 130, 128).offset(0, 2, 0),
		wall(ObjectID.FAI_VARROCK_CASTLE_INTERIOR_SHARELIGHT, new int[]{15235, 15238, 15239, -1, 15240}).slits(),
		wall(ObjectID.FAI_VARROCK_CASTLE_INTERIOR_MIRROR1, new int[]{-1, -1, -1, -1, 24651}),
		wall(ObjectID.FAI_VARROCK_CASTLE_INTERIOR_WINDOW_LARGE, new int[]{15245, -1, -1, -1, -1}).offset(0, 1, 0).window(Window.CASTLE, 15235, -1),
		wall(ObjectID.FAI_VARROCK_CASTLE_INTERIOR_WINDOW_LARGE_OFFSET, new int[]{15245, -1, -1, -1, -1}).offset(0, -56, 0).window(Window.CASTLE, 15235, -1),
		wall(ObjectID.FAI_VARROCK_CASTLE_INTERIOR_WINDOW_CHURCH, new int[]{24659, -1, -1, -1, -1}).window(Window.CHURCH, 15235, -1),
		wall(ObjectID.FAI_VARROCK_CASTLE_INTERIOR_WINDOW, new int[]{15249, -1, -1, -1, -1}).window(Window.PLAIN, 15235, -1),
		wall(ObjectID.FAI_VARROCK_CASTLE_INTERIOR_PUB_WINDOW, new int[]{24656, -1, -1, -1, -1}),
		wall(ObjectID.FAI_VARROCK_CASTLE_INTERIOR_PUB_WINDOW_JOIN_RIGHT, new int[]{24657, -1, -1, -1, -1}),
		wall(ObjectID.FAI_VARROCK_CASTLE_INTERIOR_PUB_WINDOW_JOIN_LEFT, new int[]{24657, -1, -1, -1, -1}).mirrored(),
		wall(ObjectID.FAI_VARROCK_CASTLE_INTERIOR_TERM_RIGHT, new int[]{24658, -1, -1, -1, -1}),
		wall(ObjectID.FAI_VARROCK_CASTLE_INTERIOR_TERM_LEFT, new int[]{24658, -1, -1, -1, -1}).mirrored(),
		wall(ObjectID.FAI_VARROCK_CASTLE_INTERIOR_CUSTOM, new int[]{-1, -1, -1, -1, 24649}),
		wall(ObjectID.FAI_VARROCK_CASTLE_INTERIOR_MIRROR_TERM_LIP, new int[]{24655, -1, -1, -1, -1}),
		wall(ObjectID.FAI_VARROCK_CASTLE_INTERIOR_MIRROR_TERM_LIP_MIRROR, new int[]{24655, -1, -1, -1, -1}).mirrored(),
		wall(ObjectID.FAI_VARROCK_CASTLE_GARDEN_FILL, new int[]{24646, -1, -1, -1, -1}),
		wall(ObjectID.FAI_VARROCK_CASTLE_GARDEN_FILL_2, new int[]{24647, -1, -1, -1, -1}),
		wall(ObjectID.FAI_VARROCK_CASTLE_ARCH_L, new int[]{24701, -1, -1, -1, -1}).offset(0, 1, 0).lit(25, 0).drawnContrast(625),
		wall(ObjectID.FAI_VARROCK_CASTLE_ARCH_R, new int[]{24701, -1, -1, -1, -1}).mirrored().offset(0, 1, 0).lit(25, 0).drawnContrast(625),
		wall(ObjectID.FAI_VARROCK_CASTLE_ARCH_TOP, new int[]{24702, -1, -1, -1, -1}).mirrored().offset(0, 1, 0).lit(25, 0).drawnContrast(625),
		wall(ObjectID.FAI_VARROCK_CASTLE_BATTLEMENT, new int[]{24661, 24662, 24663, -1, 24664}).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_CASTLE_BATTLEMENT_HILLSKEW, new int[]{24661, 24662, 24663, -1, 24664}).contoured().offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_CASTLE_BATTLEMENT_HILLSKEW_SHARELIGHT, new int[]{24661, 24662, 24663, -1, 24664}).contoured().offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_CASTLE_BATTLEMENT_CAPPED, new int[]{24665, 24666, -1, -1, 24667}).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_CASTLE_WALLS_BATTLEMENT_TERM, new int[]{24670, -1, -1, -1, -1}).mirrored().contoured().recolored(new short[]{-27591, -27595, -27599, -27603, -27607, -27611}, new short[]{10287, 10283, 10279, 10275, 10270, 10266}),
		wall(ObjectID.FAI_VARROCK_CASTLE_WALLS_BATTLEMENT_TERM_MIRROR, new int[]{24670, -1, -1, -1, -1}).contoured().recolored(new short[]{-27591, -27595, -27599, -27603, -27607, -27611}, new short[]{10287, 10283, 10279, 10275, 10270, 10266}),
		wall(ObjectID.FAI_VARROCK_CASTLE_BATTLEMENT_JOIN, NONE).centrepiece(24644).contoured().recolored(new short[]{-27591, -27595, -27599, -27603, -27607, -27611}, new short[]{10287, 10283, 10279, 10275, 10270, 10266}),
		wall(ObjectID.FAI_VARROCK_CASTLE_INT_FENCE_JOIN, new int[]{24648, -1, -1, -1, -1}).contoured().recolored(new short[]{6684, 6932, 6930}, new short[]{7587, 7582, 7706}),
		poor(ObjectID.FAI_VARROCK_POOR_CASTLE_JOIN, new int[]{24752, -1, -1, -1, -1}).offset(0, 32, 0),
		wall(ObjectID.FAI_VARROCK_CASTLE_WALL_TOPPED_LOW_MEM, NONE).centrepiece(24686).contoured().scaled(128, 130, 128).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_CASTLE_WALL_TOPPED_LOW_MEM_CENTER, NONE).centrepiece(24687).contoured().scaled(128, 130, 128).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_CASTLE_WALL_TOPPED_LOW_MEM_SPECIAL, NONE).centrepiece(24693).contoured().offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_CASTLE_WALL_TOPPED_LOW_MEM_QUARTER, NONE).centrepiece(24692).contoured().scaled(128, 130, 128).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_CASTLE_WALL_TOPPED_LOW_MEM_END, NONE).centrepiece(24689).contoured().scaled(128, 130, 128).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_CASTLE_WALL_TOPPED_LOW_MEM_END2, NONE).centrepiece(24690).contoured().scaled(128, 130, 128).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_CASTLE_WALL_TOPPED_LOW_MEM_END3, NONE).centrepiece(24691).contoured().scaled(128, 130, 128).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_CASTLE_WALL_TOPPED_LOW_MEM_WALL, NONE).centrepiece(24694).contoured().scaled(128, 130, 128).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_CASTLE_WALL_TOPPED_LOW_MEM_CORNER, NONE).centrepiece(24688).contoured().scaled(128, 130, 128).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_CASTLE_WALL_TOPPED_LOW_MEM_CORNER_MIRROR, NONE).centrepiece(24688).mirrored().contoured().scaled(128, 130, 128).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_CASTLE_WALLS_BATTLE_INT_FILLER_R, NONE).centrepiece(24660),
		wall(ObjectID.FAI_VARROCK_CASTLE_WALLS_BATTLE_INT_FILLER_L, NONE).centrepiece(24660).mirrored(),
		wall(ObjectID.FAI_VARROCK_CASTLE_BATTLEMENT_SHAPE_8_RIGHT, NONE).centrepiece(24668).contoured().recolored(new short[]{-27591, -27595, -27599, -27603, -27607, -27611}, new short[]{10287, 10283, 10279, 10275, 10270, 10266}),
		wall(ObjectID.FAI_VARROCK_CASTLE_BATTLEMENT_SHAPE_8_LEFT, NONE).centrepiece(24668).mirrored().contoured().recolored(new short[]{-27591, -27595, -27599, -27603, -27607, -27611}, new short[]{10287, 10283, 10279, 10275, 10270, 10266}),
		wall(ObjectID.FAI_VARROCK_CASTLE_BATTLEMENT_SHAPE_8_RIGHT_2, NONE).centrepiece(24654).contoured().recolored(new short[]{-27591, -27595, -27599, -27603, -27607, -27611}, new short[]{10287, 10283, 10279, 10275, 10270, 10266}),
		wall(ObjectID.FAI_VARROCK_CASTLE_BATTLEMENT_SHAPE_8_LEFT_2, NONE).centrepiece(24654).mirrored().contoured().recolored(new short[]{-27591, -27595, -27599, -27603, -27607, -27611}, new short[]{10287, 10283, 10279, 10275, 10270, 10266}),
		wall(ObjectID.FAI_VARROCK_CASTLE_BATTLEMENT_SHAPE_8_LEFT_WALL, NONE).centrepiece(24669).mirrored().contoured().recolored(new short[]{-27591, -27595, -27599, -27603, -27607, -27611}, new short[]{10287, 10283, 10279, 10275, 10270, 10266}),
		wall(ObjectID.FAI_VARROCK_CASTLE_BATTLEMENT_JOIN_MIRROR, NONE).centrepiece(24644).mirrored().contoured().recolored(new short[]{-27591, -27595, -27599, -27603, -27607, -27611}, new short[]{10287, 10283, 10279, 10275, 10270, 10266}),
		wall(ObjectID.FAI_VARROCK_CASTLE_INT_FENCE_JOIN_MIRROR, new int[]{24648, -1, -1, -1, -1}).mirrored().contoured().recolored(new short[]{6684, 6932, 6930}, new short[]{7587, 7582, 7706}),
		wall(ObjectID.FAI_VARROCK_SMALL_WALL_CASTLE_FIT_RIGHT, NONE).centrepiece(25111).mirrored().contoured(),
		wall(ObjectID.FAI_VARROCK_CASTLE_CAPPED, new int[]{-1, 24645, -1, -1, -1}).contoured().scaled(128, 130, 128),
		wall(ObjectID.FAI_VARROCK_CASTLE_WALL_NO_BACK, new int[]{24671, 24672, 24673, -1, 24674}).scaled(128, 130, 128).slits(),
		wall(ObjectID.FAI_VARROCK_CASTLE_WALL_NO_BACK_HILLSKEW, new int[]{24671, 24672, 24673, -1, 24674}).contoured().scaled(128, 130, 128).slits(),
		wall(ObjectID.FAI_VARROCK_CASTLE_WALL_NO_BACK_BUTRESS, new int[]{24675, -1, -1, -1, -1}).scaled(128, 130, 128).slits(),
		wall(ObjectID.FAI_VARROCK_CASTLE_WALL_TOPPED, new int[]{24681, 24682, 24683, -1, 24684}).contoured().scaled(128, 130, 128).offset(0, 2, 0).slits(),
		wall(ObjectID.FAI_VARROCK_CASTLE_WALL_TOPPED_EDGE, new int[]{24685, -1, -1, -1, -1}).contoured().scaled(128, 130, 128).offset(0, 3, 0).slits(),
		wall(ObjectID.FAI_VARROCK_CASTLE_WALL_TOPPED_SPECIAL, new int[]{-1, -1, -1, -1, 24695}).contoured().offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_CASTLEWALL, new int[]{15250, 15251, 15252, 15253, 15254}).offset(0, 1, 0).slits(),
		wall(ObjectID.FAI_VARROCK_CASTLEWALL_TERM_LEFT, new int[]{24679, -1, -1, -1, -1}).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_CASTLEWALL_TERM_RIGHT, new int[]{24680, -1, -1, -1, -1}).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_CASTLE_WALLS_WINDOW, new int[]{24696, -1, -1, -1, -1}).window(Window.ARROW_SLIT, 15250, -1),
		wall(ObjectID.FAI_VARROCKWALL, new int[]{15015, 15016, 15017, 15018, 15019}).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCKWALL_HILLSKEW, new int[]{15015, 15016, 15017, 15018, 15019}).contoured().offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_INTERIORWALL, new int[]{25096, 25097, 25098, -1, 25099}).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_INTERIORWALL_TERM, new int[]{25100, -1, 25101, -1, 25102}).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_INTERIORWALL_BLACK, new int[]{25096, 25097, 25098, -1, 25099}).offset(0, 1, 0).recolored(new short[]{8377, 7587, 7706}, new short[]{0, 0, 0}),
		wall(ObjectID.FAI_VARROCK_INTERIORWALL_BLACK_TOP, new int[]{-1, -1, -1, -1, 25087}).offset(0, 1, 0).recolored(new short[]{8377, 7587, 7706}, new short[]{0, 0, 0}),
		wall(ObjectID.FAI_VARROCK_INTERIOR_WINDOW, new int[]{25104, -1, -1, -1, -1}).offset(0, 1, 0).window(Window.HOUSE, 25096, -1),
		wall(ObjectID.FAI_VARROCK_INTERIOR_WINDOW_TYPE1, new int[]{25104, -1, -1, -1, -1}).offset(0, 1, 0).window(Window.HOUSE, 25096, -1),
		wall(ObjectID.FAI_VARROCK_INTERIOR_WINDOW_TALL, new int[]{25127, -1, -1, -1, 25128}).offset(0, 1, 0).window(Window.HOUSE, 25096, 25099),
		wall(ObjectID.FAI_VARROCK_INTERIOR_WINDOW_TALL_TERM, new int[]{25126, -1, -1, -1, 25129}).offset(0, 1, 0).window(Window.HOUSE, 25100, 25102),
		wall(ObjectID.FAI_VARROCK_INTERIOR_WINDOW_SHUTTERS, new int[]{25103, -1, -1, -1, -1}).offset(0, 1, 0).window(Window.SHUTTERED, 25096, -1),
		poor(ObjectID.FAI_VARROCK_POOR_WALL, new int[]{24764, 24765, 24766, -1, 24767}).offset(0, 1, 0),
		poor(ObjectID.FAI_VARROCK_POOR_WALL_LVL2, new int[]{25096, 25097, 25098, -1, 25099}).recolored(new short[]{8377, 7706, 7587}, new short[]{10407, 8078, 7954}),
		poor(ObjectID.FAI_VARROCK_POOR_WALL_WINDOW1, new int[]{24788, -1, -1, -1, -1}).offset(0, 1, 0).window(Window.PLAIN, 24764, -1),
		poor(ObjectID.FAI_VARROCK_POOR_WALL_WINDOW2, new int[]{24787, -1, -1, -1, -1}).offset(0, 1, 0).window(Window.CURTAINED, 24764, -1),
		poor(ObjectID.FAI_VARROCK_POOR_WALL_TERM, new int[]{24770, -1, 24771, -1, 24772}).offset(0, 1, 0),
		poor(ObjectID.FAI_VARROCK_POOR_WALL_HOLES, new int[]{24760, -1, -1, -1, -1}).offset(0, 1, 0),
		poor(ObjectID.FAI_VARROCK_POOR_WALL_DOUBLE_JOINL, new int[]{24769, -1, -1, -1, -1}).offset(0, 1, 0),
		poor(ObjectID.FAI_VARROCK_POOR_WALL_DOUBLE_JOINR, new int[]{24769, -1, -1, -1, -1}).mirrored().offset(0, 1, 0),
		poor(ObjectID.FAI_VARROCK_POOR_WINDOW_LVL2_INTERIOR, new int[]{24789, -1, -1, -1, -1}).window(Window.PLAIN, 25096, -1),
		poor(ObjectID.FAI_VARROCK_WALLS_POOR_CRUMBLE, new int[]{24782, -1, 24783, -1, -1}).contoured(),
		poor(ObjectID.FAI_VARROCK_WALLS_POOR_CRUMBLE_LEFT, new int[]{24782, -1, 24783, -1, -1}).mirrored().contoured(),
		poor(ObjectID.FAI_VARROCK_WALLS_POOR_CRUMBLE_INV, new int[]{24784, -1, -1, -1, -1}).contoured(),
		poor(ObjectID.FAI_VARROCK_WALLS_POOR_CRUMBLE_INV_LEFT, new int[]{24784, -1, -1, -1, -1}).mirrored().contoured(),
		poor(ObjectID.FAI_VARROCK_POOR_WALL_TOP, new int[]{24773, 24774, -1, -1, -1}).offset(0, 1, 0),
		poor(ObjectID.FAI_VARROCK_POOR_WALL_TOP_ACTIVE, new int[]{24773, 24774, -1, -1, -1}).offset(0, 1, 0),
		poor(ObjectID.FAI_VARROCK_POOR_WALL_DOUBLE, new int[]{24755, 24756, 24757, -1, -1}).offset(0, 1, 0),
		poor(ObjectID.FAI_VARROCK_POOR_WALL_DOUBLE_TERM, new int[]{24758, -1, -1, -1, -1}).offset(0, 1, 0),
		poor(ObjectID.FAI_VARROCK_POOR_INT_FENCE_JOIN, new int[]{24763, -1, -1, -1, -1}).offset(0, 1, 0).recolored(new short[]{6684, 6932, 6930}, new short[]{7587, 7582, 7706}),
		poor(ObjectID.FAI_VARROCK_POOR_INT_FENCE_JOIN_MIRROR, new int[]{24763, -1, -1, -1, -1}).mirrored().offset(0, 1, 0).recolored(new short[]{6684, 6932, 6930}, new short[]{7587, 7582, 7706}),
		poor(ObjectID.FAI_VARROCK_POOR_WALL_LVL2_DOUBLE, new int[]{25085, 25089, 25090, -1, 25091}).recolored(new short[]{8377, 7706, 7587}, new short[]{10407, 8078, 7954}),
		poor(ObjectID.FAI_VARROCK_POOR_WALL_LVL2_OFFSET1, new int[]{25096, 25097, 25098, -1, 25099}).offset(0, 28, 0).recolored(new short[]{8377, 7706, 7587}, new short[]{10407, 8078, 7954}),
		poor(ObjectID.FAI_VARROCK_POOR_WALL_LVL2_OFFSET2, new int[]{25096, 25097, 25098, -1, 25099}).offset(0, 14, 0).recolored(new short[]{8377, 7706, 7587}, new short[]{10407, 8078, 7954}),
		poor(ObjectID.FAI_VARROCK_WALLS_POOR_CRUMBLE_DOUBLE, new int[]{24753, -1, -1, -1, -1}).contoured(),
		poor(ObjectID.FAI_VARROCK_WALLS_POOR_CRUMBLE_DOUBLE_LEFT, new int[]{24753, -1, -1, -1, -1}).mirrored().contoured(),
		poor(ObjectID.FAI_VARROCK_WALLS_POOR_CRUMBLE_DOUBLE_SMALL, new int[]{24749, -1, -1, -1, -1}).contoured(),
		poor(ObjectID.FAI_VARROCK_WALLS_POOR_CRUMBLE_SMALL, new int[]{24785, -1, -1, -1, -1}).contoured(),
		poor(ObjectID.FAI_VARROCK_WALLS_POOR_CRUMBLE_SMALL_LEFT, new int[]{24785, -1, -1, -1, -1}).mirrored().contoured(),
		poor(ObjectID.FAI_VARROCK_WALLS_POOR_CRUMBLE_SMALL_INV, new int[]{24786, -1, -1, -1, -1}).contoured(),
		poor(ObjectID.FAI_VARROCK_WALLS_POOR_CRUMBLE_SMALL_INV_LEFT, new int[]{24786, -1, -1, -1, -1}).mirrored().contoured(),
		poor(ObjectID.FAI_VARROCK_WALLS_POOR_CRUMBLE_LVL2_SMALL, new int[]{24792, -1, -1, -1, -1}).contoured(),
		poor(ObjectID.FAI_VARROCK_WALLS_POOR_CRUMBLE_LVL2, new int[]{24793, -1, -1, -1, -1}).contoured(),
		poor(ObjectID.FAI_VARROCK_WALLS_POOR_CRUMBLE_LVL2_LEFT, new int[]{24793, -1, -1, -1, -1}).mirrored().contoured(),
		poor(ObjectID.FAI_VARROCK_POOR_FILLER, NONE).centrepiece(24759),
		poor(ObjectID.FAI_VARROCK_POOR_HORRIBLE_FILLER, NONE).centrepiece(24761),
		poor(ObjectID.FAI_VARROCK_POOR_HORRIBLE_FILLER2, NONE).centrepiece(24762),
		poor(ObjectID.FAI_VARROCK_POOR_INTERIOR_FILLER, NONE).centrepiece(24768),
		poor(ObjectID.FAI_VARROCK_POOR_INTERIOR_FILLER_MIRROR, NONE).centrepiece(24768).mirrored(),
		wall(ObjectID.FAI_VARROCK_SMALL_WALL, new int[]{25105, 25106, 25107, -1, 25108}).contoured(),
		wall(ObjectID.FAI_VARROCK_SMALL_WALL_FILLER, new int[]{25112, -1, -1, -1, -1}),
		wall(ObjectID.FAI_VARROCK_SMALL_WALL_FILLER_MIRROR, new int[]{25112, -1, -1, -1, -1}).mirrored(),
		wall(ObjectID.FAI_VARROCK_SMALL_WALL_CASTLE_FILLER, new int[]{25110, -1, -1, -1, -1}),
		wall(ObjectID.FAI_VARROCK_SMALL_WALL_CASTLE_FILLER_MIRROR, new int[]{25110, -1, -1, -1, -1}).mirrored(),
		wall(ObjectID.FAI_VARROCK_SHANTY_WALL, new int[]{24937, 24938, -1, -1, 24939}),
		wall(ObjectID.FAI_VARROCK_SHANTY_WALL2, new int[]{24935, -1, -1, -1, -1}),
		wall(ObjectID.FAI_VARROCK_SHANTY_WALL_STRONGER, new int[]{24951, 24952, -1, -1, 24953}),
		wall(ObjectID.FAI_VARROCK_SHANTY_WALL_STRONGER_SHARELIGHT, new int[]{24951, 24952, -1, -1, 24953}),
		wall(ObjectID.FAI_VARROCK_SHANTY_WALL_SHARELIGHT, new int[]{24937, 24938, -1, -1, 24939}),
		wall(ObjectID.FAI_VARROCK_SHANTY_WALL_END_RIGHT, new int[]{24940, -1, -1, -1, -1}),
		wall(ObjectID.FAI_VARROCK_SHANTY_WALL_END_LEFT, new int[]{24940, -1, -1, -1, -1}).mirrored(),
		wall(ObjectID.FAI_VARROCK_SHANTY_STRONGER_JOIN, new int[]{24928, -1, -1, -1, -1}),
		wall(ObjectID.FAI_VARROCK_SHANTY_STRONGER_BLEND, new int[]{-1, -1, -1, -1, 24954}),
		wall(ObjectID.FAI_VARROCK_SHANTY_STRONGER_BLEND_MIRROR, new int[]{-1, -1, -1, -1, 24949}),
		poor(ObjectID.FAI_VARROCK_CRUMBLY_WALL_JOINT, new int[]{24967, -1, -1, -1, -1}),
		poor(ObjectID.FAI_VARROCK_CRUMBLY_WALL2, new int[]{24958, 24959, -1, -1, -1}).offset(0, 1, 0),
		poor(ObjectID.FAI_VARROCK_CRUMBLY_WALL2_MIRROR, new int[]{24958, 24959, -1, -1, -1}).mirrored().offset(0, 1, 0),
		poor(ObjectID.FAI_VARROCK_CRUMBLY_WALL3, new int[]{24960, -1, -1, -1, -1}).offset(0, 1, 0),
		poor(ObjectID.FAI_VARROCK_CRUMBLY_WALL3_INSIDE, new int[]{24961, -1, -1, -1, -1}).offset(0, 1, 0),
		poor(ObjectID.FAI_VARROCK_CRUMBLY_WALL4, new int[]{24962, -1, -1, -1, -1}).offset(0, 1, 0),
		poor(ObjectID.FAI_VARROCK_CRUMBLY_WALL5, new int[]{24963, -1, -1, -1, -1}).offset(0, 1, 0),
		poor(ObjectID.FAI_VARROCK_CRUMBLY_WALL5_INSIDE, new int[]{24964, -1, -1, -1, -1}).offset(0, 1, 0),
		poor(ObjectID.FAI_VARROCK_CRUMBLY_WALL5_MIRROR, new int[]{24963, -1, -1, -1, -1}).mirrored().offset(0, 1, 0),
		poor(ObjectID.FAI_VARROCK_CRUMBLY_WALL7, new int[]{24966, -1, -1, -1, -1}).offset(0, 1, 0),
		poor(ObjectID.FAI_VARROCK_CRUMBLY_WALL4_MIRROR, new int[]{24962, -1, -1, -1, -1}).mirrored().offset(0, 1, 0),
		poor(ObjectID.FAI_VARROCK_CRUMBLY_WALL5_INSIDE_MIRROR, new int[]{24964, -1, -1, -1, -1}).mirrored().offset(0, 1, 0),
		poor(ObjectID.FAI_VARROCK_CRUMBLY_WALL6, new int[]{24965, -1, -1, -1, -1}).offset(0, 1, 0),
		// Buttresses stand against the castle walls as scenery, the tuft at their foot a second part
		wall(ObjectID.FAI_VARROCK_BUTRESS, NONE).centrepiece(24642, 24643).contoured()
			.recolored(new short[]{82, 61, 41}, new short[]{17694, 17694, 17694}),
		wall(ObjectID.FAI_VARROCK_BUTRESS_DARK, NONE).centrepiece(24642, 24643).contoured()
			.recolored(new short[]{82, 61, 41}, new short[]{17694, 17694, 17694}),
		wall(ObjectID.FAI_VARROCK_BUTRESS_DARK_NO_GRASS, NONE).centrepiece(24642).contoured(),

		// Falador: the city and castle walls, battlements and party room, its corner pieces placed as scenery
		falador(ObjectID.FAI_FALADOR_CASTLE_WALLS_HILLSKEW, new int[]{11644, 11645, 11646, 11647, 11648}).contoured().lit(20, 375),
		falador(ObjectID.FAI_FALADOR_WALLS, new int[]{11663, 11664, 11665, 14615, 11666}).offset(0, 1, 0).lit(20, 375),
		falador(ObjectID.FAI_FALADOR_BATTLEMENTS, new int[]{11625, 11626, 11632, 11633, 11634}).lit(20, 375)
			.recolored(new short[]{5322, 6356, 6352, 6348}, new short[]{8406, 8398, 7378, 8398}),
		falador(ObjectID.FAI_FALADOR_BATTLEMENTS_HILLSKEW, new int[]{11625, 11626, 11632, 11633, 11634}).contoured().lit(20, 375)
			.recolored(new short[]{5322, 6356, 6352, 6348}, new short[]{8406, 8398, 7378, 8398}),
		falador(ObjectID.FAI_FALADOR_CRENELATION_HILLSKEW, new int[]{11657, 11658, 11659, -1, 11660}).contoured().lit(20, 375),
		falador(ObjectID.FAI_FALADOR_CASTLE_WALLS, new int[]{11644, 11645, 11646, 11647, 11648}).lit(20, 375),
		falador(ObjectID.FAI_FALADOR_INTERIOR, new int[]{11663, 11664, 11665, 14615, 11666}).offset(0, 1, 0).lit(20, 375),
		falador(ObjectID.FAI_FALADOR_CASTLE_WALLS_L2, new int[]{11644, 11645, 11646, 11647, 11648}).lit(20, 375)
			.recolored(new short[]{5322, 6356, 6352, 6348}, new short[]{8406, 8398, 7378, 8398}),
		falador(ObjectID.FAI_FALADOR_WALLS_TALLER, new int[]{11663, 11664, 11665, 14615, 11666}).scaled(128, 159, 128).offset(0, 1, 0).lit(20, 375),
		falador(ObjectID.FAI_FALADOR_PARTY_ROOM_WALL, new int[]{27566, 27590, 27593, -1, 27572}).offset(0, 1, 0).lit(20, 375),
		falador(ObjectID.FAI_INTERIOR_FALADOR_CASTLE_WALLS, new int[]{14617, 14618, 14619, -1, 14620}).lit(20, 375),
		falador(ObjectID.FAI_FALADOR_WALL_WINDOW, new int[]{11669, -1, -1, -1, -1}).offset(0, 1, 0).lit(20, 375),
		falador(ObjectID.FAI_FALADOR_PARTY_ROOM_WALL_BIG, new int[]{27566, 27590, 27593, -1, 27572}).scaled(128, 159, 128).offset(0, 1, 0).lit(20, 375),
		falador(ObjectID.FAI_FALADOR_LOW_WALL, new int[]{11670, 11671, -1, -1, 11672}).contoured().offset(0, 1, 0).lit(20, 375),
		falador(ObjectID.FAI_FALADOR_INTERIOR_WINDOW, new int[]{11669, -1, -1, -1, -1}).offset(0, 1, 0).lit(20, 375),
		falador(ObjectID.FAI_FALADOR_CASTLE_WALLS_SARODOMIN_L2, new int[]{11652, -1, -1, -1, 11653}).lit(20, 375)
			.recolored(new short[]{5322, 6356, 6352, 6348}, new short[]{8406, 8398, 7378, 8398}),
		falador(ObjectID.FAI_FALADOR_PARTY_ROOM_WALL_WINDOW, new int[]{27571, -1, -1, -1, -1}).offset(0, 1, 0).lit(20, 375),
		falador(ObjectID.FAI_INV_FALADOR_CASTLE_WALLS, new int[]{14626, 14627, 14628, -1, 14629}).lit(20, 375),
		falador(ObjectID.FAI_FALADOR_CASTLE_WALLS_SARODOMIN, new int[]{11652, -1, -1, -1, 11653}).lit(20, 375),
		falador(ObjectID.FAI_FALADOR_CRENELATION, new int[]{11657, 11658, 11659, -1, 11660}).lit(20, 375),
		falador(ObjectID.FAI_FALADOR_WALL_WINDOW_TALLER, new int[]{11669, -1, -1, -1, -1}).scaled(128, 159, 128).offset(0, 1, 0).lit(20, 375),
		falador(ObjectID.FAI_INV_FALADOR_BATTLEMENTS, new int[]{14623, 14624, -1, -1, 14625}).lit(20, 375)
			.recolored(new short[]{5322, 6356, 6352, 6348}, new short[]{8406, 8398, 7378, 8398}),
		falador(ObjectID.FAI_FALADOR_BATTLEMENTS_SARODOMIN, new int[]{11635, -1, -1, -1, -1}).lit(20, 375)
			.recolored(new short[]{5322, 6356, 6352, 6348}, new short[]{8406, 8398, 7378, 8398}),
		falador(ObjectID.FAI_FALADOR_LOW_BRIDGE_WALL, new int[]{11674, -1, -1, -1, -1}).contoured().lit(20, 375),
		falador(ObjectID.FAI_FALADOR_PARTY_ROOM_WALL_WINDOW_BIG, new int[]{27571, -1, -1, -1, -1}).scaled(128, 159, 128).offset(0, 1, 0).lit(20, 375),
		falador(ObjectID.FAI_FALADOR_INTERIOR_WALLS_FLIPPED, new int[]{14616, -1, 14778, -1, -1}).offset(0, 1, 0).lit(20, 375),
		falador(ObjectID.FAI_INTERIOR_FALADOR_CASTLE_WALLS_TERMINATOR_RT, new int[]{14622, -1, -1, -1, -1}).lit(20, 375),
		falador(ObjectID.FAI_FALADOR_INTERIOR_DOUBLE_TALLER, new int[]{11667, 11668, -1, -1, -1}).scaled(128, 159, 128).offset(0, 3, 0).lit(20, 375),
		falador(ObjectID.FAI_FALADOR_PARTY_ROOM_DOUBLE_WALL, new int[]{-1, 27580, -1, -1, 27585}).offset(0, 1, 0).lit(20, 375),
		falador(ObjectID.FAI_INTERIOR_FALADOR_CASTLE_WALLS_TERMINATOR_LFT, new int[]{14621, -1, -1, -1, -1}).lit(20, 375),
		falador(ObjectID.FAI_FALADOR_INTERIOR_TALLER, new int[]{11663, 11664, 11665, 14615, 11666}).scaled(128, 159, 128).offset(0, 1, 0).lit(20, 375),
		falador(ObjectID.FAI_FALADOR_CASTLE_WALLS_TERMINATOR_LFT, new int[]{11654, -1, -1, -1, -1}).mirrored().contoured().lit(20, 375),
		falador(ObjectID.FAI_FALADOR_CASTLE_WALLS_TERMINATOR_RHT, new int[]{11654, -1, -1, -1, -1}).contoured().lit(20, 375),
		falador(ObjectID.FAI_FALADOR_LOW_WALL_INVERSE, new int[]{-1, -1, -1, -1, 11675}).contoured().lit(20, 375),
		falador(ObjectID.FAI_FALADOR_CASTLE_WALLS_2_TALLER, new int[]{11644, 11645, 11646, 11647, 11648}).scaled(128, 132, 128).lit(20, 375)
			.recolored(new short[]{5322, 6356, 6352, 6348}, new short[]{8406, 8398, 7378, 8398}),
		falador(ObjectID.FAI_FALADOR_INTERIOR_WINDOW_TALLER, new int[]{11669, -1, -1, -1, -1}).scaled(128, 159, 128).offset(0, 1, 0).lit(20, 375),
		falador(ObjectID.FAI_FALADOR_BATTLEMENTS_TERMINATOR_RIGHT, new int[]{11636, -1, -1, -1, -1}).lit(20, 375)
			.recolored(new short[]{5322, 6356, 6352, 6348}, new short[]{8406, 8398, 7378, 8398}),
		falador(ObjectID.FAI_FALADOR_PARTY_ROOM_WALL_END_MIRROR, new int[]{27599, -1, -1, -1, -1}).offset(0, 1, 0).lit(20, 375),
		falador(ObjectID.FAI_FALADOR_PARTY_ROOM_WALL_END, new int[]{27591, -1, -1, -1, -1}).offset(0, 1, 0).lit(20, 375),
		falador(ObjectID.FAI_FALADOR_BATTLEMENTS_TERMINATOR_LEFT, new int[]{11636, -1, -1, -1, -1}).mirrored().lit(20, 375)
			.recolored(new short[]{5322, 6356, 6352, 6348}, new short[]{8406, 8398, 7378, 8398}),
		falador(ObjectID.FAI_INV_FALADOR_CASTLE_WALLS_LFT, new int[]{14630, -1, -1, -1, -1}).mirrored().lit(20, 375),
		falador(ObjectID.FAI_FALADOR_BATTLEMENTS_L3_TALL, new int[]{-1, 11631, -1, -1, -1}).scaled(128, 142, 128).lit(20, 375)
			.recolored(new short[]{5322, 6356, 6352, 6348}, new short[]{8406, 8398, 7378, 8398}),
		falador(ObjectID.FAI_INV_FALADOR_CASTLE_WALLS_RHT, new int[]{14630, -1, -1, -1, -1}).lit(20, 375),
		falador(ObjectID.FAI_FALADOR_CASTLE_CRUMBLE_R, new int[]{11642, -1, -1, -1, -1}).mirrored().lit(20, 375),
		falador(ObjectID.FAI_FALADOR_CASTLE_CRUMBLE_L, new int[]{11642, -1, -1, -1, -1}).lit(20, 375),
		falador(ObjectID.FAI_FALADOR_CASTLE_WALLS_HILLSKEW_TERMINATOR_LEFT, new int[]{11654, -1, -1, -1, -1}).mirrored().contoured().lit(20, 375),
		falador(ObjectID.FAI_FALADOR_CASTLE_WALLS_HILLSKEW_TERMINATOR_RIGHT, new int[]{11654, -1, -1, -1, -1}).contoured().lit(20, 375),
		falador(ObjectID.FAI_FALADOR_PARTY_ROOM_WALL_WINDOW_BIG_TERM_MIRROR, new int[]{27587, -1, -1, -1, -1}).scaled(128, 159, 128).offset(0, 1, 0).lit(20, 375),
		falador(ObjectID.FAI_FALADOR_PARTY_ROOM_WALL_WINDOW_BIG_TERM, new int[]{27589, -1, 27582, -1, -1}).scaled(128, 159, 128).offset(0, 1, 0).lit(20, 375),
		falador(ObjectID.FAI_INV_FALADOR_CASTLE_WALLS_5_TERMINATOR_LFT, new int[]{14630, -1, -1, -1, -1}).lit(20, 375),
		falador(ObjectID.FAI_INV_FALADOR_CASTLE_WALLS_5_TERMINATOR_RHT, new int[]{14630, -1, -1, -1, -1}).lit(20, 375),
		falador(ObjectID.FAI_FALADOR_CASTLE_WALLS_L2_5_TERMINATOR_LFT, new int[]{-1, -1, -1, -1, 11650}).lit(20, 375)
			.recolored(new short[]{5322, 6356, 6352, 6348}, new short[]{8406, 8398, 7378, 8398}),
		falador(ObjectID.FAI_FALADOR_CASTLE_WALLS_L2_5_TERMINATOR_RHT, new int[]{-1, -1, -1, -1, 11651}).lit(20, 375)
			.recolored(new short[]{5322, 6356, 6352, 6348}, new short[]{8406, 8398, 7378, 8398}),
		falador(ObjectID.FAI_FALADOR_CASTLE_WALLS_L2_LFT, new int[]{11655, -1, -1, -1, -1}).mirrored().lit(20, 375)
			.recolored(new short[]{5322, 6356, 6352, 6348}, new short[]{8406, 8398, 7378, 8398}),
		falador(ObjectID.FAI_FALADOR_CASTLE_WALLS_FIX_LFT, new int[]{15277, -1, -1, -1, -1}).lit(20, 375)
			.recolored(new short[]{5322, 6356, 6352, 6348}, new short[]{8406, 8398, 7378, 8398}),
		falador(ObjectID.FAI_FALADOR_CASTLE_WALLS_CFIX_L2, new int[]{-1, -1, 15276, -1, -1}).lit(20, 375)
			.recolored(new short[]{5322, 6356, 6352, 6348}, new short[]{8406, 8398, 7378, 8398}),
		falador(ObjectID.FAI_FALADOR_CASTLE_WALLS_DOUBLE_TERMINATOR, new int[]{11649, -1, -1, -1, -1}).contoured().lit(20, 375),
		falador(ObjectID.FAI_FALADOR_PARTY_ROOM_WALL_CORNER, NONE).centrepiece(27577).offset(0, 1, 0).lit(20, 375),
		falador(ObjectID.FAI_FALADOR_PARTY_ROOM_WALL_CORNER_MIRROR, NONE).centrepiece(27577).mirrored().offset(0, 1, 0).lit(20, 375),
		falador(ObjectID.FAI_FALADOR_PARTY_ROOM_BATTLEMENT_CORNER, NONE).centrepiece(27579).offset(0, 1, 0).lit(20, 375),
		falador(ObjectID.FAI_FALADOR_PARTY_ROOM_BATTLEMENT_CORNER_MIRROR, NONE).centrepiece(27573).offset(0, 1, 0).lit(20, 375),

		// Standing against the castle walls as scenery: the corner columns, walkway bridges and the
		// crumbled stretch, and the castle walls the agility course climbs
		falador(ObjectID.FAI_WALL_FIX_ONE, NONE).centrepiece(14613).lit(20, 375),
		falador(ObjectID.FAI_WALL_FIX_TWO, NONE).centrepiece(14614).lit(20, 375),
		falador(ObjectID.FAI_FALADOR_BRIDGE, NONE).centrepiece(11639).mirrored().lit(20, 375),
		falador(ObjectID.FAI_FALADOR_BRIDGE_HIGH, NONE).centrepiece(11640).mirrored().lit(20, 375),
		falador(ObjectID.FAI_FALADOR_CASTLE_CRUMBLE_MID, NONE).centrepiece(11643).lit(20, 375),
		falador(ObjectID.XBOWS_FAI_FALADOR_CASTLE_WALLS_HILLSKEW, new int[]{16912, -1, -1, -1, -1}).contoured().lit(20, 375),
		falador(ObjectID.XBOWS_FAI_FALADOR_CASTLE_ARCHES_HILLSKEW, new int[]{16913, -1, -1, -1, -1}).contoured().lit(20, 375),
		falador(ObjectID.XBOWS_FAI_FALADOR_CASTLE_WALLS_BATTLEMENT, new int[]{16887, -1, -1, -1, -1}).contoured().lit(20, 375)
			.recolored(new short[]{5322, 6356, 6352, 6348}, new short[]{8406, 8398, 7378, 8398}),
		falador(ObjectID.XBOWS_FAI_FALADOR_CASTLE_WALLS_CRENALATION, new int[]{16888, -1, -1, -1, -1}).contoured().lit(20, 375),
		falador(ObjectID.XBOWS_CASTLE_WALLS_ARCHESA, new int[]{16853, -1, -1, 16854, -1}).contoured().lit(10, 375),
		falador(ObjectID.XBOWS_CASTLE_WALLS_ARCHESA_M, new int[]{16853, -1, -1, 16854, -1}).mirrored().contoured().lit(10, 375),
		falador(ObjectID.XBOWS_CASTLE_WALLS_ARCHESB, new int[]{16855, -1, -1, -1, -1}).contoured().lit(10, 375),

		// The crypt entrance in Falador's graveyard
		falador(ObjectID.FAI_DEATH_CRYPT_ENTRANCE, NONE).centrepiece(40601).lit(20, 375),
		falador(ObjectID.FAI_DEATH_CRYPT_ENTRANCE_TOP, NONE).centrepiece(40600).lit(20, 375),

		// Varrock's roofs, each in the material 2005 gave its building
		roofkit(ObjectID.FAI_VARROCK_ROOFKIT_SLATE).roof(12, 15211).roof(13, 15227).roof(14, 15223).roof(15, 15224).roof(16, 15225).roof(17, 15226).roof(18, 15234).roof(19, 15233).roof(20, 15212).roof(21, 15228).recolored(new short[]{8076, 6024}, new short[]{7587, 7830}),
		roofkit(ObjectID.FAI_VARROCK_ROOFKIT_SLATE_RAISED).roof(12, 15211).roof(13, 15227).roof(14, 15223).roof(15, 15224).roof(16, 15225).roof(17, 15226).roof(18, 15234).roof(19, 15233).roof(20, 15212).roof(21, 15228).offset(0, -120, 0).recolored(new short[]{8076, 6024}, new short[]{7587, 7830}),
		roofkit(ObjectID.FAI_VARROCK_ROOFKIT_SLATE_CUT).roof(12, 15210).roof(13, 15221).roof(14, 15218).roof(15, 15219).roof(16, 25122).roof(17, 15220).roof(18, 15222).recolored(new short[]{8076, 6024}, new short[]{7587, 7830}),
		roofkit(ObjectID.FAI_VARROCK_ROOFKIT_SLATE_CUT_MIRROR).roof(12, 15210).roof(13, 15221).roof(14, 15218).roof(15, 15219).roof(16, 25122).roof(17, 15220).roof(18, 15222).mirrored().recolored(new short[]{8076, 6024}, new short[]{7587, 7830}),
		roofkit(ObjectID.FAI_VARROCK_ROOFKIT_SLATE_CUT_CORNER).roof(12, 15213).roof(13, 15217).roof(14, 15214).roof(16, 15215).roof(17, 15216).recolored(new short[]{8076, 6024}, new short[]{7587, 7830}),
		roofkit(ObjectID.FAI_VARROCK_ROOFKIT_SLATE_CUT_CORNER_MIRROR).roof(12, 15213).roof(13, 15217).roof(14, 15214).roof(16, 15215).roof(17, 15216).mirrored().recolored(new short[]{8076, 6024}, new short[]{7587, 7830}),
		roofkit(ObjectID.FAI_VARROCK_ROOFKIT_SLATE_WALL).roof(12, 15229).roof(17, 15231).roof(18, 15232).recolored(new short[]{8076, 6024}, new short[]{7587, 7830}),
		roofkit(ObjectID.FAI_VARROCK_ROOFKIT_SLATE_WALL_CUT).roof(17, 15230).recolored(new short[]{8076, 6024}, new short[]{7587, 7830}),
		roofkit(ObjectID.FAI_VARROCK_ROOFKIT_SLATE_CUT_MIRROR1).roof(16, 25123).recolored(new short[]{8076, 6024}, new short[]{7587, 7830}),
		roofkit(ObjectID.FAI_VARROCK_ROOFKIT_SLATE_HORIZ_CUT).roof(12, 25124).roof(16, 25125),
		roofkit(ObjectID.FAI_VARROCK_ROOFKIT_SLATE_HORIZ_CUT_CORNER).roof(12, 25121),
		// The gable ends under Falador's slate roofs: roof pieces, white stone under the slates
		falador(ObjectID.FAI_FALADOR_ROOF_EDGE_OFFSET_UP, NONE).roof(18, 11850).roof(19, 11849).roof(20, 11839).roof(21, 11848).offset(0, -28, 0).lit(20, 375)
			.recolored(new short[]{551, 916}, new short[]{10330, 10316}),
		falador(ObjectID.FAI_FALADOR_ROOF_EDGE_MIRROR_OFFSET_UP, NONE).roof(18, 11850).roof(19, 11849).roof(20, 11839).roof(21, 11848).mirrored().offset(0, -28, 0).lit(20, 375)
			.recolored(new short[]{551, 916}, new short[]{10330, 10316}),
		falador(ObjectID.FAI_FALADOR_ROOF_EDGE_R, NONE).roof(18, 11841).lit(20, 375)
			.recolored(new short[]{551, 916}, new short[]{10330, 10316}),
		falador(ObjectID.FAI_FALADOR_ROOF_EDGE_L, NONE).roof(18, 11841).mirrored().lit(20, 375)
			.recolored(new short[]{551, 916}, new short[]{10330, 10316}),
		falador(ObjectID.FAI_FALADOR_ROOF_EDGE_TWO_R, NONE).roof(18, 11847).lit(20, 375)
			.recolored(new short[]{551, 916}, new short[]{10330, 10316}),
		falador(ObjectID.FAI_FALADOR_ROOF_EDGE_CUT_R, NONE).roof(18, 11840).lit(20, 375)
			.recolored(new short[]{551, 916}, new short[]{10330, 10316}),
		falador(ObjectID.FAI_FALADOR_ROOF_EDGE_CUT_L, NONE).roof(18, 11840).mirrored().lit(20, 375)
			.recolored(new short[]{551, 916}, new short[]{10330, 10316}),
		falador(ObjectID.FAI_FALADOR_ROOF_EDGE_TWO_L, NONE).roof(18, 11847).mirrored().lit(20, 375)
			.recolored(new short[]{551, 916}, new short[]{10330, 10316}),
		falador(ObjectID.FAI_FALADOR_ROOF_EDGE_THREE_MID_R, NONE).roof(18, 11842).lit(20, 375)
			.recolored(new short[]{551, 916}, new short[]{10330, 10316}),
		falador(ObjectID.FAI_FALADOR_ROOF_EDGE_THREE_MID_L, NONE).roof(18, 11842).mirrored().lit(20, 375)
			.recolored(new short[]{551, 916}, new short[]{10330, 10316}),
		falador(ObjectID.FAI_FALADOR_ROOF_EDGE_TWO_MID_R, NONE).roof(18, 11846).roof(20, 11844).roof(21, 11845).lit(20, 375)
			.recolored(new short[]{551, 916}, new short[]{10330, 10316}),
		falador(ObjectID.FAI_FALADOR_ROOF_EDGE_TWO_MID_L, NONE).roof(18, 11846).roof(20, 11844).roof(21, 11845).mirrored().lit(20, 375)
			.recolored(new short[]{551, 916}, new short[]{10330, 10316}),
		falador(ObjectID.FAI_FALADOR_ROOF_EDGE_THREE_R, NONE).roof(18, 11843).lit(20, 375)
			.recolored(new short[]{551, 916}, new short[]{10330, 10316}),
		falador(ObjectID.FAI_FALADOR_ROOF_EDGE_THREE_L, NONE).roof(18, 11843).mirrored().lit(20, 375)
			.recolored(new short[]{551, 916}, new short[]{10330, 10316}),
		falador(ObjectID.FAI_FALADOR_ROOF_EDGE, NONE).roof(18, 11850).roof(19, 11849).roof(20, 11839).roof(21, 11848).lit(20, 375)
			.recolored(new short[]{551, 916}, new short[]{10330, 10316}),
		falador(ObjectID.FAI_FALADOR_ROOF_EDGE_MIRROR, NONE).roof(18, 11850).roof(19, 11849).roof(20, 11839).roof(21, 11848).mirrored().lit(20, 375)
			.recolored(new short[]{551, 916}, new short[]{10330, 10316}),
		falador(ObjectID.FAI_FALADOR_ROOF_EDGE_L_OFFSETS, NONE).roof(18, 11841).mirrored().offset(0, -28, 0).lit(20, 375)
			.recolored(new short[]{551, 916}, new short[]{10330, 10316}),
		falador(ObjectID.FAI_FALADOR_ROOF_EDGE_OFFSETS, NONE).roof(18, 11850).roof(19, 11849).roof(20, 11839).roof(21, 11848).offset(0, -14, 0).lit(20, 375)
			.recolored(new short[]{551, 916}, new short[]{10330, 10316}),
		falador(ObjectID.FAI_FALADOR_ROOF_EDGE_OFFSETS_V, NONE).roof(21, 11851).offset(0, -28, 0).lit(20, 375)
			.recolored(new short[]{551, 916}, new short[]{10330, 10316}),
		falador(ObjectID.FAI_FALADOR_ROOF_EDGE_RAISED, NONE).roof(18, 11850).roof(19, 11849).roof(20, 11839).roof(21, 11848).offset(0, -120, 0).lit(20, 375)
			.recolored(new short[]{551, 916}, new short[]{10330, 10316}),
		falador(ObjectID.FAI_FALADOR_ROOF_EDGE_MIRROR_RAISED, NONE).roof(18, 11850).roof(19, 11849).roof(20, 11839).roof(21, 11848).mirrored().offset(0, -120, 0).lit(20, 375)
			.recolored(new short[]{551, 916}, new short[]{10330, 10316}),
		falador(ObjectID.FAI_FALADOR_ROOF_EDGE_TWO_MID_R_TOP, NONE).roof(18, 11846).roof(20, 11844).roof(21, 11845).lit(20, 375)
			.recolored(new short[]{551, 916}, new short[]{10330, 10316}),
		falador(ObjectID.FAI_FALADOR_ROOF_EDGE_TOP, NONE).roof(18, 11850).roof(19, 11849).roof(20, 11839).roof(21, 11848).lit(20, 375)
			.recolored(new short[]{551, 916}, new short[]{10330, 10316}),
		falador(ObjectID.FAI_FALADOR_ROOF_EDGE_R_SHORT1, NONE).roof(18, 57364).lit(20, 375)
			.recolored(new short[]{551, 916}, new short[]{10330, 10316}),
		falador(ObjectID.FAI_FALADOR_ROOF_EDGE_SHORT1, NONE).roof(18, 57370).lit(20, 375)
			.recolored(new short[]{551, 916}, new short[]{10330, 10316}),
		falador(ObjectID.FAI_FALADOR_ROOF_EDGE_SHORT1_MIRROR, NONE).roof(18, 57370).mirrored().lit(20, 375)
			.recolored(new short[]{551, 916}, new short[]{10330, 10316}),
		// Gypsy Aris' tent, piece for piece where the 2005 one stood; its pegs had no 2005 counterpart
		tent(ObjectID.FAI_VARROCK_TENTWALL, new int[]{24637, -1, -1, -1, 24638}).retro(24637, 1993).retro(24638, 1995),
		tent(ObjectID.FAI_VARROCK_TENTDOOR, new int[]{24629, -1, -1, -1, -1}).retro(24629, 1996),
		tent(ObjectID.FAI_VARROCK_TENT_PEG_CONER, new int[]{24628, -1, -1, -1, -1}).gone(),
		tent(ObjectID.FAI_VARROCK_TENT_PEG_CONER_MIRROR, new int[]{24628, -1, -1, -1, -1}).mirrored().gone(),
		tent(ObjectID.FAI_VARROCK_TENT_SLOPE2, NONE).roof(12, 24635).roof(13, 24636).retro(24635, 1987).retro(24636, 1990),
		tent(ObjectID.FAI_VARROCK_TENT_SLOPE1, NONE).roof(12, 24633).roof(16, 24634).retro(24633, 1956).retro(24634, 1956),
		tent(ObjectID.FAI_VARROCK_TENT_PEAK, NONE).roof(17, 24631).retro(24631, 1956)
	));

	/** The walls by object id, in id order. Arrays, as the lookup runs for everything drawn each frame. */
	private static final int[] OBJECT_IDS;
	private static final RetroWall[] BY_OBJECT_ID;

	static
	{
		BY_OBJECT_ID = WALLS.toArray(new RetroWall[0]);
		Arrays.sort(BY_OBJECT_ID, Comparator.comparingInt(wall -> wall.objectId));
		OBJECT_IDS = new int[BY_OBJECT_ID.length];
		for (int i = 0; i < OBJECT_IDS.length; i++)
		{
			OBJECT_IDS[i] = BY_OBJECT_ID[i].objectId;
			if (i > 0 && OBJECT_IDS[i] == OBJECT_IDS[i - 1])
			{
				throw new IllegalStateException("Wall " + OBJECT_IDS[i] + " is listed twice");
			}
		}
	}

	final int objectId;

	private Family family = Family.VARROCK;

	/** The live model per type in {@link #TYPES}, or -1 where the definition has none. */
	private final int[] models;

	/** For scenery standing on its tile, placement type 10: every model, drawn together. */
	private int[] centrepiece = new int[0];

	/** The model per roof type, {@link #FIRST_ROOF} on, or -1. */
	private final int[] roofs = filled(LAST_ROOF - FIRST_ROOF + 1);

	boolean mirrored;
	boolean contoured;
	/** The definition's lighting, on top of the client's base; contrast as the cache holds it, times 25. */
	int ambient = 25;
	int contrast = 625;
	/** The contrast the stand-in is lit with: the definition's, unless brick shows it up beside its neighbours. */
	int drawnContrast = 625;
	int scaleX = 128;
	int scaleY = 128;
	int scaleZ = 128;
	int offsetX;
	int offsetY;
	int offsetZ;
	short[] recolorFind = new short[0];
	short[] recolorReplace = new short[0];

	/** The 2005 window hung on this wall in place of its own, or null. */
	private Window window;

	/** The windowless live wall the 2005 window hangs on, per type in {@link #TYPES}, or -1. */
	private int[] plain = NONE;

	/** Whether 2005 hung arrow slits on walls of this kind, where {@link RetroArrowSlits} has one. */
	private boolean slitted;

	/** The 2005 model drawn in place of a live one with everything else 2005, by live model. */
	private final java.util.Map<Integer, Integer> retro = new java.util.HashMap<>();

	/** Whether the piece had no 2005 counterpart, and is left out with everything else 2005. */
	private boolean gone;

	private RetroWall(int objectId, int[] models)
	{
		if (models.length != TYPES.length)
		{
			throw new IllegalArgumentException("Wall " + objectId + " lists " + models.length + " models");
		}
		this.objectId = objectId;
		this.models = models;
	}

	private static RetroWall wall(int objectId, int[] models)
	{
		return new RetroWall(objectId, models);
	}

	private static RetroWall poor(int objectId, int[] models)
	{
		RetroWall wall = new RetroWall(objectId, models);
		wall.family = Family.VARROCK_POOR;
		return wall;
	}

	private static RetroWall falador(int objectId, int[] models)
	{
		RetroWall wall = new RetroWall(objectId, models);
		wall.family = Family.FALADOR;
		return wall;
	}

	private static RetroWall tent(int objectId, int[] models)
	{
		RetroWall wall = new RetroWall(objectId, models);
		wall.family = Family.VARROCK_TENT;
		return wall.lit(35, 0);
	}

	private static RetroWall roofkit(int objectId)
	{
		RetroWall wall = new RetroWall(objectId, NONE);
		wall.family = Family.VARROCK_ROOF;
		return wall;
	}

	private static int[] filled(int length)
	{
		int[] none = new int[length];
		Arrays.fill(none, -1);
		return none;
	}

	private RetroWall roof(int type, int model)
	{
		roofs[type - FIRST_ROOF] = model;
		return this;
	}

	private RetroWall centrepiece(int... models)
	{
		centrepiece = models;
		return this;
	}

	private RetroWall mirrored()
	{
		mirrored = true;
		return this;
	}

	private RetroWall contoured()
	{
		contoured = true;
		return this;
	}

	private RetroWall scaled(int x, int y, int z)
	{
		scaleX = x;
		scaleY = y;
		scaleZ = z;
		return this;
	}

	private RetroWall offset(int x, int y, int z)
	{
		offsetX = x;
		offsetY = y;
		offsetZ = z;
		return this;
	}

	private RetroWall lit(int ambient, int contrast)
	{
		this.ambient = ambient;
		this.contrast = contrast;
		this.drawnContrast = contrast;
		return this;
	}

	private RetroWall drawnContrast(int contrast)
	{
		drawnContrast = contrast;
		return this;
	}

	/** A 2005 window in place of the live one, on the plain wall of the same kit: straight, and diagonal. */
	private RetroWall window(Window window, int straight, int diagonal)
	{
		this.window = window;
		this.plain = new int[]{straight, -1, -1, -1, diagonal};
		return this;
	}

	private RetroWall slits()
	{
		slitted = true;
		return this;
	}

	private RetroWall retro(int model, int retroModel)
	{
		retro.put(model, retroModel);
		return this;
	}

	private RetroWall gone()
	{
		gone = true;
		return this;
	}

	private RetroWall recolored(short[] find, short[] replace)
	{
		recolorFind = find;
		recolorReplace = replace;
		return this;
	}

	/** The live model the definition draws for a placement type, or -1. */
	public int modelFor(int type)
	{
		if (type >= FIRST_ROOF && type <= LAST_ROOF)
		{
			return roofs[type - FIRST_ROOF];
		}
		for (int i = 0; i < TYPES.length; i++)
		{
			if (TYPES[i] == type)
			{
				return models[i];
			}
		}
		return -1;
	}

	static RetroWall forObject(int objectId)
	{
		int index = Arrays.binarySearch(OBJECT_IDS, objectId);
		return index < 0 ? null : BY_OBJECT_ID[index];
	}

	public static List<RetroWall> all()
	{
		return WALLS;
	}

	/** The key a model's repaint is held under: the bundle's, less its base. */
	public int meshKey(int model)
	{
		return family.keyOffset() + model;
	}

	/** Whether a model of this wall has a 2005 window to wear. */
	public boolean hasWindow(int model)
	{
		return plainFor(model) != -1;
	}

	/** The windowless live model a model's 2005 window hangs on, or -1. */
	public int plainFor(int model)
	{
		for (int i = 0; i < models.length; i++)
		{
			if (models[i] == model && model != -1)
			{
				return plain[i];
			}
		}
		return -1;
	}

	/** The key the model is held under with its 2005 window. */
	public int windowKey(int model)
	{
		return meshKey(model) + WINDOW_KEY_OFFSET;
	}

	/** Every windowed wall the bundle carries, by {@link #windowKey}, with a wall that draws it. */
	public static java.util.Map<Integer, RetroWall> windowKeys()
	{
		java.util.Map<Integer, RetroWall> keys = new java.util.TreeMap<>();
		for (RetroWall wall : WALLS)
		{
			for (int model : wall.models)
			{
				if (wall.hasWindow(model))
				{
					RetroWall other = keys.putIfAbsent(wall.windowKey(model), wall);
					if (other != null && (other.window != wall.window || other.plainFor(model) != wall.plainFor(model)))
					{
						throw new IllegalStateException("Window " + wall.windowKey(model) + " is listed two ways");
					}
				}
			}
		}
		return keys;
	}

	/** The 2005 model drawn for a live one with everything else 2005, or -1. */
	public int retroFor(int model)
	{
		return retro.getOrDefault(model, -1);
	}

	/** Whether a model is drawn from another mesh with everything else 2005: a window, or a 2005 model. */
	public boolean hasAlternate(int model)
	{
		return hasWindow(model) || retroFor(model) != -1;
	}

	/** The slits a model has a mesh for, of the two faces asked. */
	public static int slitsOn(int model, int faces)
	{
		return BACKLESS.contains(model) ? faces & SLIT_FRONT : faces;
	}

	/** Whether the tent wall on a tile had a pole leaning on it: every straight one but the middle of a side. */
	public static boolean hasTentPole(int worldX, int worldY)
	{
		return worldX != TENT_X && worldY != TENT_Y;
	}

	/** Every 2005 model the bundle carries in a live one's place, by {@link #windowKey}: the 2005 model's id. */
	public static java.util.Map<Integer, Integer> retroKeys()
	{
		java.util.Map<Integer, Integer> keys = new java.util.TreeMap<>();
		for (RetroWall wall : WALLS)
		{
			for (java.util.Map.Entry<Integer, Integer> entry : wall.retro.entrySet())
			{
				keys.put(wall.windowKey(entry.getKey()), entry.getValue());
			}
		}
		return keys;
	}

	/** The tent wall with its pole, by key. */
	public static int tentPoleKey()
	{
		RetroWall wall = forObject(ObjectID.FAI_VARROCK_TENTWALL);
		return wall.windowKey(wall.modelFor(0)) + TENT_POLE_VARIANT * VARIANT_KEY_STEP;
	}

	/** Every slitted wall the bundle carries, by key: straight and diagonal, per face and both. */
	public static Set<Integer> slitKeys()
	{
		Set<Integer> keys = new TreeSet<>();
		for (RetroWall wall : WALLS)
		{
			for (int type : new int[]{0, TYPE_DIAGONAL})
			{
				int model = wall.modelFor(type);
				for (int faces = SLIT_FRONT; wall.slitted && model != -1 && faces <= (SLIT_FRONT | SLIT_BACK); faces++)
				{
					if (slitsOn(model, faces) == faces)
					{
						keys.add(wall.meshKey(model) + faces * VARIANT_KEY_STEP);
					}
				}
			}
		}
		return keys;
	}

	/** Every key the bundle carries beyond the repaints and windows: slits, the 2005 tent and its pole. */
	public static Set<Integer> variantKeys()
	{
		Set<Integer> keys = new TreeSet<>(slitKeys());
		keys.addAll(retroKeys().keySet());
		keys.add(tentPoleKey());
		return keys;
	}

	/** The family whose stone a mesh is repainted as. Each key belongs to one. */
	public static Family familyOfKey(int key)
	{
		Family found = null;
		for (RetroWall wall : WALLS)
		{
			int model = key - wall.family.keyOffset();
			boolean uses = Arrays.stream(wall.models).anyMatch(m -> m == model)
				|| Arrays.stream(wall.centrepiece).anyMatch(m -> m == model)
				|| Arrays.stream(wall.roofs).anyMatch(m -> m == model);
			if (!uses)
			{
				continue;
			}
			if (found != null && found != wall.family)
			{
				throw new IllegalStateException("Mesh " + key + " is drawn by both " + found + " and " + wall.family);
			}
			found = wall.family;
		}
		return found;
	}

	/** The live model a mesh key repaints. */
	public static int modelOfKey(int key)
	{
		return key - familyOfKey(key).keyOffset();
	}

	/** Every repaint the bundle carries, by {@link #meshKey}. */
	public static Set<Integer> meshKeys()
	{
		Set<Integer> keys = new TreeSet<>();
		for (RetroWall wall : WALLS)
		{
			for (int model : wall.models)
			{
				if (model != -1)
				{
					keys.add(wall.meshKey(model));
				}
			}
			for (int model : wall.centrepiece)
			{
				keys.add(wall.meshKey(model));
			}
			for (int model : wall.roofs)
			{
				if (model != -1)
				{
					keys.add(wall.meshKey(model));
				}
			}
		}
		return keys;
	}

	/** Whether a part is bundled as it is rather than repainted. */
	public static boolean isKept(int model)
	{
		return KEPT.contains(model);
	}

	/** Every live model a listed wall draws, which the bundle carries - repainted, unless {@link #isKept}. */
	public static Set<Integer> modelIds()
	{
		Set<Integer> ids = new TreeSet<>();
		for (RetroWall wall : WALLS)
		{
			for (int model : wall.models)
			{
				if (model != -1)
				{
					ids.add(model);
				}
			}
			for (int model : wall.centrepiece)
			{
				ids.add(model);
			}
			for (int model : wall.roofs)
			{
				if (model != -1)
				{
					ids.add(model);
				}
			}
		}
		return ids;
	}
}
