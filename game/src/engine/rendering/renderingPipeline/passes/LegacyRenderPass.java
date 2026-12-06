package engine.rendering.renderingPipeline.passes;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Sprite;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.math.Affine2;
import engine.Entity;
import engine.Game;
import engine.components.DrawComponent;
import engine.game.ECSManagement;
import engine.rendering.AtmosphereRenderer;
import engine.rendering.EmissiveSprites;
import engine.rendering.WorldOverlay;
import engine.rendering.renderingPipeline.RenderContext;
import engine.rendering.renderingPipeline.RenderPass;
import engine.rendering.renderingPipeline.entities.DSData;
import engine.systems.CameraSystem;
import engine.utils.Point;
import engine.utils.Rectangle;
import engine.utils.Vector2;
import engine.utils.components.draw.BlendUtils;
import engine.utils.components.draw.ColorUtils;
import engine.utils.components.draw.DepthLayer;
import engine.utils.components.draw.DrawConfig;
import engine.utils.components.draw.shader.AbstractShader;
import engine.utils.components.draw.shader.LevelHideShader;
import engine.utils.components.draw.shader.OutlineShader;
import engine.utils.components.draw.shader.ShaderList;
import engine.utils.logging.DungeonLogger;
import feature.utils.EntityUtils;

import java.util.*;

/**
 * Rendering pass made out of the original DrawSystem.renderScene().
 * This is supposed to be a temporary scaffold as individual steps are moved into their own passes.
 */
public class LegacyRenderPass extends RenderPass {

  private static final DungeonLogger LOGGER = DungeonLogger.getLogger(LegacyRenderPass.class);

