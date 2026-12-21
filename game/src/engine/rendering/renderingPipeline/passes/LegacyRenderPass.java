package engine.rendering.renderingPipeline.passes;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import engine.Entity;
import engine.components.DrawComponent;
import engine.game.ECSManagement;
import engine.rendering.AtmosphereRenderer;
import engine.rendering.EmissiveSprites;
import engine.rendering.WorldOverlay;
import engine.rendering.renderingPipeline.DrawHandler;
import engine.rendering.renderingPipeline.RenderContext;
import engine.rendering.renderingPipeline.RenderPass;
import engine.rendering.renderingPipeline.entities.DSData;
import engine.systems.CameraSystem;
import engine.utils.Vector2;
import engine.utils.components.draw.BlendUtils;
import engine.utils.components.draw.DepthLayer;
import engine.utils.components.draw.DrawConfig;
import engine.utils.components.draw.shader.AbstractShader;
import engine.utils.components.draw.shader.OutlineShader;
import engine.utils.components.draw.shader.ShaderList;
import engine.utils.logging.DungeonLogger;

import java.util.*;

import static engine.rendering.renderingPipeline.DrawHandler.*;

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

    //can be called foreach pass individually
    int sceneWidth = renderContext.atmosphereRenderer().width();
    int sceneHeight = renderContext.atmosphereRenderer().height();
//
//    // Get FBOs for scene composition/post-processing
//    // TODO: This FBO stuff should probably be moved to the caller. The renderContext should contain the source and target frameBuffer instead
//    FrameBuffer fboA = renderContext.FBO_POOL().obtain(sceneWidth, sceneHeight);
//    FrameBuffer fboB = renderContext.FBO_POOL().obtain(sceneWidth, sceneHeight);
//    setTextureFiltering(fboA.getColorBufferTexture());
//    setTextureFiltering(fboB.getColorBufferTexture());

    // 1. Render Level to its FBO and apply level shaders
    // FrameBuffer levelFbo =
    //  drawToIntermediateFbo(renderContext, () -> drawLevel(renderContext), renderContext.levelShaders(), sceneWidth, sceneHeight);

    // 2. Render each Entity Depth Group to its FBO and apply depth shaders
//    TreeMap<Integer, FrameBuffer> depthFbos = new TreeMap<>();
//    List<DSData> drawn = new ArrayList<>();
//    for (Integer depth : renderContext.sortedEntities().keySet()) {
//      List<DSData> sortedGroup =
//        renderContext.sortedEntities().get(depth).stream()
//          .map(DSData::build)
//          .sorted(
//            Comparator.comparingDouble(
//              (DSData d) -> -(EntityUtils.getPosition(d.e()).y() + d.dc().sortOffset())))
//          .filter(DrawHandler::shouldDraw)
//          .toList();
//
//      if (!sortedGroup.isEmpty()) {
//        drawn.addAll(sortedGroup);
//        ShaderList shaders = renderContext.entityDepthShaders().get(depth);
//        FrameBuffer depthFbo =
//          drawToIntermediateFbo(
//            renderContext, () -> sortedGroup.forEach(x -> drawFinal(renderContext, x)), shaders, sceneWidth, sceneHeight);
//        depthFbos.put(depth, depthFbo);
//      }
//    }

    // 3. Scene Composition Pass: Draw background layers, the level, then foreground layers
//    fboA.begin();
//    Gdx.gl.glClearColor(0f, 0f, 0f, 0f);
//    Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
//
//    renderContext.batch().setProjectionMatrix(renderContext.fboProjectionMatrix().setToOrtho2D(0, 0, sceneWidth, sceneHeight));
//    renderContext.batch().begin();
//    renderContext.batch().setColor(Color.WHITE);
//
//    renderContext.depthFbos()
//      .headMap(DepthLayer.Level.depth(), true)
//      .values()
//      .forEach(fbo -> drawFboToBatch(renderContext, fbo, sceneWidth, sceneHeight));
//    drawFboToBatch(renderContext, renderContext.levelFbo(), sceneWidth, sceneHeight);
//    renderContext.depthFbos()
//      .tailMap(DepthLayer.Level.depth(), false)
//      .values()
//      .forEach(fbo -> drawFboToBatch(renderContext, fbo, sceneWidth, sceneHeight));
//
//    renderContext.batch().setProjectionMatrix(CameraSystem.camera().combined);
//    renderContext.atmosphereRenderer().drawParticles(renderContext.batch());
//
//    renderContext.batch().end();
//    fboA.end();
//
//    renderContext.FBO_POOL().free(renderContext.levelFbo());
//    renderContext.depthFbos().values().forEach(renderContext.FBO_POOL()::free);

    // 4. Atmosphere, 5. Post-Processing Pass (Scene Shaders) on the lit scene & Screen Final Draw
//    Optional<FrameBuffer> emissive =
//      renderContext.drawn().stream().anyMatch(d -> EmissiveSprites.mask(d.dc()).isPresent())
//        ? Optional.of(
//        drawToIntermediateFbo(renderContext, () -> drawEmissive(renderContext,  renderContext.drawn()), null, sceneWidth, sceneHeight))
//        : Optional.empty();

//    FrameBuffer bases =
//      drawToIntermediateFbo(renderContext, () -> drawBases(renderContext,  renderContext.drawn()), null, sceneWidth, sceneHeight);

//    FrameBuffer graded = renderContext.atmosphereRenderer().grade(renderContext.fboA(), renderContext.emissive(), renderContext.baseFbo(), renderContext.batch());

//    renderContext.emissive().ifPresent(renderContext.FBO_POOL()::free);
//    renderContext.FBO_POOL().free(renderContext.baseFbo());
    // drawOverlays(renderContext, graded, renderContext.drawn());

    FrameBuffer finalFbo =
      applyShadersAndCompose(renderContext, renderContext.gradedFbo(), renderContext.fboB(), renderContext.sceneShaders(), sceneWidth, sceneHeight);

    Gdx.gl.glDisable(GL20.GL_DEPTH_TEST);
    renderContext.atmosphereRenderer().present(finalFbo, renderContext.batch());

//    renderContext.FBO_POOL().free(fboA);
//    renderContext.FBO_POOL().free(fboB);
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
        .filter(DrawHandler::shouldDraw)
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

  private static boolean isUpright(DrawComponent dc) {
    // Floor decals and plates lie flat; overhead effects and flying entities float.
    return dc.depth() >= DepthLayer.Normal.depth() && dc.depth() < DepthLayer.AbovePlayer.depth();
  }

}
