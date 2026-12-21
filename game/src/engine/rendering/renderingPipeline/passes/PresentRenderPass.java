package engine.rendering.renderingPipeline.passes;

import com.badlogic.gdx.Gdx;
import engine.rendering.renderingPipeline.RenderContext;
import engine.rendering.renderingPipeline.RenderPass;
import org.lwjgl.opengl.GL20;

/**
 * Final render pass, drawing the scene composition to screen using the atmosphere renderer.
 */
public class PresentRenderPass extends RenderPass {

  /**
   * Final render pass, drawing the scene composition to screen using the atmosphere renderer.
   * @param renderContext context
   */
  @Override
  public void render(RenderContext renderContext) {
    Gdx.gl.glDisable(GL20.GL_DEPTH_TEST);
    renderContext.atmosphereRenderer().present(renderContext.finalFbo(), renderContext.batch());
  }
}
