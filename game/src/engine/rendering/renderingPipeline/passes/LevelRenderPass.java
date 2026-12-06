package engine.rendering.renderingPipeline.passes;

import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import engine.Entity;
import engine.rendering.renderingPipeline.RenderContext;
import engine.rendering.renderingPipeline.RenderPass;
import engine.rendering.renderingPipeline.entities.DSData;
import engine.rendering.renderingPipeline.entities.EntityVisibilityChecker;

import java.util.List;

/**
 * Render pass responsible for rendering the level's environmental elements.
 * <p>
 * Renders into an intermediate framebuffer using the level shaders provided by the
 * {@link RenderContext}.
 * <p>
 * Entity shadows are rendered only for visible entities at the configured
 * grounded depths. Walls are rendered last to cover shadows and particles
 * that should appear behind them.
 *
 * @see RenderContext
 * @see DSData
 * @see EntityVisibilityChecker
 */
public class LevelRenderPass extends RenderPass {

  private final EntityVisibilityChecker visibilityChecker;

  /**
   * Creates a level render pass.
   *
   * @param visibilityChecker checker used to determine which entities should
   * have their contact shadows rendered
   */
  public LevelRenderPass(EntityVisibilityChecker visibilityChecker) {
    this.visibilityChecker = visibilityChecker;
  }

  /**
   * Renders the level into an intermediate framebuffer using the level shaders.
   * <p>
   * The framebuffer dimensions are obtained from the atmosphere renderer.
   *
   * @param renderContext context providing rendering resources and level data
   */
  @Override
  public void render(RenderContext renderContext) {
    FrameBuffer levelFbo = drawToIntermediateFbo(renderContext,
      () -> drawLevel(renderContext),
      renderContext.levelShaders(),
      renderContext.atmosphereRenderer().width(),
      renderContext.atmosphereRenderer().height());

    //renderContext.levelBuffer()

    // TODO add levelFbo to renderContext record somehow
    // 1. possibly use a mutable wrapper
    // 2. recreate record <-- passing new record problematic with current pipeline implementation
    // 3. ...
  }

  /**
   * Draws the floor, the contact shadows of the entities standing on it and the dust their feet
   * kick up, then the walls, which cover shadows and dust behind them.
   *
   * @param renderContext context providing the batch, sorted entities and
   * atmosphere renderer
   */
  private void drawLevel(RenderContext renderContext) {
    renderContext.atmosphereRenderer().drawFloor(renderContext.batch());

    for (int depth : renderContext.GROUNDED_DEPTHS()) {
      List<Entity> group = renderContext.sortedEntities().get(depth);
      if (group == null) continue;
      group.stream()
        .map(DSData::build)
        .filter(visibilityChecker::shouldDraw)
        .forEach(d -> renderContext.atmosphereRenderer().drawShadow(renderContext.batch(), d.dc(), d.pc()));
    }
    renderContext.atmosphereRenderer().drawGroundParticles(renderContext.batch());
    renderContext.atmosphereRenderer().drawWalls(renderContext.batch(), renderContext.secondsElapsed());
  }
}
