package engine.rendering.renderingPipeline.passes;

import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import engine.components.DrawComponent;
import engine.rendering.AtmosphereRenderer;
import engine.rendering.renderingPipeline.RenderContext;
import engine.rendering.renderingPipeline.RenderPass;
import engine.rendering.renderingPipeline.entities.DSData;
import engine.utils.Vector2;
import engine.utils.components.draw.DepthLayer;
import engine.utils.components.draw.DrawConfig;

import static engine.rendering.renderingPipeline.DrawHandler.makeConfig;
import static engine.rendering.renderingPipeline.DrawHandler.makeTransform;

/**
 * Rendering pass responsible for drawing the base layers of visible entities
 * into an intermediate framebuffer.
 *
 * <p>The base layers are used by the atmosphere and lighting rendering pipeline
 * to determine how entities interact with environmental lighting.
 *
 * <p>Entities
 * behind or at the level depth are excluded. (They are not visible)
 */
public class BaseRenderPass extends RenderPass {

  /**
   * Renders the base layers and stores the resulting framebuffer in the render context.
   *
   * <p>Only entities above the level depth with a non-transparent color
   * are included in the base rendering pass.
   *
   * @param renderContext the context containing the drawn entities and framebuffer references
   */
  @Override
  public void render(RenderContext renderContext) {
    int sceneWidth = renderContext.atmosphereRenderer().width();
    int sceneHeight = renderContext.atmosphereRenderer().height();

    FrameBuffer base = drawToIntermediateFbo(
      renderContext, () -> drawBases(renderContext), null, sceneWidth, sceneHeight
    );

    renderContext.setBaseFbo(base);
  }

  @Override
  public void free(RenderContext renderContext) {
    renderContext.FBO_POOL().free(renderContext.baseFbo());
  }

  /**
   * Draws the bases of the drawn entities for the light pass, see {@link
   * AtmosphereRenderer#beginBases}. Entities behind the level are hidden by it.
   *
   * @param renderContext the context containing the drawn entities and atmosphereRenderer
   */
  private static void drawBases(RenderContext renderContext) {
    renderContext.atmosphereRenderer().beginBases(renderContext.batch());
    for (DSData d : renderContext.drawn()) {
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
