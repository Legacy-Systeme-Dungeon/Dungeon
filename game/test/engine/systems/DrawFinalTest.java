package engine.systems;
import engine.Entity;
import engine.components.DrawComponent;
import engine.components.PositionComponent;
import engine.rendering.AtmosphereRenderer;
import engine.utils.components.draw.shader.ShaderList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import org.junit.jupiter.api.Test;


import java.lang.reflect.Field;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

  /*
    drawSystem = spy(DrawSystem.getInstance());

    entity = mock(Entity.class);
    dc = mock(DrawComponent.class);
    pc = mock(PositionComponent.class);
    sl = mock(ShaderList.class);

    //Reflections
    Field field = DrawSystem.class.getDeclaredField("atmosphere");
    field.setAccessible(true);
    ar = mock(AtmosphereRenderer.class);
    field.set(drawSystem, ar);

    when(entity.fetch(DrawComponent.class))
      .thenReturn(Optional.of(dc));

    when(entity.fetch(PositionComponent.class))
      .thenReturn(Optional.of(pc));

    when(dc.shaders()).thenReturn(sl);

    doNothing().when(drawSystem)
      .processShaderPassesSingleEntity(any());

    doReturn(true).when(drawSystem)
      .shouldDraw(any());

      Entity entity = mock(Entity.class);
    DrawComponent dc = mock(DrawComponent.class);
    PositionComponent pc = mock(PositionComponent.class);

    when(entity.fetch(DrawComponent.class))
      .thenReturn(Optional.of(dc));

    when(entity.fetch(PositionComponent.class))
      .thenReturn(Optional.of(pc));

    // Act
    DrawSystem.DSData result = DrawSystem.DSData.build(entity);
  }*/

public class DrawFinalTest {
  @Test
    void doesDrawFinalUseTheRightFrameBuffer(){

    DrawSystem drawSystem = spy(DrawSystem.getInstance());
    FrameBuffer fbo = mock(FrameBuffer.class);
    Entity entity = mock(Entity.class);
    DrawComponent dc = mock(DrawComponent.class);
    PositionComponent pc = mock(PositionComponent.class);
    ShaderList sl = mock(ShaderList.class);

    when(entity.fetch(DrawComponent.class))
      .thenReturn(Optional.of(dc));

    when(entity.fetch(PositionComponent.class))
      .thenReturn(Optional.of(pc));

    when(dc.shaders()).thenReturn(sl);

    DrawSystem.DSData data = DrawSystem.DSData.build(entity);

    drawSystem.putEntityFboCache(entity, fbo);

    doNothing().when(drawSystem).drawShaded(any(), any());

    drawSystem.drawFinal(data);

    verify(drawSystem).drawShaded(data, fbo);


  }

}
