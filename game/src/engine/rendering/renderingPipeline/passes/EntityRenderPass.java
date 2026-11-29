package engine.rendering.renderingPipeline.passes;

import com.badlogic.gdx.graphics.glutils.FrameBuffer;

import engine.Entity;
import engine.components.DrawComponent;
import engine.rendering.renderingPipeline.entities.DSData;
import engine.rendering.renderingPipeline.entities.EntityVisibilityChecker;
import engine.rendering.renderingPipeline.RenderContext;
import engine.rendering.renderingPipeline.RenderPass;
import engine.utils.components.draw.DepthLayer;
import engine.utils.components.draw.shader.AbstractShader;
import engine.utils.components.draw.shader.OutlineShader;
import engine.utils.components.draw.shader.ShaderList;

import java.util.List;

import engine.utils.logging.DungeonLogger;

/**
 * Renders entities that require shader processing as part of the rendering pipeline.
 *
 * <p>Registers entities with the atmosphere renderer and processes enabled entity shaders
 * using pooled framebuffers. Generated framebuffers are stored in the render context
 * for subsequent rendering passes.
 *
 * @see RenderContext
 * @see DSData
 */
public class EntityRenderPass extends RenderPass {

  private static final DungeonLogger LOGGER = DungeonLogger.getLogger(EntityRenderPass.class);

  private final EntityVisibilityChecker visibilityChecker;

  // Entities on these layers stand on the floor: they get a contact shadow and raise dust.
  private static final int[] GROUNDED_DEPTHS = {
    DepthLayer.Normal.depth(), DepthLayer.Player.depth()
  };

  /**
   * Creates an entity rendering pass.
   *
   * @param visibilityChecker The checker used to determine whether entities should be rendered
   */
  public EntityRenderPass(EntityVisibilityChecker visibilityChecker) {
    this.visibilityChecker = visibilityChecker;
  }

  /**
   * Hands every entity to the atmosphere and renders entities that require shader
   * processing into pooled FBOs using ping-ponging. These FBOs use LOCAL transformations (padding,
   * scale) and ignore world position/rotation.
   *
   * @param renderContext The context containing the entities and rendering resources
   */
  @Override
  public void render(RenderContext renderContext) {
    for (List<Entity> group : renderContext.sortedEntities().values()) {
      for (Entity entity : group) {
        DSData dsd = DSData.build(entity);
        renderContext.atmosphereRenderer().addEntity(entity, dsd.dc(), dsd.pc(), isGrounded(dsd.dc()));
        if (visibilityChecker.shouldDraw(dsd) && dsd.dc().shaders().hasEnabledShaders()) {
          processShaderPassesSingleEntity(dsd, renderContext);
        }
      }
    }
  }

  private static boolean isGrounded(DrawComponent dc) {
    for (int depth : GROUNDED_DEPTHS) {
      if (dc.depth() == depth) return true;
    }
    return false;
  }

  /**
   * Processes the shader passes for a single entity by rendering to FBOs using ping-ponging.
   *
   * @param dsd the data record of the entity to process
   * @param renderContext The context containing the entities and rendering resources
   */
  private void processShaderPassesSingleEntity(final DSData dsd, RenderContext renderContext) {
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

  private static void drawOutlines(ShaderList shaders, boolean draw) {
    for (AbstractShader shader : shaders.getEnabledSorted()) {
      if (shader instanceof OutlineShader outline) outline.drawsOutline(draw);
    }
  }
}
