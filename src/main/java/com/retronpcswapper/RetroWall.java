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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import lombok.Getter;
import net.runelite.api.gameval.ObjectID;

/**
 * The live Varrock stone walls - and the buttresses against them - drawn in the 2005 brick texture, and how each definition builds its
 * model: the model per wall type and the definition's own mirror, contour, scale, offset,
 * recolours and lighting, which the client applies after the quarter turns. ObjectComposition exposes none of
 * this, so it is listed here; {@code RetroWallTableTest} checks it against the live cache.
 * <p>
 * The repainted meshes are bundled at {@link com.retronpcswapper.inject.RetroAssetBundle#REPAINTED_WALL_KEY_BASE}
 * plus the live model id.
 */
@Getter
public final class RetroWall
{
	/** The wall placement types a definition can carry a model for, in {@link #models} order. */
	public static final int[] TYPES = {0, 1, 2, 3, 9};

	static final int TYPE_STRAIGHT = 0;
	static final int TYPE_CORNER = 2;
	static final int TYPE_DIAGONAL = 9;
	static final int TYPE_CENTREPIECE = 10;

	private static final int[] NONE = {-1, -1, -1, -1, -1};

	/** Parts bundled as they are, not repainted: the buttress's grass tuft, grey until recoloured green. */
	private static final Set<Integer> KEPT = Collections.singleton(24643);

