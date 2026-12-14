package engine.systems;

import engine.utils.Rectangle;
import engine.utils.components.draw.shader.AbstractShader;
import engine.utils.components.draw.shader.LevelHideShader;
import engine.utils.components.draw.shader.OutlineShader;
import engine.utils.components.draw.shader.ShaderList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Regression tests for the hidden-area collection logic extracted into HiddenAreasRenderPass. */
class DrawSystemHiddenAreasTest {

  private static final String TEST_ID_PREFIX = "ticket-71-hidden-areas-";

  private DrawSystem drawSystem;
  private ShaderList sceneShaders;
  private ShaderList previousSceneShaders;

  @BeforeEach
  void setUp() throws Exception {
    drawSystem = DrawSystem.getInstance();

    // Use an isolated shader list so other tests cannot affect this singleton's scene shaders.
    java.lang.reflect.Field field = DrawSystem.class.getDeclaredField("sceneShaders");
    field.setAccessible(true);
    previousSceneShaders = (ShaderList) field.get(drawSystem);
    sceneShaders = new ShaderList();
    field.set(drawSystem, sceneShaders);
  }

  @AfterEach
  void tearDown() throws Exception {
    java.lang.reflect.Field field = DrawSystem.class.getDeclaredField("sceneShaders");
    field.setAccessible(true);
    field.set(drawSystem, previousSceneShaders);
  }

  @Test
  void returnsOnlyEnabledHidingLevelShaderRegionsInPriorityOrder() {
    // Arrange
    Rectangle lowPriorityRegion = new Rectangle(10f, 12f, 1f, 2f);
    Rectangle highPriorityRegion = new Rectangle(20f, 22f, 3f, 4f);
    Rectangle showingRegion = new Rectangle(30f, 32f, 5f, 6f);
    Rectangle disabledRegion = new Rectangle(40f, 42f, 7f, 8f);

    LevelHideShader lowPriorityHiding = new LevelHideShader(true, lowPriorityRegion);
    LevelHideShader highPriorityHiding = new LevelHideShader(true, highPriorityRegion);
    LevelHideShader currentlyShowing = new LevelHideShader(false, showingRegion);
    LevelHideShader disabledHiding = new LevelHideShader(true, disabledRegion);
    disabledHiding.enabled(false);
    AbstractShader enabledNonHideShader = new OutlineShader();

    // Priorities are intentionally inserted out of order to check sorted iteration.
    addShader("low-priority-hiding", lowPriorityHiding, 20);
    addShader("currently-showing", currentlyShowing, 0);
    addShader("enabled-non-hide", enabledNonHideShader, 10);
    addShader("disabled-hiding", disabledHiding, 5);
    addShader("high-priority-hiding", highPriorityHiding, 15);

    // Act
    List<Rectangle> hiddenAreas = drawSystem.hiddenAreas();

    // Assert: showing, disabled, and non-LevelHide shaders contribute no region.
    assertEquals(List.of(highPriorityRegion, lowPriorityRegion), hiddenAreas);
  }

  @Test
  void returnsEmptyListWhenNoEnabledLevelHideShaderIsCurrentlyHiding() {
    // Arrange
    LevelHideShader currentlyShowing =
        new LevelHideShader(false, new Rectangle(10f, 10f, 1f, 1f));
    LevelHideShader disabledHiding =
        new LevelHideShader(true, new Rectangle(20f, 20f, 2f, 2f));
    disabledHiding.enabled(false);

    addShader("only-showing", currentlyShowing, 0);
    addShader("only-disabled-hiding", disabledHiding, 1);

    // Act
    List<Rectangle> hiddenAreas = drawSystem.hiddenAreas();

    // Assert
    assertTrue(hiddenAreas.isEmpty());
  }

  private void addShader(String suffix, AbstractShader shader, int priority) {
    String id = TEST_ID_PREFIX + suffix;
    assertTrue(
        sceneShaders.add(id, shader, priority),
        "Shader id should be unique for this test: " + id);
  }
}
