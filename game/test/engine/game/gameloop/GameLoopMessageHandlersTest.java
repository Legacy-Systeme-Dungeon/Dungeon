package engine.game.gameloop;

import static org.junit.jupiter.api.Assertions.assertEquals;

import engine.network.MessageDispatcher;
import engine.network.messages.s2c.InitialWorldComplete;
import org.junit.jupiter.api.Test;

/** Tests registration and delegation for extracted game loop message handlers. */
class GameLoopMessageHandlersTest {

  @Test
  void initialWorldCompleteHandlerDelegatesToGameLoop() {
    MessageDispatcher dispatcher = new MessageDispatcher();
    int[] callbackCalls = {0};
    GameLoopMessageHandlers.register(dispatcher, () -> callbackCalls[0]++, entity -> {});

    dispatcher.dispatch(null, new InitialWorldComplete());

    assertEquals(1, callbackCalls[0]);
  }
}
