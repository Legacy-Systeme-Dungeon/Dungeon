package engine.rendering.renderingPipeline;

import java.util.List;

public class RenderingPipeline {
  private List<RenderPass> renderPasses;
  private RenderContext context;

  public RenderingPipeline(List<RenderPass> renderPasses, RenderContext context) {
    this.renderPasses = renderPasses;
    this.context = context;
  }

  public void execute() {
    for (RenderPass pass : renderPasses) {
      pass.render(context);
    }
  }

  public RenderContext context() {
    return context;
  }

}
