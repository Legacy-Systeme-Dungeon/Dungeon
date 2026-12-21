package engine.rendering.renderingPipeline.passes;

import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import engine.rendering.renderingPipeline.RenderContext;
import engine.rendering.renderingPipeline.RenderPass;


/**
 * Rendering pass that applies lighting, atmospheric effects, color grading,
 * and bloom to the composed scene.
 *
 * <p>Uses the scene framebuffer, emissive framebuffer, and base framebuffer to
 * produce the final graded image. Intermediate framebuffers are released back
 * to the framebuffer pool once they are no longer needed.
 */
public class GradedRenderPass extends RenderPass {

  /**
   * Applies lighting and atmospheric grading to the composed scene and stores
   * the resulting framebuffer in the render context.
   *
   * <p>After grading, the emissive and base framebuffers are returned to the
   * framebuffer pool.
   *
   * @param renderContext the context containing the scene, emissive and base
   *                      framebuffers, atmosphere renderer, and framebuffer pool
   */
  @Override
  public void render(RenderContext renderContext) {
    FrameBuffer graded = renderContext.atmosphereRenderer().grade(
      renderContext.fboA(), renderContext.emissive(), renderContext.baseFbo(), renderContext.batch()
    );

    renderContext.setGradedFbo(graded);

    // Cleanup done by the respective render passes
//    renderContext.emissive().ifPresent(renderContext.FBO_POOL()::free);
//    renderContext.FBO_POOL().free(renderContext.baseFbo());
  }
}
