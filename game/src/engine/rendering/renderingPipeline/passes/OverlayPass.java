package engine.rendering.renderingPipeline.passes;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import engine.game.ECSManagement;
import engine.rendering.WorldOverlay;
import engine.rendering.renderingPipeline.RenderContext;
import engine.rendering.renderingPipeline.RenderPass;
import engine.rendering.renderingPipeline.entities.DSData;
import engine.systems.CameraSystem;
import engine.utils.Vector2;
import engine.utils.components.draw.BlendUtils;
import engine.utils.components.draw.DrawConfig;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static engine.rendering.renderingPipeline.DrawHandler.*;

/**
 * A render pass responsible for rendering outlines and world overlays
 * on top of the lit scene.
 *
 * <p>Outlines highlight interactable entities and retain their original
 * colour independently of the scene lighting. They respect the drawing
 * order of entities, ensuring that outlines are occluded by entities
 * rendered in front of them.
 *
 * <p>World overlays are provided by registered systems implementing
 * {@link WorldOverlay} and are rendered using the world camera's
 * projection matrix.
 *
 * <p>Both outlines and world overlays continue to be rendered while
 * the systems are paused, for example when a pausing dialog is open.
 *
 * <p>Intermediate framebuffers are obtained from the framebuffer pool
 * and released after use.
 * <!--This JavaDoc was created with ChatGPT.-->
 */
public class OverlayPass extends RenderPass {

  @Override
  public void render(RenderContext renderContext) {
    this.drawOverlays(renderContext);
  }

  /**
   * Draws the outlines of the frame and the world overlays of the registered systems onto the lit
   * scene. Like rendering itself, overlays keep drawing while a pausing dialog has stopped the
   * systems.
   */
  private void drawOverlays(RenderContext renderContext) {
    FrameBuffer graded = renderContext.gradedFbo();
    List<DSData> drawn = renderContext.drawn();
    List<WorldOverlay> overlays =
      ECSManagement.systems().values().stream()
        .filter(s -> s instanceof WorldOverlay)
        .map(WorldOverlay.class::cast)
        .toList();
    // Outlines mark what the player can use, so they keep their colour in the dark: render the
    // sprite with its outlines, cut the sprite out and draw the rest over the lit scene.
    Map<DSData, FrameBuffer> outlines = new LinkedHashMap<>();
    renderContext.outlined().forEach(
      (dsd, sprite) -> {
        FrameBuffer outline = processShaders(renderContext, dsd.dc().getSprite(), dsd.dc().shaders(), dsd.pc());
        cutOut(renderContext, outline, sprite);
        renderContext.FBO_POOL().free(sprite);
        outlines.put(dsd, outline);
      });
    renderContext.outlined().clear();
    if (overlays.isEmpty() && outlines.isEmpty()) return;
    int width = graded.getWidth();
    int height = graded.getHeight();
    Optional<FrameBuffer> outlineLayer =
      outlines.isEmpty()
        ? Optional.empty()
        : Optional.of(
        drawToIntermediateFbo(
          renderContext, () -> drawOutlineLayer(renderContext, drawn, outlines), null, width, height));
    outlines.values().forEach(renderContext.FBO_POOL()::free);
    graded.begin();
    renderContext.batch().setProjectionMatrix(
      renderContext.fboProjectionMatrix().setToOrtho2D(0, 0, width, height));
    renderContext.batch().begin();
    outlineLayer.ifPresent(layer -> drawFboToBatch(renderContext, layer, width, height));
    renderContext.batch().setProjectionMatrix(CameraSystem.camera().combined);
    BlendUtils.setBlending(renderContext.batch());
    overlays.forEach(o -> o.drawOverlay(renderContext.batch()));
    renderContext.batch().setColor(Color.WHITE);
    renderContext.batch().end();
    graded.end();
    outlineLayer.ifPresent(renderContext.FBO_POOL()::free);
  }

  /**
   * Draws the outlines in drawing order and erases them where an entity drawn later covers them, so
   * an outline stays behind whatever stands in front of its entity.
   *
   * @param drawn the drawn entities, back to front
   * @param outlines the outline of each outlined entity
   */
  private void drawOutlineLayer(RenderContext renderContext, List<DSData> drawn, Map<DSData, FrameBuffer> outlines) {
    boolean any = false;
    for (DSData d : drawn) {
      FrameBuffer outline = outlines.get(d);
      if (outline != null) {
        BlendUtils.setBlending(renderContext.batch());
        renderContext.batch().setColor(Color.WHITE);
        drawShaded(renderContext, d, outline);
        any = true;
        continue;
      }
      float alpha = d.dc().tintColor() == -1 ? 1f : (d.dc().tintColor() & 0xFF) / 255f;
      if (!any || alpha == 0) continue;
      renderContext.batch().setBlendFunction(GL20.GL_ZERO, GL20.GL_ONE_MINUS_SRC_ALPHA);
      renderContext.batch().setColor(1, 1, 1, alpha);
      DrawConfig conf = makeConfig(d, Vector2.of(d.dc().getWidth(), d.dc().getHeight()), d.pc().scale());
      renderContext.batch()
        .draw(
          d.dc().getSprite(),
          conf.size().x(),
          conf.size().y(),
          makeTransform(d.pc().position(), conf));
    }
    BlendUtils.setBlending(renderContext.batch());
    renderContext.batch().setColor(Color.WHITE);
  }

  /**
   * Subtracts a sprite from its outlined version, which leaves only the outlines. Both must come
   * from {@link RenderPass#processShaders} with the same shaders, so they match in size and, as outline
   * shaders pass the sprite through unchanged, in every sprite pixel.
   *
   * @param target the sprite with its outlines
   * @param sprite the sprite without them
   */
  private void cutOut(RenderContext renderContext, FrameBuffer target, FrameBuffer sprite) {
    int width = target.getWidth();
    int height = target.getHeight();
    renderContext.fboProjectionMatrix().setToOrtho2D(0, 0, width, height);
    target.begin();
    renderContext.fboBatch().setProjectionMatrix(renderContext.fboProjectionMatrix());
    renderContext.fboBatch().begin();
    renderContext.fboBatch().setBlendFunction(GL20.GL_ONE, GL20.GL_ONE);
    Gdx.gl.glBlendEquation(GL20.GL_FUNC_REVERSE_SUBTRACT);
    renderContext.fboRegion().setRegion(sprite.getColorBufferTexture());
    renderContext.fboRegion().flip(false, true);
    renderContext.fboBatch().draw(renderContext.fboRegion(), 0, 0, width, height);
    renderContext.fboBatch().end();
    Gdx.gl.glBlendEquation(GL20.GL_FUNC_ADD);
    target.end();
  }
}