  @Override
  public void render(RenderContext renderContext) {
    // Pass 1: Render shaders to FBOs (Entity-local shaders)
    // renderEntitiesPass1(renderContext); // This step makes positional shadows work
    // renderContext.atmosphereRenderer().hide(hiddenAreas(renderContext));

    int sceneWidth = renderContext.atmosphereRenderer().width();
    int sceneHeight = renderContext.atmosphereRenderer().height();

    // Get FBOs for scene composition/post-processing
    // TODO: This FBO stuff should probably be moved to the caller. The renderContext should contain the source and target frameBuffer instead
    FrameBuffer fboA = renderContext.FBO_POOL().obtain(sceneWidth, sceneHeight);
    FrameBuffer fboB = renderContext.FBO_POOL().obtain(sceneWidth, sceneHeight);
    setTextureFiltering(fboA.getColorBufferTexture());
    setTextureFiltering(fboB.getColorBufferTexture());

    // 1. Render Level to its FBO and apply level shaders
    FrameBuffer levelFbo =
      drawToIntermediateFbo(renderContext, () -> drawLevel(renderContext), renderContext.levelShaders(), sceneWidth, sceneHeight);

    // 2. Render each Entity Depth Group to its FBO and apply depth shaders
    TreeMap<Integer, FrameBuffer> depthFbos = new TreeMap<>();
    List<DSData> drawn = new ArrayList<>();
    for (Integer depth : renderContext.sortedEntities().keySet()) {
      List<DSData> sortedGroup =
        renderContext.sortedEntities().get(depth).stream()
          .map(DSData::build)
          .sorted(
            Comparator.comparingDouble(
              (DSData d) -> -(EntityUtils.getPosition(d.e()).y() + d.dc().sortOffset())))
          .filter(LegacyRenderPass::shouldDraw)
          .toList();

      if (!sortedGroup.isEmpty()) {
        drawn.addAll(sortedGroup);
        ShaderList shaders = renderContext.entityDepthShaders().get(depth);
        FrameBuffer depthFbo =
          drawToIntermediateFbo(
            renderContext, () -> sortedGroup.forEach(x -> drawFinal(renderContext, x)), shaders, sceneWidth, sceneHeight);
        depthFbos.put(depth, depthFbo);
      }
    }

    // 3. Scene Composition Pass: Draw background layers, the level, then foreground layers
    fboA.begin();
    Gdx.gl.glClearColor(0f, 0f, 0f, 0f);
    Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

    renderContext.batch().setProjectionMatrix(renderContext.fboProjectionMatrix().setToOrtho2D(0, 0, sceneWidth, sceneHeight));
    renderContext.batch().begin();
    renderContext.batch().setColor(Color.WHITE);

    depthFbos
      .headMap(DepthLayer.Level.depth(), true)
      .values()
      .forEach(fbo -> drawFboToBatch(renderContext, fbo, sceneWidth, sceneHeight));
    drawFboToBatch(renderContext, levelFbo, sceneWidth, sceneHeight);
    depthFbos
      .tailMap(DepthLayer.Level.depth(), false)
      .values()
      .forEach(fbo -> drawFboToBatch(renderContext, fbo, sceneWidth, sceneHeight));

    renderContext.batch().setProjectionMatrix(CameraSystem.camera().combined);
    renderContext.atmosphereRenderer().drawParticles(renderContext.batch());

    renderContext.batch().end();
    fboA.end();

    renderContext.FBO_POOL().free(levelFbo);
    depthFbos.values().forEach(renderContext.FBO_POOL()::free);

    // 4. Atmosphere, 5. Post-Processing Pass (Scene Shaders) on the lit scene & Screen Final Draw
    Optional<FrameBuffer> emissive =
      drawn.stream().anyMatch(d -> EmissiveSprites.mask(d.dc()).isPresent())
        ? Optional.of(
        drawToIntermediateFbo(renderContext, () -> drawEmissive(renderContext, drawn), null, sceneWidth, sceneHeight))
        : Optional.empty();
    FrameBuffer bases =
      drawToIntermediateFbo(renderContext, () -> drawBases(renderContext, drawn), null, sceneWidth, sceneHeight);
    FrameBuffer graded = renderContext.atmosphereRenderer().grade(fboA, emissive, bases, renderContext.batch());
    emissive.ifPresent(renderContext.FBO_POOL()::free);
    renderContext.FBO_POOL().free(bases);
    drawOverlays(renderContext, graded, drawn);
    FrameBuffer finalFbo =
      applyShadersAndCompose(renderContext, graded, fboB, renderContext.sceneShaders(), sceneWidth, sceneHeight);

    Gdx.gl.glDisable(GL20.GL_DEPTH_TEST);
    renderContext.atmosphereRenderer().present(finalFbo, renderContext.batch());

    renderContext.FBO_POOL().free(fboA);
    renderContext.FBO_POOL().free(fboB);
  }


  private void renderEntitiesPass1(RenderContext renderContext) {
    for (List<Entity> group : renderContext.sortedEntities().values()) {
      for (Entity entity : group) {
        DSData dsd = DSData.build(entity);
        renderContext.atmosphereRenderer().addEntity(entity, dsd.dc(), dsd.pc(), isGrounded(renderContext, dsd.dc()));
        if (shouldDraw(dsd) && dsd.dc().shaders().hasEnabledShaders()) {
          processShaderPassesSingleEntity(renderContext, dsd);
        }
      }
    }
  }

  /**
   * Processes the shader passes for a single entity by rendering to FBOs using ping-ponging.
   *
   * @param dsd the data record of the entity to process
   */
  private void processShaderPassesSingleEntity(RenderContext renderContext, final DSData dsd) {
    // The outline is drawn over the lit scene, see drawOverlays.
    drawOutlines(dsd.dc().shaders(), false);
    FrameBuffer generated = processShaders(renderContext, dsd.dc().getSprite(), dsd.dc().shaders(), dsd.pc());
    drawOutlines(dsd.dc().shaders(), true);
    FrameBuffer oldFbo = renderContext.entityFboCache().put(dsd.e(), generated);
    if (oldFbo != null) {
      LOGGER.warn("Entity FBO cache overwrite for entity: " + dsd.e());
      renderContext.FBO_POOL().free(oldFbo);
    }
  }

