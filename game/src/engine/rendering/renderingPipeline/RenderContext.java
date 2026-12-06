package engine.rendering.renderingPipeline;

import com.badlogic.gdx.graphics.g2d.Sprite;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.math.Matrix4;
import engine.Entity;
import engine.rendering.AtmosphereRenderer;
import engine.rendering.renderingPipeline.entities.DSData;
import engine.utils.components.draw.FrameBufferPool;
import engine.utils.components.draw.shader.ShaderList;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public record RenderContext(
  SpriteBatch fboBatch,
  SpriteBatch batch,
  FrameBufferPool FBO_POOL,
  TreeMap<Integer, List<Entity>> sortedEntities,
  Matrix4 fboProjectionMatrix,
  TextureRegion fboRegion,
  Sprite emissiveSprite,
  Map<Entity, FrameBuffer> entityFboCache,
  Map<DSData, FrameBuffer> outlined,
  ShaderList levelShaders,
  ShaderList sceneShaders,
  Map<Integer, ShaderList> entityDepthShaders,
  AtmosphereRenderer atmosphereRenderer,
  FrameBuffer FboA,
  FrameBuffer FboB,
  FrameBuffer levelBuffer, // probably meant to be used for LevelRenderPass
  TreeMap<Integer, FrameBuffer> depthFbos,
  List<DSData> drawn,
  int[] GROUNDED_DEPTHS,
  float secondsElapsed,
  Counter shadersActiveLastFrame
) {
  // TODO Instanziierung der Felder
}
