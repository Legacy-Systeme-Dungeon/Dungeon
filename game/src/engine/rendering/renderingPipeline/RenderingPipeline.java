package engine.rendering.renderingPipeline;

import java.util.List;

/**
 * Coordinates the execution of an ordered sequence of render passes.
 * <p>
 * Each render pass is executed sequentially and receives the same
 * {@link RenderContext}, allowing passes to share rendering state
 * and resources.
 */
public class RenderingPipeline {
  private final List<RenderPass> renderPasses;
  private final RenderContext context;

  /**
   * Creates a rendering pipeline with the specified render passes
   * and shared rendering context.
   *
   * @param renderPasses the ordered list of render passes to execute
   * @param context the shared rendering context provided to each pass
   */
  public RenderingPipeline(List<RenderPass> renderPasses, RenderContext context) {
    this.renderPasses = renderPasses;
    this.context = context;
  }

  /**
   * Executes all render passes in their defined order. (Order of list)
   * <p> Each pass receives the pipeline's shared {@link RenderContext}.
   */
  public void execute() {
    for (RenderPass pass : renderPasses) {
      pass.render(context);
    }
  }

  /**
   * Frees up shared FBOs from the RenderContext
   */
  public void freeAll() {
    for (RenderPass pass : renderPasses) {
      pass.free(context);
    }
  }

  /**
   * Getter for the rendering context shared by all render passes.
   *
   * @return the pipeline's shared rendering context
   */
  public RenderContext context() {
    return context;
  }

}