  // DRAW methods

  /**
   * Draws the final output for an entity, either from its FBO (if shaders were applied) or the
   * original sprite.
   *
   * @param dsd the data record of the entity to draw
   */
  private void drawFinal(RenderContext renderContext, final DSData dsd) {
    FrameBuffer finalFbo = renderContext.entityFboCache().get(dsd.e()
    );

    if (finalFbo != null) {
      drawShaded(renderContext, dsd, finalFbo);
      // An outlined sprite is kept to cut it out of its outline, see drawOverlays.
      if (hasOutline(dsd.dc().shaders())) renderContext.outlined().put(dsd, finalFbo);
      else renderContext.FBO_POOL().free(finalFbo);
      renderContext.entityFboCache().remove(dsd.e());
    } else {
      draw(renderContext, dsd);
    }
  }

  /**
   * Draws the floor, the contact shadows of the entities standing on it and the dust their feet
   * kick up, then the walls, which cover shadows and dust behind them.
   */
  private void drawLevel(RenderContext renderContext) {
    renderContext.atmosphereRenderer().drawFloor(renderContext.batch());

    for (int depth : renderContext.GROUNDED_DEPTHS()) {
      List<Entity> group = renderContext.sortedEntities().get(depth);
      if (group == null) continue;
      group.stream()
        .map(DSData::build)
        .filter(LegacyRenderPass::shouldDraw)
        .forEach(d -> renderContext.atmosphereRenderer().drawShadow(renderContext.batch(), d.dc(), d.pc()));
    }
    renderContext.atmosphereRenderer().drawGroundParticles(renderContext.batch());
    renderContext.atmosphereRenderer().drawWalls(renderContext.batch(), renderContext.secondsElapsed());
  }


  private static void drawOutlines(ShaderList shaders, boolean draw) {
    for (AbstractShader shader : shaders.getEnabledSorted()) {
      if (shader instanceof OutlineShader outline) outline.drawsOutline(draw);
    }
  }

  /**
   * Draws the outlines of the frame and the world overlays of the registered systems onto the lit
   * scene. Like rendering itself, overlays keep drawing while a pausing dialog has stopped the
   * systems.
   *
   * @param graded the lit scene
   * @param drawn the drawn entities, back to front
   */
  private void drawOverlays(RenderContext renderContext, FrameBuffer graded, List<DSData> drawn) {
    List<WorldOverlay> overlays =
      ECSManagement.systems().values().stream()
        .filter(s -> s instanceof WorldOverlay)
        .map(WorldOverlay.class::cast)
        .toList();
    // Outlines mark what the player can use, so they keep their colour in the dark: render the
    // sprite with its outlines, cut the sprite out and draw the rest over the lit scene.
    Map<DSData, FrameBuffer> outlines = new LinkedHashMap<>();
    renderContext.outlined().forEach(
      (dsd, sprite) -> {
        FrameBuffer outline = processShaders(renderContext, dsd.dc().getSprite(), dsd.dc().shaders(), dsd.pc());
        cutOut(renderContext, outline, sprite);
        renderContext.FBO_POOL().free(sprite);
        outlines.put(dsd, outline);
      });
    renderContext.outlined().clear();
    if (overlays.isEmpty() && outlines.isEmpty()) return;
    int width = graded.getWidth();
    int height = graded.getHeight();
    Optional<FrameBuffer> outlineLayer =
      outlines.isEmpty()
        ? Optional.empty()
        : Optional.of(
        drawToIntermediateFbo(
          renderContext, () -> drawOutlineLayer(renderContext, drawn, outlines), null, width, height));
    outlines.values().forEach(renderContext.FBO_POOL()::free);
    graded.begin();
    renderContext.batch().setProjectionMatrix(renderContext.fboProjectionMatrix().setToOrtho2D(0, 0, width, height));
    renderContext.batch().begin();
    outlineLayer.ifPresent(layer -> drawFboToBatch(renderContext, layer, width, height));
    renderContext.batch().setProjectionMatrix(CameraSystem.camera().combined);
    BlendUtils.setBlending(renderContext.batch());
    overlays.forEach(o -> o.drawOverlay(renderContext.batch()));
    renderContext.batch().setColor(Color.WHITE);
    renderContext.batch().end();
    graded.end();
    outlineLayer.ifPresent(renderContext.FBO_POOL()::free);
  }

