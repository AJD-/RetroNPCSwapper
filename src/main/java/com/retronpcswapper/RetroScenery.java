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

import java.util.HashMap;
import java.util.Map;
import net.runelite.api.DecorativeObject;
import net.runelite.api.GameObject;
import net.runelite.api.TileObject;
import net.runelite.api.gameval.AnimationID;
import net.runelite.api.gameval.ObjectID;

/**
 * The scenery restored to its 2005 model, one constant per config toggle's worth.
 * <p>
 * Each names its 2005 mesh, carried in the bundle under its 2005 model id, and the live objects
 * it stands in for. Those are keyed by live id, never by the 2005 definition's: many 2005 object
 * ids now belong to something else entirely. The lighting is the 2005 definition's own (loc
 * opcodes 29 and 39), from {@code ./gradlew dumpRetroObjectDefinitions}.
 */
enum RetroScenery
{
	/** 2005 def 908. The live object and model id survive, but the mesh behind the id is the Magical symbol. */
	MYSTICAL_WALL_CHART(Placement.WALL_DECORATION, 2086, 50, 0, ObjectID.WITCHESWALLCHART),

	/**
	 * 2005 def 884, mesh 1410. The live id holds a rebuilt well, scaled 90/100/90 by its definition
	 * to fit; the 2005 mesh needs no scale. Varrock's wells were re-placed by the 2007 rework as
	 * their own object, 3646 on a new model 25044 - in 2005 that id was an unrelated ground
	 * decoration - but it is the same plain well at the same size, so it takes the 2005 one too.
	 * Later wells drawn from the live mesh - Keldagrim, Rellekka, Falador, the gnome well - are
	 * left alone: they never had a 2005 look, and their recolours target colours the 2005 mesh
	 * does not use.
	 */
	WELL(Placement.GAME_OBJECT, 1410, 0, 0, ObjectID.WELL, ObjectID.FAI_VARROCK_WELL),

	/**
	 * 2005 def 388, mesh 1951 - the Draynor Manor wardrobe. The live id holds a rebuilt wardrobe
	 * that carries its texture-26 panel as a second model, 5531; the 2005 mesh has the panel
	 * built in, so hiding the object hides both. Fenkenstrain's broom cupboard was the same mesh
	 * on a 1x2 footprint in 2005 (def 5156), and the untinted Dragon Slayer and broom cupboard
	 * copies follow it. The recolored copies - Draynor village, Sithik, the Grim witch's house,
	 * Kourend, Mistmyst - are left alone, for the same reason as the later wells.
	 */
	WARDROBE(Placement.GAME_OBJECT, 1951, 0, 0, ObjectID.SPOOKYWARDROBE,
		ObjectID.DRAGONSLAYER_SPOOKYWARDROBE, ObjectID.FENK_BROOMCUPBOARD, ObjectID.DEAL_BROOMCUPBOARD),

	/** 2005 def 389, mesh 1953: the same wardrobe opened, and its copies as for {@link #WARDROBE}. */
	WARDROBE_OPEN(Placement.GAME_OBJECT, 1953, 0, 0, ObjectID.SPOOKYWARDROBE_OPEN,
		ObjectID.DRAGONSLAYER_SPOOKYWARDROBE_OPEN, ObjectID.FENK_BROOMCUPBOARD_OPEN,
		ObjectID.DEAL_BROOMCUPBOARD_OPEN),

	/** 2005 def 390, mesh 1949: opened, with the skeleton inside. Its only copy is recolored. */
	WARDROBE_OPEN_SKELETON(Placement.GAME_OBJECT, 1949, 0, 0, ObjectID.SPOOKYWARDROBE_OPEN_SKELETON),

	/**
	 * 2005 def 1281, mesh 1571. The live id is the same oak touched up - 61% of the 2005 vertex
	 * positions, eight fewer faces - and the exact 2005 copy at 8288 is shrunk to 80/128, so the
	 * mesh comes from the bundle. The live oak's trunk recolour is the live repaint, not the 2005
	 * look, so it is not carried. The untinted copies - Tutorial Island's, the group ironman oak -
	 * and the copies sharing the live oak's own recolour follow it; the 4x4 Avium oak, drawn at
	 * 160/190, and the snowy Christmas oak are left alone.
	 */
	OAK_TREE(Placement.GAME_OBJECT, 1571, 0, 0, ObjectID.OAKTREE, ObjectID.NEWBIEOAKTREE,
		ObjectID.TUT2_OAK, ObjectID.TUT2_OAK_NOOP, ObjectID.TREE_OAK_DEFAULT01, ObjectID.OAKTREE_NOOP,
		ObjectID.GIM_OAKTREE),

