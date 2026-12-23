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

import lombok.Getter;
import net.runelite.api.GameObject;
import net.runelite.api.Model;
import net.runelite.api.RuneLiteObjectController;
import net.runelite.api.TileObject;
import net.runelite.api.coords.LocalPoint;

/**
 * Stands in for one part of a repainted wall, or a half tile of its walkway, carrying a client model for the draw callback to
 * swap the repainted geometry onto. The model comes turned, mirrored and scaled already, so the
 * stand-in sits on the wall's tile unturned.
 */
class RetroWallController extends RuneLiteObjectController
{
	private final Model carrier;

	/** Whether the carrier is this stand-in's alone, as a contoured wall's is, rather than shared. */
	@Getter
	private final boolean ownCarrier;

	RetroWallController(TileObject object, Model carrier, boolean ownCarrier)
	{
		this.carrier = carrier;
		this.ownCarrier = ownCarrier;
		setLocation(new LocalPoint(object.getX(), object.getY(), object.getWorldView()), object.getPlane());
		setZ(object.getZ());
		setOrientation(0);
		if (object instanceof GameObject)
		{
			// Scenery bigger than a tile - the crypt entrance - sorts over its whole footprint
			GameObject gameObject = (GameObject) object;
			setRadius(RetroGameObjectController.radius(gameObject.sizeX(), gameObject.sizeY()));
		}
	}

	/** A stand-in for a piece of floor, on a carrier of its own. */
	RetroWallController(LocalPoint location, int plane, int height, Model carrier)
	{
		this.carrier = carrier;
		this.ownCarrier = true;
		setLocation(location, plane);
		setZ(height);
		setOrientation(0);
	}

	@Override
	public Model getModel()
	{
		return carrier;
	}
}