  /**
   * Draws the outlines in drawing order and erases them where an entity drawn later covers them, so
   * an outline stays behind whatever stands in front of its entity.
   *
   * @param drawn the drawn entities, back to front
   * @param outlines the outline of each outlined entity
   */
  private void drawOutlineLayer(RenderContext renderContext, List<DSData> drawn, Map<DSData, FrameBuffer> outlines) {
    boolean any = false;
    for (DSData d : drawn) {
      FrameBuffer outline = outlines.get(d);
      if (outline != null) {
        BlendUtils.setBlending(renderContext.batch());
        renderContext.batch().setColor(Color.WHITE);
        drawShaded(renderContext, d, outline);
        any = true;
        continue;
      }
      float alpha = d.dc().tintColor() == -1 ? 1f : (d.dc().tintColor() & 0xFF) / 255f;
      if (!any || alpha == 0) continue;
      renderContext.batch().setBlendFunction(GL20.GL_ZERO, GL20.GL_ONE_MINUS_SRC_ALPHA);
      renderContext.batch().setColor(1, 1, 1, alpha);
      DrawConfig conf = makeConfig(d, Vector2.of(d.dc().getWidth(), d.dc().getHeight()), d.pc().scale());
      renderContext.batch()
        .draw(
          d.dc().getSprite(),
          conf.size().x(),
          conf.size().y(),
          makeTransform(d.pc().position(), conf));
    }
    BlendUtils.setBlending(renderContext.batch());
    renderContext.batch().setColor(Color.WHITE);
  }

  /**
   * Draws an entity's shader result at the entity, with the shaders' padding around the sprite.
   *
   * @param dsd the data record of the entity
   * @param shaded the shader result, rendered by {@link #processShaders}
   */
  private static void drawShaded(RenderContext renderContext, final DSData dsd, final FrameBuffer shaded) {
    Texture fboTexture = shaded.getColorBufferTexture();

    float worldWidth = dsd.dc().getWidth();
    float worldHeight = dsd.dc().getHeight();

    float padding = dsd.dc().shaders().getTotalPadding();
    float paddingX = padding / dsd.dc().getSpriteWidth();
    float paddingY = padding / dsd.dc().getSpriteHeight();

    // Final world size includes padding on all sides
    Vector2 finalWorldSize =
      Vector2.of(
        worldWidth + 2 * paddingX * worldWidth, worldHeight + 2 * paddingY * worldHeight);

    // Scale is being factored into the transformation everywhere except the position, since it is
    // passed directly to the draw method. Thus, we need to factor it in here to offset the
    // padding.
    Point offsetPosition =
      dsd.pc()
        .position()
        .translate(
          -paddingX * dsd.pc().scale().x() * worldWidth,
          -paddingY * dsd.pc().scale().y() * worldHeight);

    DrawConfig conf = makeConfig(dsd, finalWorldSize, dsd.pc().scale());
    draw(renderContext, offsetPosition, fboTexture, conf);
  }

  /**
   * Draws the FBO texture at the world position. This method handles the vertical flip required for
   * FBO textures and applies the world transform using the standard Affine2 transformation.
   *
   * @param position the world position where the texture should be drawn
   * @param texture the region to draw
   * @param config the {@link DrawConfig} controlling the drawing parameters
   */
  public static void draw(RenderContext renderContext, final Point position, final Texture texture, final DrawConfig config) {
    BlendUtils.setBlending(renderContext.batch());
    renderContext.fboRegion().setRegion(texture);
    renderContext.fboRegion().flip(config.mirrored(), true);
    Affine2 transform = makeTransform(position, config);
    renderContext.batch()
      .setColor(config.tintColor() != -1 ? ColorUtils.pmaColor(config.tintColor()) : Color.WHITE);
    renderContext.batch().draw(renderContext.fboRegion(), config.size().x(), config.size().y(), transform);
  }