	/**
	 * 2005 def 1306, mesh 1693. Unlike the rest, the 2005 mesh survives at its id untouched - every
	 * vertex and face color - and simply went unused when the live magic tree moved to model 7978,
	 * so it is drawn straight from the live cache. The untinted copies on 7978 follow; the farming
	 * patch's growth stage on it does not, or one stage of eleven would grow into a 2005 tree.
	 * A magic tree placed as 10835 - a parent switching by varbit 4153 between this tree and its
	 * stump - stays live: the swapper knows an object by the id placed in the map, not the child
	 * the client resolves it to.
	 */
	MAGIC_TREE(Source.LIVE_CACHE, Placement.GAME_OBJECT, 1693, 0, 0, ObjectID.MAGICTREE,
		ObjectID.CRAB_MAGICTREE, ObjectID.CRAB_MAGICTREE_NOOP),

	/**
	 * 2005 def 611, mesh 1453. The live id holds a rebuilt bench (4% vertex overlap). Port
	 * Sarim's untinted copy follows; the recolored garden, Pirate's Treasure, Falador and Clan
	 * Wars copies are left alone, as the later wells are.
	 */
	PICNIC_BENCH(Placement.GAME_OBJECT, 1453, 0, 0, ObjectID.PICNICBENCH, ObjectID.SARIM_PICNICBENCH),

	/**
	 * The November 2005 cache's def 8689: body 8237 and the stool and bucket 8239
	 */
	DAIRY_COW(Source.BUNDLE, Placement.GAME_OBJECT, new int[]{8237, 8239}, 20, 20, AnimationID.COW_CHEWS_GRASS,
		new short[]{26, 30}, new short[]{142, 142}, ObjectID.FAT_COW, ObjectID.FAT_COW_FAWEST),

	/**
	 * Zanaris's dairy cow, which came after 2005 and is {@link #DAIRY_COW} wearing a recolor of its
	 * own.
	 */
	FAIRY_DAIRY_COW(Source.BUNDLE, Placement.GAME_OBJECT, new int[]{8237, 8239}, 20, 20, AnimationID.COW_CHEWS_GRASS,
		new short[]{26, 30, 7566}, new short[]{142, 142, 142}, ObjectID.FAIRY_FAT_COW),

	/** 2005 def 407 "Henge", mesh 1416: the Varrock stone circle's four cardinal stones. */
	STONE_CIRCLE_HENGE(Source.LIVE_CACHE, Placement.GAME_OBJECT, 1416, 0, 0, Turn.QUARTER,
		ObjectID.QIP_DS_STONE_WALL_SMALL),

	/** 2005 def 408 "Henge", mesh 1422: its four diagonal stones. */
	STONE_CIRCLE_CORNER_HENGE(Source.LIVE_CACHE, Placement.GAME_OBJECT, 1422, 0, 0, Turn.HALF,
		ObjectID.QIP_DS_STONE_WALL_LARGE),

	/** 2005 def 413 "Dolmen", mesh 1470. 2005 had no quest states, so every live table state takes it. */
	STONE_CIRCLE_DOLMEN(Source.LIVE_CACHE, Placement.GAME_OBJECT, 1470, 0, 0, Turn.THREE_QUARTERS,
		ObjectID.QIP_DS_STONE_TABLE, ObjectID.QIP_DS_STONE_TABLE_INTACT, ObjectID.QIP_DS_STONE_TABLE_EXPLOSION,
		ObjectID.QIP_DS_STONE_TABLE_SUMMONING, ObjectID.QIP_DS_STONE_TABLE_DESTROYED),

	/** The live circle's upper storey, which 2005 did not have. */
	STONE_CIRCLE_UPPER(Source.NONE, Placement.GAME_OBJECT, -1, 0, 0,
		ObjectID.QIP_DS_STONE_WALL_LARGE_TOP, ObjectID.QIP_DS_STONE_WALL_TOP_DOME,
		ObjectID.QIP_DS_STONE_WALL_LARGE_TOP_DOME2, ObjectID.QIP_DS_STONE_WALL_SMALL_TOP,
		ObjectID.QIP_DS_STONE_WALL_SMALL_TOP_DOME),

	/** The husk the live Kalphite Queen leaves as she emerges. 2005 had none; follows Kalphites. */
	KALPHITE_QUEEN_LEGS(Source.NONE, Placement.GAME_OBJECT, -1, 0, 0,
		ObjectID.KALPHITE_UPDATE_QUEEN_EMERGING_LEGS),

