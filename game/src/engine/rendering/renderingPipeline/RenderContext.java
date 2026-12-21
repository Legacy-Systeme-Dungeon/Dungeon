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

import java.awt.*;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

public class RenderContext {
  private final SpriteBatch fboBatch;
  private final SpriteBatch batch;
  private final FrameBufferPool FBO_POOL;
  private final TreeMap<Integer, List<Entity>> sortedEntities;
  private final Matrix4 fboProjectionMatrix;
  private final TextureRegion fboRegion;
  private final Sprite emissiveSprite;
  private final Map<Entity, FrameBuffer> entityFboCache;
  private final Map<DSData, FrameBuffer> outlined;
  private final ShaderList levelShaders;
  private final ShaderList sceneShaders;
  private final Map<Integer, ShaderList> entityDepthShaders;
  private final AtmosphereRenderer atmosphereRenderer;
  private final TreeMap<Integer, FrameBuffer> depthFbos;
  private final List<DSData> drawn;
  private final int[] GROUNDED_DEPTHS;
  private final float secondsElapsed;
  private final Counter shadersActiveLastFrame;

  private FrameBuffer FboA; //may be final (depends on future renderPasses)
  private FrameBuffer FboB; //may be final (depends on future renderPasses)
  private FrameBuffer levelFbo;
  private Optional<FrameBuffer> emissive;
  private FrameBuffer baseFbo;
  private FrameBuffer gradedFbo;
  private FrameBuffer finalFbo;

  public RenderContext(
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
    FrameBuffer levelFbo,
    TreeMap<Integer, FrameBuffer> depthFbos,
    List<DSData> drawn,
    int[] GROUNDED_DEPTHS,
    float secondsElapsed,
    Counter shadersActiveLastFrame
  ) {
    this.fboBatch = fboBatch;
    this.batch = batch;
    this.FBO_POOL = FBO_POOL;
    this.sortedEntities = sortedEntities;
    this.fboProjectionMatrix = fboProjectionMatrix;
    this.fboRegion = fboRegion;
    this.emissiveSprite = emissiveSprite;
    this.entityFboCache = entityFboCache;
    this.outlined = outlined;
    this.levelShaders = levelShaders;
    this.sceneShaders = sceneShaders;
    this.entityDepthShaders = entityDepthShaders;
    this.atmosphereRenderer = atmosphereRenderer;
    this.FboA = FboA;
    this.FboB = FboB;
    this.levelFbo = levelFbo;
    this.depthFbos = depthFbos;
    this.drawn = drawn;
    this.GROUNDED_DEPTHS = GROUNDED_DEPTHS;
    this.secondsElapsed = secondsElapsed;
    this.shadersActiveLastFrame = shadersActiveLastFrame;

    this.emissive = Optional.empty();
    this.baseFbo = null;
    this.gradedFbo = null;
  }

  // getters (using record-style naming scheme)
  public SpriteBatch fboBatch() {
    return this.fboBatch;
  }

  public SpriteBatch batch() {
    return batch;
  }

  public FrameBufferPool FBO_POOL() {
    return FBO_POOL;
  }

  public Map<Integer, List<Entity>> sortedEntities() {
    return sortedEntities;
  }

  public Matrix4 fboProjectionMatrix() {
    return fboProjectionMatrix;
  }

  public TextureRegion fboRegion() {
    return fboRegion;
  }

  public Sprite emissiveSprite() {
    return emissiveSprite;
  }

  public Map<Entity, FrameBuffer> entityFboCache() {
    return entityFboCache;
  }

  public Map<DSData, FrameBuffer> outlined() {
    return outlined;
  }

  public ShaderList levelShaders() {
    return levelShaders;
  }

  public ShaderList sceneShaders() {
    return sceneShaders;
  }

  public Map<Integer, ShaderList> entityDepthShaders() {
    return entityDepthShaders;
  }

  public AtmosphereRenderer atmosphereRenderer() {
    return atmosphereRenderer;
  }

  public TreeMap<Integer, FrameBuffer> depthFbos() {
    return depthFbos;
  }

  public List<DSData> drawn() {
    return drawn;
  }

  public int[] GROUNDED_DEPTHS() {
    return GROUNDED_DEPTHS;
  }

  public float secondsElapsed() {
    return secondsElapsed;
  }

  public Counter shadersActiveLastFrame() {
    return shadersActiveLastFrame;
  }

  public FrameBuffer fboA() {
    return FboA;
  }

  public FrameBuffer fboB() {
    return FboB;
  }

  public FrameBuffer levelFbo() {
    return levelFbo;
  }

  public Optional<FrameBuffer> emissive() {
    return emissive;
  }

  public FrameBuffer baseFbo() {
    return baseFbo;
  }

  public FrameBuffer gradedFbo() {
    return gradedFbo;
  }

  public FrameBuffer finalFbo() {
    return finalFbo;
  }

  public void setLevelFbo(FrameBuffer levelFbo) {
    this.levelFbo = levelFbo;
  }

  public void setEmissive(Optional<FrameBuffer> emissive) {
    this.emissive = emissive;
  }

  public void setBaseFbo(FrameBuffer baseFbo) {
    this.baseFbo = baseFbo;
  }

  public void setGradedFbo(FrameBuffer gradedFbo) {
    this.gradedFbo = gradedFbo;
  }

  public void setFinalFbo(FrameBuffer finalFbo) {
    this.finalFbo = finalFbo;
  }
}
