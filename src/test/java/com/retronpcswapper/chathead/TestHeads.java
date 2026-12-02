package com.retronpcswapper.chathead;

import com.retronpcswapper.inject.RetroAssetBundle;
import com.retronpcswapper.inject.RetroLighter;
import com.retronpcswapper.inject.RetroMesh;
import net.runelite.api.ModelData;

/** Heads for the chathead tests, built and lit the way RetroModelCache builds a real one. */
final class TestHeads
{
	private TestHeads()
	{
	}

	/** One upright triangle, 128 wide and 128 tall, centered on the origin and facing the camera. */
	static RetroHead triangle()
	{
		return triangle(0);
	}

	/**
	 * Two of the triangle, one {@code behind} units behind the other and in another color, the far
	 * one at priority {@code farPriority} and the near one at {@code nearPriority}.
	 */
	static RetroHead layered(float behind, int farPriority, int nearPriority)
	{
		RetroMesh mesh = new RetroMesh(1, 0,
			new float[]{-64f, 64f, 0f, -64f, 64f, 0f}, new float[]{64f, 64f, -64f, 64f, 64f, -64f},
			new float[]{behind, behind, behind, 0f, 0f, 0f},
			new int[]{0, 3}, new int[]{1, 4}, new int[]{2, 5},
			new short[]{(short) 0x3A05, (short) 0x03FF}, null, null,
			new byte[]{(byte) farPriority, (byte) nearPriority}, null,
			null, null, null, null,
			null);
		int[] lit1 = new int[2];
		int[] lit2 = new int[2];
		int[] lit3 = new int[2];
		RetroLighter.light(
			mesh.getVerticesCount(), mesh.getVerticesX(), mesh.getVerticesY(), mesh.getVerticesZ(),
			mesh.getFaceCount(), mesh.getFaceIndices1(), mesh.getFaceIndices2(), mesh.getFaceIndices3(),
			mesh.getFaceColors(), mesh.getFaceRenderTypes(), mesh.getFaceTextures(),
			ModelData.DEFAULT_AMBIENT, ModelData.DEFAULT_CONTRAST,
			ModelData.DEFAULT_X, ModelData.DEFAULT_Y, ModelData.DEFAULT_Z,
			lit1, lit2, lit3);
		return new RetroHead(mesh, 0, RetroAssetBundle.empty(), lit1, lit2, lit3);
	}

	/** The same triangle as a head keyed at {@code keyBase}. */
	static RetroHead triangle(int keyBase)
	{
		RetroMesh mesh = new RetroMesh(1, 0,
			new float[]{-64f, 64f, 0f}, new float[]{64f, 64f, -64f}, new float[]{0f, 0f, 0f},
			new int[]{0}, new int[]{1}, new int[]{2},
			new short[]{(short) 0x3A05}, null, null, null, null,
			null, null, null, null,
			null);
		int[] lit1 = new int[1];
		int[] lit2 = new int[1];
		int[] lit3 = new int[1];
		RetroLighter.light(
			mesh.getVerticesCount(), mesh.getVerticesX(), mesh.getVerticesY(), mesh.getVerticesZ(),
			mesh.getFaceCount(), mesh.getFaceIndices1(), mesh.getFaceIndices2(), mesh.getFaceIndices3(),
			mesh.getFaceColors(), mesh.getFaceRenderTypes(), mesh.getFaceTextures(),
			ModelData.DEFAULT_AMBIENT, ModelData.DEFAULT_CONTRAST,
			ModelData.DEFAULT_X, ModelData.DEFAULT_Y, ModelData.DEFAULT_Z,
			lit1, lit2, lit3);
		return new RetroHead(mesh, keyBase, RetroAssetBundle.empty(), lit1, lit2, lit3);
	}
}