	/** 2005 def 845, mesh 2064: Varrock's wall shield, where the live "Shield" hangs. */
	VARROCK_WALL_SHIELD(Source.LIVE_CACHE, Placement.WALL_DECORATION, new int[]{2064}, 20, 0, -1,
		new short[]{(short) 43934, 61}, new short[]{6080, 20382}, ObjectID.FAI_VARROCK_WALLSHIELD),

	/** 2005 def 868 "Standard", mesh 1490: the castle's pole standard, where the live "Banner" stands. */
	VARROCK_STANDARD(Source.LIVE_CACHE, Placement.GAME_OBJECT, 1490, 10, 100, ObjectID.VARROCK_CASTLE_BANNER),

	/**
	 * 2005 def 899 "Hanging banner", mesh 2065: the first half of the two-tile banner. Claims the
	 * live "Standard", which is drawn as {@link #wallHanging} says.
	 */
	VARROCK_HANGING_BANNER(Source.LIVE_CACHE, Placement.WALL_DECORATION, 2065, 50, 0,
		ObjectID.FAI_VARROCK_PALACE_WALLHANGING),

	/** 2005 def 901, mesh 2053: the banner's second half. Drawn only through {@link #wallHanging}. */
	VARROCK_HANGING_BANNER_END(Source.LIVE_CACHE, Placement.WALL_DECORATION, 2053, 50, 0);

	/** Where the 2005 mesh comes from. */
	enum Source
	{
		/** The bundle, under its 2005 model id - the live cache no longer has it. */
		BUNDLE,
		/** The live cache, at its 2005 model id, which still holds it unchanged. */
		LIVE_CACHE,
		/** Nowhere: the live object is hidden and nothing stands in for it. */
		NONE
	}

	/** Quarter turns from the live object's orientation to the 2005 one's. */
	enum Turn
	{
		NONE, QUARTER, HALF, THREE_QUARTERS;

		int quarters()
		{
			return ordinal();
		}
	}

	/** How a scenery object sits in the scene, which decides how its stand-in is placed. */
	enum Placement
	{
		/** On a wall, placement types 4-8. */
		WALL_DECORATION,
		/** Standing on its tiles, placement types 10 and 11. */
		GAME_OBJECT
	}

	private static final Map<Integer, RetroScenery> BY_OBJECT_ID = new HashMap<>();

	static
	{
		for (RetroScenery scenery : values())
		{
			for (int objectId : scenery.objectIds)
			{
				RetroScenery previous = BY_OBJECT_ID.put(objectId, scenery);
				if (previous != null)
				{
					throw new IllegalStateException("Object " + objectId + " is claimed by both "
						+ previous + " and " + scenery);
				}
			}
		}
	}

	final Source source;
	final Placement placement;

	/**
	 * The 2005 model id, which the bundle or the live cache - as {@link #source} says - holds the mesh
	 * under. For a scenery of several parts, the first, which the stand-in's carrier is loaded at.
	 */
	final int meshId;

	final Turn turn;

	/** Every part of the 2005 model, merged into one in this order. */
	private final int[] meshIds;

	/** The 2005 definition's lighting adjustments, on top of the client's base. */
	final int ambient;
	final int contrast;

	/** The sequence the 2005 definition loops (opcode 24), or -1 for a scenery that stands still. */
	final int animationId;

	/** The 2005 definition's recolour pairs (opcode 40), as parallel arrays, applied before lighting. */
	private final short[] recolorFind;
	private final short[] recolorReplace;

	private final int[] objectIds;

	RetroScenery(Placement placement, int meshId, int ambient, int contrast, int... objectIds)
	{
		this(Source.BUNDLE, placement, meshId, ambient, contrast, objectIds);
	}

	RetroScenery(Source source, Placement placement, int meshId, int ambient, int contrast, int... objectIds)
	{
		this(source, placement, meshId, ambient, contrast, Turn.NONE, objectIds);
	}

	RetroScenery(Source source, Placement placement, int meshId, int ambient, int contrast, Turn turn, int... objectIds)
	{
		this(source, placement, new int[]{meshId}, ambient, contrast, -1, turn, new short[0], new short[0], objectIds);
	}

	RetroScenery(Source source, Placement placement, int[] meshIds, int ambient, int contrast, int animationId,
		short[] recolorFind, short[] recolorReplace, int... objectIds)
	{
		this(source, placement, meshIds, ambient, contrast, animationId, Turn.NONE, recolorFind, recolorReplace, objectIds);
	}

