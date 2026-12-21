package engine.rendering.renderingPipeline.passes;

import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import engine.rendering.renderingPipeline.DrawHandler;
import engine.rendering.renderingPipeline.RenderContext;
import engine.rendering.renderingPipeline.RenderPass;
import engine.rendering.renderingPipeline.entities.DSData;
import engine.utils.components.draw.shader.AbstractShader;
import engine.utils.components.draw.shader.OutlineShader;
import engine.utils.components.draw.shader.ShaderList;
import feature.utils.EntityUtils;

import java.util.Comparator;
import java.util.List;

public class EntityDepthGroupRenderPass extends RenderPass {

  @Override
  public void render(RenderContext renderContext) {
    // 2. Render each Entity Depth Group to its FBO and apply depth shaders
    for (Integer depth : renderContext.sortedEntities().keySet()) {
      List<DSData> sortedGroup =
        renderContext.sortedEntities().get(depth).stream()
          .map(DSData::build)
          .sorted(
            Comparator.comparingDouble(
              (DSData d) -> -(EntityUtils.getPosition(d.e()).y() + d.dc().sortOffset())))
          .filter(DrawHandler::shouldDraw)
          .toList();

      if (!sortedGroup.isEmpty()) {
        renderContext.drawn().addAll(sortedGroup);
        ShaderList shaders = renderContext.entityDepthShaders().get(depth);
        FrameBuffer depthFbo =
          drawToIntermediateFbo(
            renderContext, () -> sortedGroup.forEach(x -> drawFinal(renderContext, x)), shaders,
            renderContext.atmosphereRenderer().width(), renderContext.atmosphereRenderer().height());
        renderContext.depthFbos().put(depth, depthFbo);
      }
    }
  }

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
      DrawHandler.drawShaded(renderContext, dsd, finalFbo);
      // An outlined sprite is kept to cut it out of its outline, see drawOverlays.
      if (hasOutline(dsd.dc().shaders())) renderContext.outlined().put(dsd, finalFbo);
      else renderContext.FBO_POOL().free(finalFbo);
      renderContext.entityFboCache().remove(dsd.e());
    } else {
      DrawHandler.draw(renderContext, dsd);
    }
  }

  private boolean hasOutline(ShaderList shaders) {
    for (AbstractShader shader : shaders.getEnabledSorted()) {
      if (shader instanceof OutlineShader) return true;
    }
    return false;
  }

}