	private static final List<RetroWall> WALLS = Collections.unmodifiableList(Arrays.asList(
		wall(ObjectID.FAI_VARROCK_CASTLE_INTERIOR, new int[]{15235, 15238, 15239, -1, 15240}).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_CASTLE_INTERIOR_TERM, new int[]{15247, -1, -1, -1, 15248}),
		wall(ObjectID.FAI_VARROCK_CASTLE_INTERIOR_MIRROR, new int[]{15246, 24652, -1, -1, 24653}),
		wall(ObjectID.FAI_VARROCK_CASTLE_INTERIOR_OFFSET, new int[]{15235, 15238, 15239, -1, 15240}).offset(0, -56, 0),
		wall(ObjectID.FAI_VARROCK_CASTLE_INTERIOR_RESIZE, new int[]{15235, 15238, 15239, -1, 15240}).scaled(128, 130, 128).offset(0, 2, 0),
		wall(ObjectID.FAI_VARROCK_CASTLE_INTERIOR_TERM_RESIZE, new int[]{15247, -1, -1, -1, 15248}).scaled(128, 130, 128).offset(0, 2, 0),
		wall(ObjectID.FAI_VARROCK_CASTLE_INTERIOR_SHARELIGHT, new int[]{15235, 15238, 15239, -1, 15240}),
		wall(ObjectID.FAI_VARROCK_CASTLE_INTERIOR_MIRROR1, new int[]{-1, -1, -1, -1, 24651}),
		wall(ObjectID.FAI_VARROCK_CASTLE_INTERIOR_WINDOW_LARGE, new int[]{15245, -1, -1, -1, -1}).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_CASTLE_INTERIOR_WINDOW_LARGE_OFFSET, new int[]{15245, -1, -1, -1, -1}).offset(0, -56, 0),
		wall(ObjectID.FAI_VARROCK_CASTLE_INTERIOR_WINDOW_CHURCH, new int[]{24659, -1, -1, -1, -1}),
		wall(ObjectID.FAI_VARROCK_CASTLE_INTERIOR_WINDOW, new int[]{15249, -1, -1, -1, -1}),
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
		wall(ObjectID.FAI_VARROCK_CASTLE_ARCH_L, new int[]{24701, -1, -1, -1, -1}).offset(0, 1, 0).lit(25, 0),
		wall(ObjectID.FAI_VARROCK_CASTLE_ARCH_R, new int[]{24701, -1, -1, -1, -1}).mirrored().offset(0, 1, 0).lit(25, 0),
		wall(ObjectID.FAI_VARROCK_CASTLE_ARCH_TOP, new int[]{24702, -1, -1, -1, -1}).mirrored().offset(0, 1, 0).lit(25, 0),
		wall(ObjectID.FAI_VARROCK_CASTLE_BATTLEMENT, new int[]{24661, 24662, 24663, -1, 24664}).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_CASTLE_BATTLEMENT_HILLSKEW, new int[]{24661, 24662, 24663, -1, 24664}).contoured().offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_CASTLE_BATTLEMENT_HILLSKEW_SHARELIGHT, new int[]{24661, 24662, 24663, -1, 24664}).contoured().offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_CASTLE_BATTLEMENT_CAPPED, new int[]{24665, 24666, -1, -1, 24667}).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_CASTLE_WALLS_BATTLEMENT_TERM, new int[]{24670, -1, -1, -1, -1}).mirrored().contoured().recolored(new short[]{-27591, -27595, -27599, -27603, -27607, -27611}, new short[]{10287, 10283, 10279, 10275, 10270, 10266}),
		wall(ObjectID.FAI_VARROCK_CASTLE_WALLS_BATTLEMENT_TERM_MIRROR, new int[]{24670, -1, -1, -1, -1}).contoured().recolored(new short[]{-27591, -27595, -27599, -27603, -27607, -27611}, new short[]{10287, 10283, 10279, 10275, 10270, 10266}),
		wall(ObjectID.FAI_VARROCK_CASTLE_CAPPED, new int[]{-1, 24645, -1, -1, -1}).contoured().scaled(128, 130, 128),
		wall(ObjectID.FAI_VARROCK_CASTLE_WALL_NO_BACK, new int[]{24671, 24672, 24673, -1, 24674}).scaled(128, 130, 128),
		wall(ObjectID.FAI_VARROCK_CASTLE_WALL_NO_BACK_HILLSKEW, new int[]{24671, 24672, 24673, -1, 24674}).contoured().scaled(128, 130, 128),
		wall(ObjectID.FAI_VARROCK_CASTLE_WALL_NO_BACK_BUTRESS, new int[]{24675, -1, -1, -1, -1}).scaled(128, 130, 128),
		wall(ObjectID.FAI_VARROCK_CASTLE_WALL_TOPPED, new int[]{24681, 24682, 24683, -1, 24684}).contoured().scaled(128, 130, 128).offset(0, 2, 0),
		wall(ObjectID.FAI_VARROCK_CASTLE_WALL_TOPPED_EDGE, new int[]{24685, -1, -1, -1, -1}).contoured().scaled(128, 130, 128).offset(0, 3, 0),
		wall(ObjectID.FAI_VARROCK_CASTLE_WALL_TOPPED_SPECIAL, new int[]{-1, -1, -1, -1, 24695}).contoured().offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_CASTLEWALL, new int[]{15250, 15251, 15252, 15253, 15254}).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_CASTLEWALL_TERM_LEFT, new int[]{24679, -1, -1, -1, -1}).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_CASTLEWALL_TERM_RIGHT, new int[]{24680, -1, -1, -1, -1}).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_CASTLE_WALLS_WINDOW, new int[]{24696, -1, -1, -1, -1}),
		wall(ObjectID.FAI_VARROCKWALL, new int[]{15015, 15016, 15017, 15018, 15019}).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCKWALL_HILLSKEW, new int[]{15015, 15016, 15017, 15018, 15019}).contoured().offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_INTERIORWALL, new int[]{25096, 25097, 25098, -1, 25099}).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_INTERIORWALL_TERM, new int[]{25100, -1, 25101, -1, 25102}).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_INTERIORWALL_BLACK, new int[]{25096, 25097, 25098, -1, 25099}).offset(0, 1, 0).recolored(new short[]{8377, 7587, 7706}, new short[]{0, 0, 0}),
		wall(ObjectID.FAI_VARROCK_INTERIORWALL_BLACK_TOP, new int[]{-1, -1, -1, -1, 25087}).offset(0, 1, 0).recolored(new short[]{8377, 7587, 7706}, new short[]{0, 0, 0}),
		wall(ObjectID.FAI_VARROCK_INTERIOR_WINDOW, new int[]{25104, -1, -1, -1, -1}).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_INTERIOR_WINDOW_TYPE1, new int[]{25104, -1, -1, -1, -1}).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_INTERIOR_WINDOW_TALL, new int[]{25127, -1, -1, -1, 25128}).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_INTERIOR_WINDOW_TALL_TERM, new int[]{25126, -1, -1, -1, 25129}).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_INTERIOR_WINDOW_SHUTTERS, new int[]{25103, -1, -1, -1, -1}).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_POOR_WALL, new int[]{24764, 24765, 24766, -1, 24767}).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_POOR_WALL_LVL2, new int[]{25096, 25097, 25098, -1, 25099}).recolored(new short[]{8377, 7706, 7587}, new short[]{10407, 8078, 7954}),
		wall(ObjectID.FAI_VARROCK_POOR_WALL_WINDOW1, new int[]{24788, -1, -1, -1, -1}).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_POOR_WALL_WINDOW2, new int[]{24787, -1, -1, -1, -1}).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_POOR_WALL_TERM, new int[]{24770, -1, 24771, -1, 24772}).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_POOR_WALL_HOLES, new int[]{24760, -1, -1, -1, -1}).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_POOR_WALL_DOUBLE_JOINL, new int[]{24769, -1, -1, -1, -1}).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_POOR_WALL_DOUBLE_JOINR, new int[]{24769, -1, -1, -1, -1}).mirrored().offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_POOR_WINDOW_LVL2_INTERIOR, new int[]{24789, -1, -1, -1, -1}),
		wall(ObjectID.FAI_VARROCK_WALLS_POOR_CRUMBLE, new int[]{24782, -1, 24783, -1, -1}).contoured(),
		wall(ObjectID.FAI_VARROCK_WALLS_POOR_CRUMBLE_LEFT, new int[]{24782, -1, 24783, -1, -1}).mirrored().contoured(),
		wall(ObjectID.FAI_VARROCK_WALLS_POOR_CRUMBLE_INV, new int[]{24784, -1, -1, -1, -1}).contoured(),
		wall(ObjectID.FAI_VARROCK_WALLS_POOR_CRUMBLE_INV_LEFT, new int[]{24784, -1, -1, -1, -1}).mirrored().contoured(),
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
		wall(ObjectID.FAI_VARROCK_CRUMBLY_WALL_JOINT, new int[]{24967, -1, -1, -1, -1}),
		wall(ObjectID.FAI_VARROCK_CRUMBLY_WALL2, new int[]{24958, 24959, -1, -1, -1}).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_CRUMBLY_WALL2_MIRROR, new int[]{24958, 24959, -1, -1, -1}).mirrored().offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_CRUMBLY_WALL3, new int[]{24960, -1, -1, -1, -1}).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_CRUMBLY_WALL3_INSIDE, new int[]{24961, -1, -1, -1, -1}).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_CRUMBLY_WALL4, new int[]{24962, -1, -1, -1, -1}).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_CRUMBLY_WALL5, new int[]{24963, -1, -1, -1, -1}).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_CRUMBLY_WALL5_INSIDE, new int[]{24964, -1, -1, -1, -1}).offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_CRUMBLY_WALL5_MIRROR, new int[]{24963, -1, -1, -1, -1}).mirrored().offset(0, 1, 0),
		wall(ObjectID.FAI_VARROCK_CRUMBLY_WALL7, new int[]{24966, -1, -1, -1, -1}).offset(0, 1, 0),
		// Buttresses stand against the castle walls as scenery, the tuft at their foot a second part
		wall(ObjectID.FAI_VARROCK_BUTRESS, NONE).centrepiece(24642, 24643).contoured()
			.recolored(new short[]{82, 61, 41}, new short[]{17694, 17694, 17694}),
		wall(ObjectID.FAI_VARROCK_BUTRESS_DARK, NONE).centrepiece(24642, 24643).contoured()
			.recolored(new short[]{82, 61, 41}, new short[]{17694, 17694, 17694}),
		wall(ObjectID.FAI_VARROCK_BUTRESS_DARK_NO_GRASS, NONE).centrepiece(24642).contoured()
	));

	private static final Map<Integer, RetroWall> BY_OBJECT_ID = new HashMap<>();

	static
	{
		for (RetroWall wall : WALLS)
		{
			if (BY_OBJECT_ID.put(wall.objectId, wall) != null)
			{
				throw new IllegalStateException("Wall " + wall.objectId + " is listed twice");
			}
		}
	}

	final int objectId;

	/** The live model per type in {@link #TYPES}, or -1 where the definition has none. */
	private final int[] models;

	/** For scenery standing on its tile, placement type 10: every model, drawn together. */
	private int[] centrepiece = new int[0];

	boolean mirrored;
	boolean contoured;
	/** The definition's lighting, on top of the client's base; contrast as the cache holds it, times 25. */
	int ambient = 25;
	int contrast = 625;
	int scaleX = 128;
	int scaleY = 128;
	int scaleZ = 128;
	int offsetX;
	int offsetY;
	int offsetZ;
	short[] recolorFind = new short[0];
	short[] recolorReplace = new short[0];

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
		return BY_OBJECT_ID.get(objectId);
	}

	public static List<RetroWall> all()
	{
		return WALLS;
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
		}
		return ids;
	}
}