	RetroScenery(Source source, Placement placement, int[] meshIds, int ambient, int contrast, int animationId,
		Turn turn, short[] recolorFind, short[] recolorReplace, int... objectIds)
	{
		if ((source == Source.NONE) != (meshIds[0] == -1))
		{
			throw new IllegalArgumentException("Only a hidden scenery has no mesh");
		}
		if (source == Source.NONE && placement != Placement.GAME_OBJECT)
		{
			throw new IllegalArgumentException("Only a game object is hidden without a stand-in");
		}
		if (source == Source.LIVE_CACHE && meshIds.length != 1)
		{
			throw new IllegalArgumentException("A live cache scenery is drawn from one model");
		}
		if (animationId != -1 && placement != Placement.GAME_OBJECT)
		{
			throw new IllegalArgumentException("Only a game object's stand-in animates");
		}
		if (recolorFind.length != recolorReplace.length)
		{
			throw new IllegalArgumentException(recolorFind.length + " colours to find for " + recolorReplace.length + " replacements");
		}

		this.source = source;
		this.placement = placement;
		this.meshId = meshIds[0];
		this.meshIds = meshIds;
		this.turn = turn;
		this.ambient = ambient;
		this.contrast = contrast;
		this.animationId = animationId;
		this.recolorFind = recolorFind;
		this.recolorReplace = recolorReplace;
		this.objectIds = objectIds;
	}

	/** Whether the live object is hidden with nothing drawn in its place. */
	boolean isHideOnly()
	{
		return source == Source.NONE;
	}

	/** Whether the stand-in plays {@link #animationId}, posed on every draw. */
	boolean isAnimated()
	{
		return animationId != -1;
	}

	int[] getMeshIds()
	{
		return meshIds.clone();
	}

	short[] getRecolorFind()
	{
		return recolorFind.clone();
	}

	short[] getRecolorReplace()
	{
		return recolorReplace.clone();
	}

	/**
	 * Whether the 2005 mesh paints detail onto a surface by priority, where a depth-buffered
	 * renderer would hide it, and so has its decals lifted to the front. The wardrobes' doors lie
	 * partly behind the cabinet front. Decided per mesh, from measuring each, rather than for all:
	 * the lift leaves the other meshes' vertices where they are, but would still bias their
	 * higher-priority faces toward the camera.
	 */
	boolean hasPaintedDetail()
	{
		return this == WARDROBE || this == WARDROBE_OPEN || this == WARDROBE_OPEN_SKELETON;
	}

	int[] getObjectIds()
	{
		return objectIds.clone();
	}

	/**
	 * What a live Varrock "Standard" is drawn as: a side-by-side pair as the two halves of the 2005
	 * hanging banner, a lone one as the wall shield.
	 *
	 * @param next     whether the same hanging is on the next tile east or north
	 * @param previous whether one is on the tile west or south
	 */
	static RetroScenery wallHanging(boolean next, boolean previous)
	{
		if (next)
		{
			return VARROCK_HANGING_BANNER;
		}
		return previous ? VARROCK_HANGING_BANNER_END : VARROCK_WALL_SHIELD;
	}

	/** The scenery a live object id stands for, or null. */
	static RetroScenery forObject(int objectId)
	{
		return BY_OBJECT_ID.get(objectId);
	}

	/**
	 * The scenery a scene object is placed as, or null - for an object of no restored id, or one
	 * placed in a way its stand-in cannot reproduce.
	 *
	 * <p>The placement checks are load-bearing: this is also asked about temporary entities, the
	 * stand-ins among them, and those must never match. A stand-in's own object has no
	 * centrepiece placement bits, so it never passes the game object check.
	 */
	static RetroScenery forObject(TileObject object)
	{
		RetroScenery scenery = forObject(object.getId());
		if (scenery == null)
		{
			return null;
		}

		switch (scenery.placement)
		{
			case WALL_DECORATION:
				return object instanceof DecorativeObject
					&& RetroDecorController.isSupportedType(ObjectPlacement.type(((DecorativeObject) object).getConfig()))
					? scenery : null;
			case GAME_OBJECT:
				if (!(object instanceof GameObject))
				{
					return null;
				}
				int type = ObjectPlacement.type(((GameObject) object).getConfig());
				return type == ObjectPlacement.TYPE_CENTREPIECE || type == ObjectPlacement.TYPE_DIAGONAL_CENTREPIECE
					? scenery : null;
			default:
				return null;
		}
	}
}
