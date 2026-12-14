package engine.systems;

import engine.utils.components.draw.shader.AbstractShader;
import engine.utils.components.draw.shader.OutlineShader;
import engine.utils.components.draw.shader.ShaderList;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.inOrder;

class DrawSystemDrawOutlinesTest {

  @Test
  void onlyTogglesEnabledOutlineShadersInRequestedOrder() {
    // Arrange
    OutlineShader enabledOutline = spy(new OutlineShader());
    OutlineShader disabledOutline = spy(new OutlineShader());
    disabledOutline.enabled(false);

    AbstractShader enabledNonOutline = mock(AbstractShader.class);
    when(enabledNonOutline.enabled()).thenReturn(true);

    ShaderList shaders = new ShaderList();
    shaders.add("enabled-outline", enabledOutline);
    shaders.add("disabled-outline", disabledOutline);
    shaders.add("enabled-other", enabledNonOutline);

    // Act
    DrawSystem.drawOutlines(shaders, false);
    DrawSystem.drawOutlines(shaders, true);

    // Assert: the enabled outline is toggled in call order.
    InOrder order = inOrder(enabledOutline);
    order.verify(enabledOutline).drawsOutline(false);
    order.verify(enabledOutline).drawsOutline(true);

    verify(disabledOutline, never()).drawsOutline(false);
    verify(disabledOutline, never()).drawsOutline(true);
    verify(enabledNonOutline, never()).enabled(anyBoolean());
  }
}
