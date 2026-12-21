package engine.rendering.renderingPipeline.passes;

import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import engine.rendering.renderingPipeline.RenderContext;
import engine.rendering.renderingPipeline.RenderPass;

/**
 * Final scene composition and shading.
 */
public class FinalShandeAndComposeRenderPass extends RenderPass {

  /**
   * Final scene composition and shading.
   * @param renderContext context
   */
  @Override
  public void render(RenderContext renderContext) {
    int sceneWidth = renderContext.atmosphereRenderer().width();
    int sceneHeight = renderContext.atmosphereRenderer().height();

    FrameBuffer finalFbo = applyShadersAndCompose(
      renderContext,
      renderContext.gradedFbo(),
      renderContext.fboB(),
      renderContext.sceneShaders(),
      sceneWidth,
      sceneHeight
    );

    renderContext.setFinalFbo(finalFbo);
  }

}
