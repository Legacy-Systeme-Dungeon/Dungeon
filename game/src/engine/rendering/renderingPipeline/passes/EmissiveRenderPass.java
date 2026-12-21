package engine.rendering.renderingPipeline.passes;

import com.badlogic.gdx.graphics.Texture;
import engine.rendering.EmissiveSprites;
import engine.rendering.renderingPipeline.RenderContext;
import engine.rendering.renderingPipeline.RenderPass;
import engine.rendering.renderingPipeline.entities.DSData;
import engine.utils.Vector2;
import engine.utils.components.draw.DrawConfig;

import java.util.List;
import java.util.Optional;

import static engine.rendering.renderingPipeline.DrawHandler.makeConfig;
import static engine.rendering.renderingPipeline.DrawHandler.makeTransform;

/**
 * This render pass sets the emissive FBO and draws the glow for emissive sprites. See {@link EmissiveSprites}
 */
public class EmissiveRenderPass extends RenderPass {
  @Override
  public void render(RenderContext renderContext) {
    renderContext.setEmissive(
      renderContext.drawn().stream().anyMatch(d -> EmissiveSprites.mask(d.dc()).isPresent())
        ? Optional.of(
        drawToIntermediateFbo(renderContext, () -> drawEmissive(renderContext, renderContext.drawn()), null,
          renderContext.atmosphereRenderer().width(), renderContext.atmosphereRenderer().height()))
        : Optional.empty()
    );
  }

  @Override
  public void free(RenderContext renderContext) {
    renderContext.emissive().ifPresent(renderContext.FBO_POOL()::free);
  }

  /**
   * This draws where entities glow. See {@link EmissiveSprites} for details.
   *
   * @param drawn the drawn entities, back to front
   */
  private void drawEmissive(RenderContext renderContext, List<DSData> drawn) {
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
}