  private static void draw(RenderContext renderContext, final DSData dsd) {
    Sprite sprite = dsd.dc().getSprite();
    DrawConfig conf =
      makeConfig(dsd, Vector2.of(dsd.dc().getWidth(), dsd.dc().getHeight()), dsd.pc().scale());
    draw(renderContext, dsd.pc().position(), sprite, conf);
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
  public static void draw(RenderContext renderContext, final Point position, final Sprite sprite, final DrawConfig config) {
    BlendUtils.setBlending(renderContext.batch());
    Affine2 transform = makeTransform(position, config);
    renderContext.batch()
      .setColor(config.tintColor() != -1 ? ColorUtils.pmaColor(config.tintColor()) : Color.WHITE);
    renderContext.batch().draw(sprite, config.size().x(), config.size().y(), transform);
  }

  /**
   * Draws where the entities glow, see {@link EmissiveSprites}: the masks of glowing sprites in
   * white, every other sprite in black, in drawing order, so an entity in front of a screen covers
   * its glow.
   *
   * @param drawn the drawn entities, back to front
   */
  private static void drawEmissive(RenderContext renderContext, List<DSData> drawn) {
    for (DSData d : drawn) {
      Optional<Texture> mask = EmissiveSprites.mask(d.dc());
      renderContext.emissiveSprite().set(d.dc().getSprite());
      mask.ifPresent(renderContext.emissiveSprite()::setTexture);
      DrawConfig conf = makeConfig(d, Vector2.of(d.dc().getWidth(), d.dc().getHeight()), d.pc().scale());
      // Premultiplied: a half transparent sprite covers or glows half as much.
      float alpha = d.dc().tintColor() == -1 ? 1f : (d.dc().tintColor() & 0xFF) / 255f;
      float glow = mask.isPresent() ? alpha : 0f;
      renderContext.batch().setColor(glow, glow, glow, alpha);
      renderContext.batch()
        .draw(
          renderContext.emissiveSprite(),
          conf.size().x(),
          conf.size().y(),
          makeTransform(d.pc().position(), conf));
    }
  }

  /**
   * Draws the bases of the drawn entities for the light pass, see {@link
   * AtmosphereRenderer#beginBases}. Entities behind the level are hidden by it.
   *
   * @param drawn the drawn entities, in drawing order
   */
  private static void drawBases(RenderContext renderContext, List<DSData> drawn) {
    renderContext.atmosphereRenderer().beginBases(renderContext.batch());
    for (DSData d : drawn) {
      if (d.dc().depth() <= DepthLayer.Level.depth() || (d.dc().tintColor() & 0xFF) == 0) continue;
      renderContext.atmosphereRenderer().baseColor(renderContext.batch(), d.dc(), d.pc(), isUpright(d.dc()));
      DrawConfig conf = makeConfig(d, Vector2.of(d.dc().getWidth(), d.dc().getHeight()), d.pc().scale());
      renderContext.batch()
        .draw(
          d.dc().getSprite(),
          conf.size().x(),
          conf.size().y(),
          makeTransform(d.pc().position(), conf));
    }
    renderContext.atmosphereRenderer().endBases(renderContext.batch());
  }


  // UTILITIES

  /**
   * Subtracts a sprite from its outlined version, which leaves only the outlines. Both must come
   * from {@link #processShaders} with the same shaders, so they match in size and, as outline
   * shaders pass the sprite through unchanged, in every sprite pixel.
   *
   * @param target the sprite with its outlines
   * @param sprite the sprite without them
   */
  private static void cutOut(RenderContext renderContext, FrameBuffer target, FrameBuffer sprite) {
    int width = target.getWidth();
    int height = target.getHeight();
    renderContext.fboProjectionMatrix().setToOrtho2D(0, 0, width, height);
    target.begin();
    renderContext.fboBatch().setProjectionMatrix(renderContext.fboProjectionMatrix());
    renderContext.fboBatch().begin();
    renderContext.fboBatch().setBlendFunction(GL20.GL_ONE, GL20.GL_ONE);
    Gdx.gl.glBlendEquation(GL20.GL_FUNC_REVERSE_SUBTRACT);
    renderContext.fboRegion().setRegion(sprite.getColorBufferTexture());
    renderContext.fboRegion().flip(false, true);
    renderContext.fboBatch().draw(renderContext.fboRegion(), 0, 0, width, height);
    renderContext.fboBatch().end();
    Gdx.gl.glBlendEquation(GL20.GL_FUNC_ADD);
    target.end();
  }

  /**
   * Checks if an entity should be drawn. By checking:
   *
   * <ol>
   *   <li>The entity itself is visible
   *   <li>Any corner of the sprite is visible
   * </ol>
   *
   * @param data the components of the entity to check
   * @return true if the entity should be drawn, false otherwise
   * @see DrawComponent#isVisible()
   */
  private static boolean shouldDraw(DSData data) {
    if (!data.dc().isVisible()) {
      return false;
    }

    Rectangle cameraBounds = CameraSystem.getCameraWorldBounds();

    Point pos = data.pc().position();
    float width = data.dc().getWidth() * data.pc().scale().x();
    float height = data.dc().getHeight() * data.pc().scale().y();
    List<Point> corners =
      List.of(
        pos.translate(0, 0),
        pos.translate(width, 0),
        pos.translate(0, height),
        pos.translate(width, height));
    Point entityCenter = EntityUtils.getPosition(data.e());

    return Game.currentLevel()
      .map(
        level ->
          cameraBounds.intersects(new Rectangle(width, height, pos.x(), pos.y()))
            || corners.stream().anyMatch(cameraBounds::contains)
            || level.tileAt(entityCenter).filter(tile -> tile.visible()).isPresent())
      .orElse(false);
  }

  private static Affine2 makeTransform(Point pos, DrawConfig cfg) {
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

  private static DrawConfig makeConfig(DSData dsd, Vector2 size, Vector2 scale) {
    return new DrawConfig(
      Vector2.ZERO,
      size,
      scale,
      dsd.dc().tintColor(),
      dsd.dc().currentAnimation().getConfig().mirrored(),
      dsd.pc().rotation());
  }

  /**
   * The areas the scene shaders currently black out, see {@link LevelHideShader}.
   *
   * @return the hidden areas
   */
  private static List<Rectangle> hiddenAreas(RenderContext renderContext) {
    List<Rectangle> areas = new ArrayList<>();
    for (AbstractShader shader : renderContext.sceneShaders().getEnabledSorted()) {
      if (shader instanceof LevelHideShader hide && hide.hiding()) areas.add(hide.region());
    }
    return areas;
  }

  private static boolean isUpright(DrawComponent dc) {
    // Floor decals and plates lie flat; overhead effects and flying entities float.
    return dc.depth() >= DepthLayer.Normal.depth() && dc.depth() < DepthLayer.AbovePlayer.depth();
  }

  // TODO: we only need the grounded depths. pass that instead
  private static boolean isGrounded(RenderContext renderContext, DrawComponent dc) {
    for (int depth : renderContext.GROUNDED_DEPTHS()) {
      if (dc.depth() == depth) return true;
    }
    return false;
  }

  private static boolean hasOutline(ShaderList shaders) {
    for (AbstractShader shader : shaders.getEnabledSorted()) {
      if (shader instanceof OutlineShader) return true;
    }
    return false;
  }
}
