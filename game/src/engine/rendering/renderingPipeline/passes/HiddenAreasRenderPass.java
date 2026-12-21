package engine.rendering.renderingPipeline.passes;

import engine.rendering.renderingPipeline.RenderContext;
import engine.rendering.renderingPipeline.RenderPass;
import engine.utils.Rectangle;
import engine.utils.components.draw.shader.AbstractShader;
import engine.utils.components.draw.shader.LevelHideShader;

import java.util.ArrayList;
import java.util.List;

/**
 * Render pass responsible for hiding areas of the atmosphere that are
 * currently obscured by enabled level-hide shaders.
 *
 * <p>Collects the regions of all active {@link LevelHideShader} instances
 * and forwards them to the atmosphere renderer.
 *
 * @see RenderContext
 */
public class HiddenAreasRenderPass extends RenderPass {

  /**
   * Collects the hidden regions from enabled scene shaders and applies them
   * to the atmosphere renderer.
   *
   * @param renderContext the context containing the scene shaders and atmosphere renderer
   *
   */
  @Override
  public void render(RenderContext renderContext) {
    renderContext.atmosphereRenderer().hide(hiddenAreas(renderContext));
  }

  /**
   * The areas the scene shaders currently black out, see {@link LevelHideShader}.
   *
   * @param renderContext the context containing the scene shaders and atmosphere renderer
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
}
