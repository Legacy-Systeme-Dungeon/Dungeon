package engine.systems;

import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

import engine.utils.components.draw.shader.AbstractShader;
import engine.utils.components.draw.shader.OutlineShader;
import engine.utils.components.draw.shader.ShaderList;

class DrawSystemDrawOutlinesTest extends DrawSystemRenderingTestSupport {

  @Test
  void drawOutlines_onlyTogglesEnabledOutlineShaders() throws Exception {
    OutlineShader enabledOutline = spy(new OutlineShader());
    OutlineShader disabledOutline = spy(new OutlineShader());
    disabledOutline.enabled(false);

    AbstractShader enabledNonOutline = mock(AbstractShader.class);
    when(enabledNonOutline.enabled()).thenReturn(true);

    ShaderList shaders = new ShaderList();
    shaders.add("enabled-outline", enabledOutline);
    shaders.add("disabled-outline", disabledOutline);
    shaders.add("enabled-other", enabledNonOutline);

    invokePrivate(
        DrawSystem.class,
        drawSystem,
        "drawOutlines",
        new Class<?>[] {ShaderList.class, boolean.class},
        shaders,
        false);

    verify(enabledOutline).drawsOutline(false);
    verify(disabledOutline, never()).drawsOutline(false);
    verify(enabledNonOutline, never()).enabled(anyBoolean());

    clearInvocations(enabledOutline);
    invokePrivate(
        DrawSystem.class,
        drawSystem,
        "drawOutlines",
        new Class<?>[] {ShaderList.class, boolean.class},
        shaders,
        true);

    verify(enabledOutline).drawsOutline(true);
    verify(disabledOutline, never()).drawsOutline(true);
  }
}
