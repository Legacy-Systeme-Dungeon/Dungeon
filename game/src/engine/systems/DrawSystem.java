package engine.systems;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Sprite;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Affine2;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Disposable;
import engine.Entity;
import engine.Game;
import engine.System;
import engine.components.DrawComponent;
import engine.components.PositionComponent;
import engine.input.CursorUtils;
import engine.rendering.AtmosphereRenderer;
import engine.rendering.renderingPipeline.Counter;
import engine.rendering.renderingPipeline.RenderingPipeline;
import engine.rendering.renderingPipeline.passes.*;
import engine.rendering.renderingPipeline.RenderContext;
import engine.rendering.renderingPipeline.RenderPass;
import engine.rendering.renderingPipeline.entities.DSData;
import engine.rendering.renderingPipeline.entities.EntityVisibilityChecker;
import engine.utils.Point;
import engine.utils.Rectangle;
import engine.utils.Vector2;
import engine.utils.components.draw.BlendUtils;
import engine.utils.components.draw.ColorUtils;
import engine.utils.components.draw.DepthLayer;
import engine.utils.components.draw.DrawConfig;
import engine.utils.components.draw.FrameBufferPool;
import engine.utils.components.draw.TextureMap;
import engine.utils.components.draw.animation.Animation;
import engine.utils.components.draw.shader.AbstractShader;
import engine.utils.components.draw.shader.ShaderList;
import engine.utils.components.path.IPath;
import engine.utils.logging.DungeonLogger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * This system draws the entities on the screen using a multi-pass rendering pipeline:
 *
 * <p>1. **Entity FBO Pass:** Entities with specific shaders are rendered to expanded FrameBuffers
 * (FBOs) using ping-ponging and local transforms (scale/padding).
 *
 * <p>2. **Intermediate Layer Passes:** The level and each entity depth layer are rendered into
 * individual FBOs, applying layer-specific shaders (Level Pass, Depth Pass).
 *
 * <p>3. **Scene Composition Pass:** Depth layers at or below {@link DepthLayer#Level} are
 * composited before the level FBO; higher layers are composited afterward.
 *
 * <p>4. **Atmosphere Pass:** The {@link AtmosphereRenderer} lights and grades the scene; outlines
 * and world overlays are drawn over the lit scene.
 *
 * <p>5. **Post-Processing Pass (Optional):** If scene shaders are configured, the lit scene is
 * ping-ponged through them.
 *
 * <p>6. **Screen Final Draw:** The {@link AtmosphereRenderer} presents the scene on the screen.
 *
 * <p>All scene buffers are rendered at screen resolution around a pixel-snapped camera; see {@link
 * AtmosphereRenderer}.
 *
 * <p>Each entity with a {@link DrawComponent} and a {@link PositionComponent} will be drawn on the
 * screen.
 *
 * @see DrawComponent
 * @see Animation
 */
public final class DrawSystem extends System implements Disposable {

  private static final DungeonLogger LOGGER = DungeonLogger.getLogger(DrawSystem.class);
  private static DrawSystem INSTANCE = null;

  /**
   * The batch is necessary to draw ALL the stuff. Every object that uses draw need to know the
   * batch.
   */
  private static SpriteBatch BATCH; // lazy initialized

  private static SpriteBatch FBO_BATCH; // lazy initialized

  private final TreeMap<Integer, List<Entity>> sortedEntities = new TreeMap<>();

  private final FrameBufferPool FBO_POOL = FrameBufferPool.getInstance();
  // Dedicated SpriteBatch for rendering locally to FBOs (Pass 1 & Post-Processing Ping-Pong)
  private final Matrix4 fboProjectionMatrix = new Matrix4();
  private final TextureRegion fboRegion = new TextureRegion();
  private final Sprite emissiveSprite = new Sprite();
  private final Map<Entity, FrameBuffer> entityFboCache = new HashMap<>();
  // Entities with an outline this frame and their sprites without it; the outlines are drawn over
  // the lit scene.
  private final Map<DSData, FrameBuffer> outlined = new LinkedHashMap<>();

  // Shaders applied to the level layer
  private final ShaderList levelShaders = new ShaderList();
  // Shaders applied to each entity depth layer (depth = key)
  private final Map<Integer, ShaderList> entityDepthShaders = new HashMap<>();
  // Post-processing shaders applied to the entire scene
  private final ShaderList sceneShaders = new ShaderList();

  private float secondsElapsed = 0f;
  private int shadersActiveLastFrame = 0;

  private int stableWidth = -1;
  private int stableHeight = -1;
  private int unstableWidth = -1;
  private int unstableHeight = -1;
  private int stableResizeFrames = -1;

  // Entities on these layers stand on the floor: they get a contact shadow and raise dust.
  private static final int[] GROUNDED_DEPTHS = {
    DepthLayer.Normal.depth(), DepthLayer.Player.depth()
  };
  private final AtmosphereRenderer atmosphere = new AtmosphereRenderer();

  /**
   * Gets the singleton instance of the DrawSystem, creating it if it does not exist.
   *
   * @return The singleton DrawSystem instance
   */
  public static DrawSystem getInstance() {
    if (INSTANCE == null) {
      INSTANCE = new DrawSystem();
    }
    return INSTANCE;
  }

  /** Create a new DrawSystem. */
  private DrawSystem() {
    super(AuthoritativeSide.BOTH, DrawComponent.class, PositionComponent.class);
    onEntityAdd = (e) -> onEntityChanged(e, true);
    onEntityRemove = (e) -> onEntityChanged(e, false);
    INSTANCE = this;
  }

  private void onEntityChanged(Entity changed, boolean added) {
    if (changed.fetch(DrawComponent.class).isEmpty()) return;
    DSData data = DSData.build(changed);
    int depth = data.dc().depth();
    List<Entity> entitiesAtDepth = sortedEntities.get(depth);

    if (entitiesAtDepth == null) {
      if (added) {
        entitiesAtDepth = new ArrayList<>();
        entitiesAtDepth.add(changed);
        sortedEntities.put(depth, entitiesAtDepth);
      }
    } else if (!entitiesAtDepth.contains(changed) && added) {
      entitiesAtDepth.add(changed);
    } else if (!added) {
      entitiesAtDepth.remove(changed);

      // Clean up cached FBO if the entity is removed
      if (entityFboCache.containsKey(changed)) {
        FBO_POOL.free(entityFboCache.remove(changed));
      }

      if (entitiesAtDepth.isEmpty()) {
        sortedEntities.remove(depth);
      }
    }
  }

  /**
   * Updates an entities depth. This needs to be called in order to update the internal sorting of
   * the DrawSystem.
   *
   * @param entity The entity that changed its depth
   * @param depth The new depth of the entity
   */
  public void changeEntityDepth(Entity entity, int depth) {
    DSData data = DSData.build(entity);

    int oldDepth = data.dc().depth();
    data.dc().depth(depth);

    List<Entity> oldGroup = sortedEntities.get(oldDepth);
    if (oldGroup != null) {
      oldGroup.remove(entity);
      if (oldGroup.isEmpty()) {
        sortedEntities.remove(oldDepth);
      }
    }

    List<Entity> entitiesAtDepth = sortedEntities.computeIfAbsent(depth, _ -> new ArrayList<>());
    entitiesAtDepth.add(entity);
  }

  /** DrawSystem can't be paused. */
  @Override
  public void stop() {
    run = true;
  }

  /** Disposes the internal resources, specifically the dedicated FBO SpriteBatch. */
  @Override
  public void dispose() {
    fboBatch().dispose();
    atmosphere.dispose();
    entityFboCache.values().forEach(FBO_POOL::free);
    entityFboCache.clear();
    // The static batch() is expected to be disposed externally (e.g., in the main game class)
  }

  /**
   * Get the {@link SpriteBatch} that is used by this system.
   *
   * <p>The batch is lazily initialized to ensure that the LibGDX environment is fully set up before
   * its creation.
   *
   * @return the {@link #BATCH} of the DrawSystem
   */
  public static SpriteBatch batch() {
    if (BATCH == null) {
      BATCH = new SpriteBatch();
    }

    return BATCH;
  }

  /**
   * Gets the dedicated SpriteBatch used for rendering to FBOs.
   *
   * <p>This batch is lazily initialized to ensure that the LibGDX environment is fully set up
   * before its creation.
   *
   * @return The {@link #FBO_BATCH} used for FBO rendering
   */
  private SpriteBatch fboBatch() {
    if (FBO_BATCH == null) {
      FBO_BATCH = new SpriteBatch();
    }
    return FBO_BATCH;
  }

  /**
   * Gets the ShaderList applied to the entire scene (post-processing). These shaders run on the lit
   * scene, after the light, fog, bloom and world overlays, so they can move, mask or tint what the
   * player sees; effects that should be lit themselves belong to the level or a depth layer.
   *
   * @return The scene ShaderList
   */
  public ShaderList sceneShaders() {
    return sceneShaders;
  }

  /**
   * Gets the renderer of the scene's light and atmosphere. Scene shaders draw into its scene
   * buffers, which show a little more than the screen; see {@link AtmosphereRenderer#view()}.
   *
   * @return the atmosphere renderer
   */
  public AtmosphereRenderer atmosphere() {
    return atmosphere;
  }

  /**
   * Gets the ShaderList applied to the level layer.
   *
   * @return The level ShaderList
   */
  public ShaderList levelShaders() {
    return levelShaders;
  }

  /**
   * Gets the ShaderList for a specific entity depth. Creates one if it does not exist.
   *
   * @param depth The entity depth
   * @return The ShaderList for the specified depth
   */
  public ShaderList entityDepthShaders(int depth) {
    if (!entityDepthShaders.containsKey(depth)) {
      entityDepthShaders.put(depth, new ShaderList());
    }
    return entityDepthShaders.get(depth);
  }

  /**
   * Will draw entities using a multi-pass render process.
   *
   * <p>1. Entity FBO Pass: Render local shader effects into FBOs (Ping-Pong).
   *
   * <p>2. Intermediate Layer Passes: Draw level and depth groups into their own FBOs, applying
   * layer-specific shaders.
   *
   * <p>3. Scene Composition Pass: Composite depth layers at or below the level depth, then the
   * level, then higher entity layers.
   *
   * <p>4. Atmosphere Pass: Light and grade the scene, then draw outlines and world overlays over
   * it.
   *
   * <p>5. Post-Processing Pass: If enabled, ping-pong the lit scene through the scene shaders.
   *
   * <p>6. Screen Final Draw: Present the final texture.
   */
  @Override
  public void execute() {
    filteredEntityStream().map(DSData::build).forEach(dsd -> dsd.dc().update());

    if (stableWidth == -1) {
      stableWidth = Game.windowWidth();
      stableHeight = Game.windowHeight();
      stableResizeFrames = 0;
    }

    checkStableResize();
  }

  /** Tracks the most recent stable window size, to not flood the FBO creation while resizing. */
  private void checkStableResize() {
    int currentWidth = Game.windowWidth();
    int currentHeight = Game.windowHeight();

    if (currentWidth != unstableWidth || currentHeight != unstableHeight) {
      if (currentWidth == 0 || currentHeight == 0) return; // Ignore minimized window
      unstableWidth = currentWidth;
      unstableHeight = currentHeight;
      stableResizeFrames = 5;
    } else {
      if (stableResizeFrames == 0) {
        if (stableWidth != unstableWidth || stableHeight != unstableHeight) {
          stableWidth = unstableWidth;
          stableHeight = unstableHeight;
          LOGGER.info("Stable window resize detected: " + stableWidth + "x" + stableHeight);
        }
      } else {
        stableResizeFrames--;
      }
    }
  }

  /**
   * Makes the render pipeline use the current window size without waiting for resize debouncing.
   *
   * <p>Fullscreen transitions are discrete mode switches, not interactive resize drags. Deferring
   * FBO resizing during those transitions can leave stale-sized framebuffers on screen for several
   * frames on Windows and Linux.
   */
  public void useCurrentWindowSizeImmediately() {
    int currentWidth = Game.windowWidth();
    int currentHeight = Game.windowHeight();
    if (currentWidth <= 0 || currentHeight <= 0) return;

    stableWidth = currentWidth;
    stableHeight = currentHeight;
    unstableWidth = currentWidth;
    unstableHeight = currentHeight;
    stableResizeFrames = 0;
  }

  @Override
  public void render(float delta) {
    if (stableWidth == -1) return;

    shadersActiveLastFrame = 0;

    try {
      atmosphere.beginFrame(stableWidth, stableHeight, delta, secondsElapsed);
      renderScene();
    } finally {
      atmosphere.endFrame();
    }

    FBO_POOL.update();
    secondsElapsed += delta;
  }

  /** Renders the scene through all passes; runs between the atmosphere's frame start and end. */
  private void renderScene() {

    int sceneWidth = atmosphere().width();
    int sceneHeight = atmosphere().height();

    // Get FBOs for scene composition/post-processing
    // TODO: This FBO stuff should probably be moved to the caller. The renderContext should contain the source and target frameBuffer instead
    FrameBuffer fboA = FBO_POOL.obtain(sceneWidth, sceneHeight);
    FrameBuffer fboB = FBO_POOL.obtain(sceneWidth, sceneHeight);
    setTextureFiltering(fboA.getColorBufferTexture());
    setTextureFiltering(fboB.getColorBufferTexture());

    Counter shadersActiveLastFrameCounter = new Counter(shadersActiveLastFrame);
    RenderContext context = new RenderContext(
      fboBatch(),
      batch(),
      FBO_POOL,
      sortedEntities,
      fboProjectionMatrix,
      fboRegion,
      emissiveSprite,
      entityFboCache,
      outlined,
      levelShaders,
      sceneShaders,
      entityDepthShaders,
      atmosphere,
      fboA, //FboA not yet used
      fboB, //FboA not yet used
      null, //LevelBuffer not found / used
      new TreeMap<>(),
      new ArrayList<>(),
      GROUNDED_DEPTHS,
      secondsElapsed,
      shadersActiveLastFrameCounter
    );

    EntityVisibilityChecker etVisChecker = new EntityVisibilityChecker();

    List<RenderPass> passes = new ArrayList<>(List.of(
      new EntityRenderPass(etVisChecker),
      new HiddenAreasRenderPass(),
      new LevelRenderPass(etVisChecker),
      new EntityDepthGroupRenderPass(),
      new LayerCompositionRenderPass(),
      new EmissiveRenderPass(),
      new BaseRenderPass(),
      new GradedRenderPass(),
      new OverlayPass(),
      new FinalShandeAndComposeRenderPass(),
      new PresentRenderPass()
//      new LegacyRenderPass()
    ));

    RenderingPipeline renderingPipeline = new RenderingPipeline(
      passes,
      context
    );

    renderingPipeline.execute();
    renderingPipeline.freeAll();

    FBO_POOL.free(fboA);
    FBO_POOL.free(fboB);

    shadersActiveLastFrame = shadersActiveLastFrameCounter.getCount();
  }

  /**
   * Processes a series of shaders on a given texture region using ping-pong FBO rendering.
   *
   * @param region The texture region to process
   * @param shaders The list of shaders to apply
   * @return The FBO containing the final processed result
   */
  public FrameBuffer processShaders(TextureRegion region, ShaderList shaders) {
    return processShaders(region, shaders, null);
  }

  /**
   * Processes a series of shaders on a given texture region using ping-pong FBO rendering.
   *
   * @param region The texture region to process
   * @param shaders The list of shaders to apply
   * @param pc The position component of the entity (for world bounds calculation), can be null
   * @return The FBO containing the final processed result
   */
  public FrameBuffer processShaders(
      TextureRegion region, ShaderList shaders, PositionComponent pc) {
    // --- 1. Calculate FBO Size and Obtain Buffers ---
    float padding = shaders.getTotalPadding();

    // Required size is sprite size + 2*padding. All in PIXELS.
    float unscaledWidth = region.getRegionWidth();
    float unscaledHeight = region.getRegionHeight();

    // Calculate the base pixel size (before upscaling)
    int baseFboWidth = (int) (unscaledWidth + 2 * padding);
    int baseFboHeight = (int) (unscaledHeight + 2 * padding);

    // Apply Upscale Factor to the FBO dimensions
    int shaderUpscaling = shaders.getMaxUpscaling();
    int fboWidth = baseFboWidth * shaderUpscaling;
    int fboHeight = baseFboHeight * shaderUpscaling;

    // Obtain two FBOs for ping-ponging
    FrameBuffer fboA = FBO_POOL.obtain(fboWidth, fboHeight);
    FrameBuffer fboB = FBO_POOL.obtain(fboWidth, fboHeight);

    // Set NEAREST filtering on the FBO textures to preserve pixel crispness.
    setTextureFiltering(fboA.getColorBufferTexture());
    setTextureFiltering(fboB.getColorBufferTexture());

    // Calculate the projection matrix using the Upscaled FBO dimensions.
    fboProjectionMatrix.setToOrtho2D(0, 0, fboWidth, fboHeight);

    // Initial state
    FrameBuffer currentTarget = fboA;
    Texture currentSourceTexture;
    boolean useFboAAsSource;

    // --- 2. Initial Draw: Sprite -> FBO A ---
    currentTarget.begin();
    Gdx.gl.glClearColor(0f, 0f, 0f, 0f);
    Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

    fboBatch().setProjectionMatrix(fboProjectionMatrix);
    fboBatch().begin();
    BlendUtils.setBlending(fboBatch());
    fboBatch()
        .draw(
            region,
            padding * shaderUpscaling,
            padding * shaderUpscaling,
            unscaledWidth * shaderUpscaling,
            unscaledHeight * shaderUpscaling);
    fboBatch().end();

    currentTarget.end();
    useFboAAsSource = true;
    currentSourceTexture = currentTarget.getColorBufferTexture();

    // --- 3. Ping-Pong Loop for Shader Passes ---
    for (AbstractShader pass : shaders.getEnabledSorted()) {
      Rectangle worldBounds = new Rectangle(1, 1, 0, 0);
      if (pc != null) {
        worldBounds =
            getFboWorldBounds(pc.position(), pc.scale(), Vector2.of(unscaledWidth, unscaledHeight));
      }
      Rectangle shaderBounds = pass.worldBounds();
      if (shaderBounds != null && !worldBounds.intersects(shaderBounds)) {
        continue;
      }
      shadersActiveLastFrame++;

      currentTarget = useFboAAsSource ? fboB : fboA;

      currentTarget.begin();
      Gdx.gl.glClearColor(0f, 0f, 0f, 0f);
      Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

      fboRegion.setRegion(currentSourceTexture);
      fboRegion.flip(false, true);

      fboBatch().setProjectionMatrix(fboProjectionMatrix);
      fboBatch().begin();
      BlendUtils.setBlending(fboBatch());
      pass.bind(fboBatch(), shaderUpscaling);

      float rotation = 0;
      if (pc != null) {
        rotation = pc.rotation() * MathUtils.degreesToRadians;
      }
      setCommonUniforms(
          fboBatch().getShader(),
          fboRegion.getRegionWidth(),
          fboRegion.getRegionHeight(),
          worldBounds,
          rotation);

      fboBatch().draw(fboRegion, 0, 0, fboWidth, fboHeight);
      pass.unbind(fboBatch());
      fboBatch().end();

      currentTarget.end();

      currentSourceTexture = currentTarget.getColorBufferTexture();
      useFboAAsSource = !useFboAAsSource;
    }

    // --- 4. Final Result and Free the other FBO ---
    FrameBuffer unusedFbo = currentTarget == fboA ? fboB : fboA;
    FBO_POOL.free(unusedFbo);

    return currentTarget;
  }

  /**
   * Draws the FBO texture at the world position. This method handles the vertical flip required for
   * FBO textures and applies the world transform using the standard Affine2 transformation.
   *
   * @param position the world position where the texture should be drawn
   * @param texture the region to draw
   * @param config the {@link DrawConfig} controlling the drawing parameters
   */
  public void draw(final Point position, final Texture texture, final DrawConfig config) {
    BlendUtils.setBlending(batch());
    fboRegion.setRegion(texture);
    fboRegion.flip(config.mirrored(), true);
    Affine2 transform = makeTransform(position, config);
    batch()
        .setColor(config.tintColor() != -1 ? ColorUtils.pmaColor(config.tintColor()) : Color.WHITE);
    batch().draw(fboRegion, config.size().x(), config.size().y(), transform);
  }

  /**
   * Draws a sprite at a given position with the specified configuration and rotation.
   *
   * <p>The sprite will only be drawn if its position is within the camera's frustum.
   *
   * @param position the world position where the sprite should be drawn
   * @param sprite the {@link Sprite} to draw
   * @param config the {@link DrawConfig} controlling scaling, tint, and offset
   */
  public void draw(final Point position, final Sprite sprite, final DrawConfig config) {
    BlendUtils.setBlending(batch());
    Affine2 transform = makeTransform(position, config);
    batch()
        .setColor(config.tintColor() != -1 ? ColorUtils.pmaColor(config.tintColor()) : Color.WHITE);
    batch().draw(sprite, config.size().x(), config.size().y(), transform);
  }

  /**
   * Draws a texture from a path at a given position using the specified configuration.
   *
   * <p>This method automatically wraps the texture in a {@link Sprite} using {@link TextureMap} and
   * delegates to {@link #draw(Point, Sprite, DrawConfig)}.
   *
   * @param position the world position where the texture should be drawn
   * @param path the {@link IPath} identifying the texture to draw
   * @param config the {@link DrawConfig} controlling scaling, tint, and offset
   */
  public void draw(final Point position, final IPath path, final DrawConfig config) {
    draw(position, new Sprite(TextureMap.instance().textureAt(path)), config);
  }

  // endregion

  // region Helpers

  /**
   * Sets any common uniforms needed by all shaders (for entity FBOs).
   *
   * @param shader The shader program to set uniforms for
   * @param textureWidth The width of the texture being processed
   * @param textureHeight The height of the texture being processed
   * @param worldBounds The world bounds of the entity
   * @param rotation The rotation of the entity in radians
   */
  private void setCommonUniforms(
      ShaderProgram shader,
      int textureWidth,
      int textureHeight,
      Rectangle worldBounds,
      float rotation) {
    shader.setUniformf("u_time", secondsElapsed);
    shader.setUniformf("u_resolution", textureWidth, textureHeight);
    shader.setUniformf("u_texelSize", 1.0f / textureWidth, 1.0f / textureHeight);
    shader.setUniformf("u_aspect", 1.0f, (float) textureWidth / (float) textureHeight);
    // Mouse position in screen space
    Point mousePos = CursorUtils.positionInWorld();
    Vector3 unprojected = CameraSystem.camera().project(new Vector3(mousePos.x(), mousePos.y(), 0));
    shader.setUniformf(
        "u_mouse", unprojected.x / Game.windowWidth(), unprojected.y / Game.windowHeight());

    shader.setUniformf(
        "u_entityBounds",
        worldBounds.x(),
        worldBounds.y(),
        worldBounds.width(),
        worldBounds.height());
    shader.setUniformf("u_rotation", rotation);
  }

  private Rectangle getFboWorldBounds(Point pos, Vector2 scale, Vector2 size) {
    float posX = pos.x();
    float posY = pos.y();
    float worldWidth = scale.x() * size.x();
    float worldHeight = scale.y() * size.y();
    return new Rectangle(worldWidth, worldHeight, posX, posY);
  }

  private Affine2 makeTransform(Point pos, DrawConfig cfg) {
    float scaleX = cfg.scale().x() * (cfg.mirrored() ? -1f : 1f);
    float scaleY = cfg.scale().y();
    return new Affine2()
        .setToTranslation(pos.x(), pos.y())
        .scale(scaleX, scaleY)
        .translate(cfg.mirrored() ? cfg.size().x() * -1 : 0f, 0f) // adjust for mirroring offset
        .translate(cfg.size().x() / 2f, cfg.size().y() / 2f)
        .rotate(cfg.rotation())
        .translate(-cfg.size().x() / 2f, -cfg.size().y() / 2f);
  }

  private void setTextureFiltering(Texture t) {
    t.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
  }
  // endregion

  /**
   * Gets the total seconds elapsed since the DrawSystem started. If the DrawSystem is not found in
   * the Game systems, returns 0.
   *
   * @return the total seconds elapsed
   */
  public static float secondsElapsed() {
    return getInstance().secondsElapsed;
  }

  /**
   * Gets the number of active shaders in the last frame. If the DrawSystem is not found in the Game
   * systems, returns 0.
   *
   * @return the number of active shaders in the last frame
   */
  public static int shadersActiveLastFrame() {
    return getInstance().shadersActiveLastFrame;
  }
}
