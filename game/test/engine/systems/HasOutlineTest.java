package engine.systems;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import engine.utils.components.draw.shader.AbstractShader;
import engine.utils.components.draw.shader.OutlineShader;
import engine.utils.components.draw.shader.ShaderList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class HasOutlineTest {

    private ShaderList shaderList;

    @BeforeEach
    void setUp() {
        shaderList = mock(ShaderList.class);
    }

    @Test
    void doesHasOutlineReturnFalseIfNoOutlineShaderExists() {

      when(shaderList.getEnabledSorted()).thenReturn(List.of(mock(AbstractShader.class)));

      assertFalse(DrawSystem.hasOutline(shaderList));
    }

    @Test
    void doesHasOutlineReturnTrueIfOutlineShaderExists() {

      when(shaderList.getEnabledSorted()).thenReturn(List.of(mock(OutlineShader.class)));

      assertTrue(DrawSystem.hasOutline(shaderList));
    }
}
