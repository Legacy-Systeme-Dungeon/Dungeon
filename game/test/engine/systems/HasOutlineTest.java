package engine.systems;

import com.badlogic.gdx.graphics.g3d.Shader;
import engine.utils.components.draw.shader.AbstractShader;
import org.junit.jupiter.api.Test;
import engine.components.DrawComponent;
import engine.components.PositionComponent;
import engine.utils.components.draw.FrameBufferPool;
import engine.utils.components.draw.shader.OutlineShader;
import engine.utils.components.draw.shader.ShaderList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class HasOutlineTest {

    private ShaderList shaderList;
    @BeforeEach
    void setUp(){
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
