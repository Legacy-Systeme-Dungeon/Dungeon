package engine.game;

import static com.badlogic.gdx.graphics.GL20.GL_COLOR_BUFFER_BIT;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.assets.AssetManager;
import com.badlogic.gdx.backends.headless.HeadlessFiles;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.utils.Scaling;
import com.badlogic.gdx.utils.viewport.ScalingViewport;
import engine.Entity;
import engine.Game;
import engine.System;
import engine.components.DrawComponent;
import engine.components.PositionComponent;
import engine.game.gameloop.GameLoopMessageHandlers;
import engine.language.Translation;
import engine.level.loader.DungeonLoader;
import engine.network.ConnectionListener;
import engine.network.NetworkTelemetry;
import engine.network.client.ClientNetwork;
import engine.network.messages.c2s.InitialWorldReady;
import engine.network.messages.c2s.InputMessage;
import engine.network.messages.s2c.LevelChangeEvent;
import engine.network.server.SoundTracker;
import engine.sound.player.GdxSoundPlayer;
import engine.sound.player.ISoundPlayer;
import engine.sound.player.NoSoundPlayer;
import engine.systems.CameraSystem;
import engine.systems.DrawSystem;
import engine.systems.FrictionSystem;
import engine.systems.LevelSystem;
import engine.systems.MoveSystem;
import engine.systems.NetworkPositionSmoothingSystem;
import engine.systems.PositionSystem;
import engine.systems.VelocitySystem;
import engine.systems.input.InputManager;
import engine.systems.input.InputSystem;
import engine.systems.input.JoystickSystem;
import engine.systems.input.MovementInputSystem;
import engine.time.PlayClockRuntime;
import engine.tracking.TrackingRuntime;
import engine.utils.Direction;
import engine.utils.IVoidFunction;
import engine.utils.components.MissingComponentException;
import engine.utils.logging.DungeonLogger;
import feature.entities.deco.DecoFactory;
import feature.hud.PauseMenuHudSystem;
import feature.hud.dialogs.DialogFactory;
import feature.prefabs.PrefabSide;
import feature.prefabs.PrefabSpawner;
import feature.questlog.QuestLogHudSystem;
import feature.shader.ShaderSyncSystem;
import feature.shader.ShaderSystem;
import feature.systems.AttributeBarSystem;
import feature.systems.DebugDrawSystem;
import feature.utils.CheckPatternPainter;
import feature.utils.EntityUtils;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/**
 * The Dungeon-GameLoop.
 *
 * <p>This class contains the game loop method that is connected with libGDX. It controls the system
 * flow, will execute the Systems, and triggers the event callbacks configured in the {@link
 * PreRunConfiguration}.
 *
 * <p>Use {@link #run()} to start the game.
 *
 * <p>All API methods can also be accessed via the {@link engine.Game} class.
 */
public final class GameLoop extends ScreenAdapter {
  private static final DungeonLogger LOGGER = DungeonLogger.getLogger(GameLoop.class);
  private static final String T_DISCONNECTED_FROM_SERVER = "disconnected_from_server";
  private static final String T_DISCONNECTED_FROM_SERVER_REASON = "disconnected_from_server_reason";
  private static final Translation trans = new Translation("game_loop");
  private static ISoundPlayer soundPlayer = new NoSoundPlayer();
  private static Stage stage;
  private boolean doSetup = true;
  private int displayModeTransitionFrames = 0;
  private volatile boolean initialWorldCompleteReceived = false;
  private volatile boolean initialWorldReadySent = false;
  private volatile boolean initialWorldClientReady = false;
  private static final Set<IResizable> resizables = new HashSet<>();
  private static String windowTitle = "Dungeon";
  private static Supplier<? extends Screen> initialScreenSupplier;
  private static com.badlogic.gdx.Game application;
  private static GameLoop preparedMenuGameLoop;
  private static GameLoop preparedStandaloneGameLoop;
  private static boolean standaloneSelectionSkipped;
  private boolean showStandaloneCharacterSelection;

  /**
   * Initializes the runtime entities and shaders for the newly loaded level.
   *
   * <p>On the server, removes the old level entities and re-adds the players at the level start. On
   * clients, removes local entities while preserving server-owned entities for network
   * reconciliation, then spawns the new client-side prefabs.
   */
  public static final IVoidFunction onLevelLoad =
      () -> {
        if (Game.isCheckPatternEnabled())
          Game.currentLevel()
              .ifPresent(level -> CheckPatternPainter.paintCheckerPattern(level.layout()));

        boolean serverAuthority = PreRunConfiguration.isNetworkServer();

        if (PreRunConfiguration.multiplayerEnabled() && serverAuthority) {
          Game.network().broadcast(LevelChangeEvent.currentLevel(), true);
        }

        if (serverAuthority) {
          SoundTracker.instance().clear();
          Game.system(ShaderSystem.class, ShaderSystem::clear);
        } else if (!PreRunConfiguration.multiplayerEnabled()) {
          Game.system(ShaderSystem.class, ShaderSystem::clear);
        } else {
          Game.system(ShaderSyncSystem.class, ShaderSyncSystem::clearTargetShaders);
        }

        List<Entity> allPlayers = serverAuthority ? ECSManagement.allPlayers().toList() : List.of();
        if (serverAuthority) {
          PrefabSpawner.clear(PrefabSide.SERVER);
          allPlayers.forEach(ECSManagement::remove);
          if (Game.isSingleplayer()) {
            PrefabSpawner.clear(PrefabSide.CLIENT);
          }
        }

        if (!serverAuthority) { // no authority
          PrefabSpawner.clear(PrefabSide.CLIENT);
          Game.entities().filter(Entity::isLocal).toList().forEach(Game::remove);
          Game.currentLevel().ifPresent(level -> PrefabSpawner.spawn(level, PrefabSide.CLIENT));
          return;
        }

        try {
          Game.entities().filter(entity -> !allPlayers.contains(entity)).forEach(Game::remove);
          allPlayers.forEach(
              entity -> {
                placeOnLevelStart(entity);
                ECSManagement.add(entity);
              });
        } catch (MissingComponentException e) {
          LOGGER.warn(e.getMessage());
        }

        Game.currentLevel()
            .ifPresent(
                level -> {
                  PrefabSpawner.spawn(level, PrefabSide.SERVER);
                  level
                      .decorations()
                      .forEach(tuple -> Game.add(DecoFactory.createDeco(tuple.b(), tuple.a())));
                  if (Game.isSingleplayer()) {
                    PrefabSpawner.spawn(level, PrefabSide.CLIENT);
                  }
                });

        PreRunConfiguration.userOnLevelLoad().accept(true);
      };

  // for singleton
  private GameLoop() {}

  /**
   * Starts the dungeon.
   *
   * <p>If multiplayer is enabled and this is a network server, no window will be created, instead
   * the server will run headless.
   *
   * @see PreRunConfiguration
   */
  public static void run() {
    Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
    config.setWindowSizeLimits(0, 0, 9999, 9999);
    config.setForegroundFPS(PreRunConfiguration.frameRate());
    config.setResizable(PreRunConfiguration.resizeable());
    config.setTitle(Game.windowTitle());
    config.setWindowIcon(PreRunConfiguration.logoPath().pathString());
    config.disableAudio(PreRunConfiguration.disableAudio());
    config.setWindowListener(WindowEventManager.windowListener());
    config.useGlfwAsync();
    if (PreRunConfiguration.fullScreen()) {
      config.setFullscreenMode(Lwjgl3ApplicationConfiguration.getDisplayMode());
    } else {
      config.setWindowedMode(PreRunConfiguration.windowWidth(), PreRunConfiguration.windowHeight());
    }

    if (!PreRunConfiguration.multiplayerEnabled() || Game.isMultiplayerClient()) {
      application =
          new com.badlogic.gdx.Game() {
            @Override
            public void create() {
              if (Gdx.audio != null && !PreRunConfiguration.disableAudio()) {
                soundPlayer = new GdxSoundPlayer(new AssetManager());
              }
              setScreen(
                  initialScreenSupplier != null ? initialScreenSupplier.get() : new GameLoop());
            }

            @Override
            public void render() {
              soundPlayer.update(Gdx.graphics.getDeltaTime());
              super.render();
            }

            @Override
            public void dispose() {
              try {
                super.dispose();
              } finally {
                soundPlayer.dispose();
                soundPlayer = new NoSoundPlayer();
              }
            }
          };
      try {
        new Lwjgl3Application(application, config);
      } finally {
        HostSession.stopHosting();
      }
    } else {
      // Server mode does not create a window.
      new GameLoop().setup();
    }
  }

  /**
   * Sets the supplier for the initial {@link Screen} shown when the application starts.
   *
   * <p>By default the application starts directly in the {@link GameLoop}. Setting a supplier (for
   * example a {@link MainMenuScreen}) shows that screen first; use {@link #startGame()} to
   * transition to the actual game later. Has no effect in headless server mode.
   *
   * <p>The supplier is invoked after the libGDX application (and therefore the GL context) has been
   * created.
   *
   * @param supplier factory for the initial screen, or {@code null} to start in the game loop
   */
  public static void initialScreen(final Supplier<? extends Screen> supplier) {
    initialScreenSupplier = supplier;
  }

  /**
   * Switches the active screen to a fresh {@link GameLoop}, starting the engine game.
   *
   * <p>Intended to be called from the initial screen (e.g. the {@link MainMenuScreen}) to leave the
   * menu and enter the game. The game-specific setup configured via {@link
   * PreRunConfiguration#userOnSetup(IVoidFunction)} runs on the first frame of the new game loop.
   */
  public static void startGame() {
    if (application != null) {
      GameLoop prepared = preparedMenuGameLoop;
      preparedMenuGameLoop = null;
      if (prepared == null) {
        prepared = preparedStandaloneGameLoop;
        preparedStandaloneGameLoop = null;
      }
      application.setScreen(prepared == null ? new GameLoop() : prepared);
    } else {
      LOGGER.warn("Cannot start the game screen: no active libGDX application.");
    }
  }

  /** Skips the standalone character prompt for special local modes such as the level editor. */
  public static void skipStandaloneCharacterSelection() {
    standaloneSelectionSkipped = true;
  }

  /** Starts the local runtime after the standalone player has committed a character choice. */
  public static void finishStandaloneCharacterSelection() {
    if (!Game.isSingleplayer() || preparedStandaloneGameLoop == null) {
      return;
    }
    Game.network().start();
    Game.player()
        .ifPresent(
            player -> {
              TrackingRuntime.startSingleplayerSession(player.id());
              Game.playClock().participantJoined((short) 0, player.id());
            });
    startGame();
  }

  /**
   * Prepares gameplay handlers and project setup after a menu-owned connection is accepted.
   *
   * <p>The menu polls the client transport until {@code ConnectAck}. This method is called from
   * that render-thread lifecycle callback, before {@link ClientNetwork#pollAndDispatch()} drains
   * queued initial-world messages. It deliberately does not initialize or start networking again.
   */
  public static void prepareForMenuConnection() {
    if (!Game.isMultiplayerClient()) {
      throw new IllegalStateException("Menu connection setup requires a multiplayer client.");
    }
    if (preparedMenuGameLoop != null) {
      return;
    }
    GameLoop loop = new GameLoop();
    loop.setup(false);
    preparedMenuGameLoop = loop;
  }

  /**
   * Get the {@link Stage} that can be used to draw HUD elements.
   *
   * @return The configured stage, can be empty.
   */
  public static Optional<Stage> stage() {
    return Optional.ofNullable(stage);
  }

  private static void updateStage(final Stage stage) {
    stage.act(Gdx.graphics.getDeltaTime());
    stage.draw();
  }

  @Override
  public void show() {
    if (stage != null) {
      Gdx.input.setInputProcessor(stage);
      InputManager.init();
    }
  }

  private static void setupStage() {
    int width = currentWindowWidth();
    int height = currentWindowHeight();
    stage = new Stage(new ScalingViewport(Scaling.stretch, width, height), new SpriteBatch());
    Gdx.input.setInputProcessor(stage);
  }

  private static int currentWindowWidth() {
    int width = Game.windowWidth();
    return width > 0 ? width : PreRunConfiguration.windowWidth();
  }

  private static int currentWindowHeight() {
    int height = Game.windowHeight();
    return height > 0 ? height : PreRunConfiguration.windowHeight();
  }

  /**
   * Get the current tick of the game.
   *
   * <p>The tick is incremented every frame, starting from 0 at the beginning of the game.
   *
   * @return the current tick
   */
  public static int currentTick() {
    return ECSManagement.currentTick();
  }

  /**
   * Main game loop.
   *
   * <p>Triggers the execution of the systems and the event callbacks.
   *
   * <p>Will trigger {@link #frame} and {@link PreRunConfiguration#userOnFrame()}.
   *
   * <p>On the first frame, {@link #setup()} and {@link PreRunConfiguration#userOnSetup()} are
   * triggered.
   *
   * @param delta The time since the last loop.
   */
  @Override
  public void render(float delta) {
    if (doSetup) {
      setup();
      if (showStandaloneCharacterSelection) {
        showStandaloneCharacterSelection = false;
        preparedStandaloneGameLoop = this;
        application.setScreen(new StandaloneCharacterSelectionScreen());
        return;
      }
    }
    ECSManagement.system(
        DrawSystem.class,
        drawSystem -> DrawSystem.batch().setProjectionMatrix(CameraSystem.camera().combined));
    // Drain any inbound network messages on the game thread before running systems
    NetworkTelemetry.recordFrameDelta(delta);
    long networkDispatchStartNanos = java.lang.System.nanoTime();
    try {
      Game.network().pollAndDispatch();
    } catch (Exception e) {
      LOGGER.warn("Error while polling network messages: {}", e.getMessage(), e);
    } finally {
      NetworkTelemetry.recordNetworkDispatchBatch(
          java.lang.System.nanoTime() - networkDispatchStartNanos);
    }
    tryCompleteInitialWorldHandshake();
    PlayClockRuntime.updateLocalPause();
    frame(delta);
    PlayClockRuntime.tick();
    clearScreen();

    // Execute ECS tick using shared runner. In MP client mode, run render/input/camera only.
    ECSManagement.executeOneTick(
        Game.isMultiplayerClient()
            ? System.AuthoritativeSide.CLIENT
            : System.AuthoritativeSide.BOTH);

    InputManager.update();
    CameraSystem.camera().update();
    // stage logic
    stage().ifPresent(GameLoop::updateStage);
  }

  /**
   * Set up the client side of the game.
   *
   * <p>This method should be called only if in single player mode or multiplayer client mode.
   *
   * <p>Will execute {@link LevelSystem#execute()} once to load the first level before the actual
   * game loop starts. This ensures the first level is set at the start of the game loop, even if
   * the {@link LevelSystem} is not executed as the first system in the game loop.
   *
   * <p>It will:
   *
   * <ul>
   *   <li>Create all client relevant systems.
   *   <li>Set up the message handlers for network messages. (If multiplayer is enabled)
   *   <li>Set up connection listeners to reset input sequence on disconnect. (If multiplayer is
   *       enabled)
   *   <li>Set up the stage for HUD rendering.
   * </ul>
   *
   * <p>Will perform some setup.
   */
  private void setupClient() {
    LOGGER.info("Setting up client...");
    doSetup = false;
    createSystems();

    if (PreRunConfiguration.multiplayerEnabled()) {
      DungeonLoader.afterAllLevels(() -> {}); // server controls this
      setupMessageHandlers();
      Game.network()
          .addConnectionListener(
              new ConnectionListener() {
                @Override
                public void onConnected() {
                  resetInitialWorldHandshake();
                }

                @Override
                public void onInitialWorldReady() {
                  PlayClockRuntime.resetClient();
                }

                @Override
                public void onDisconnected(String reason) {
                  PlayClockRuntime.resetClient();
                  boolean wasInGameplay = initialWorldClientReady;
                  resetInitialWorldHandshake();
                  InputMessage.resetSequence();
                  if (Game.isMultiplayerClient() && wasInGameplay) {
                    Game.exit(multiplayerDisconnectReason(reason));
                  }
                }
              });
    }
    setupStage();
  }

  /**
   * Called once at the beginning of the game.
   *
   * <p>It will:
   *
   * <ul>
   *   <li>Set up the client if not in server mode.
   *   <li>Execute the user-defined setup callback.
   *   <li>Execute the LevelSystem to load the initial level.
   *   <li>Start the network handler.
   * </ul>
   *
   * @see PreRunConfiguration#userOnSetup()
   */
  private void setup() {
    setup(true);
  }

  private void setup(boolean startNetwork) {
    LOGGER.info("Setting up game...");
    doSetup = false;
    // Only multiplayer servers skip client setup and run headless.
    if (!PreRunConfiguration.multiplayerEnabled() || Game.isMultiplayerClient()) {
      setupClient();
    } else {
      Gdx.files = new HeadlessFiles();
    }

    ECSManagement.system(LevelSystem.class, ls -> ls.onLevelLoad(onLevelLoad));
    if (Game.isSingleplayer() && !standaloneSelectionSkipped && initialScreenSupplier == null) {
      showStandaloneCharacterSelection = true;
    }
    PreRunConfiguration.userOnSetup().execute();
    if (startNetwork && !showStandaloneCharacterSelection) {
      // Clients without a configured address wait for the connection dialog to start networking.
      if (!Game.isMultiplayerClient()) {
        Game.network().start();
      } else if (PreRunConfiguration.hasNetworkServerAddress()) {
        Game.initializeNetwork();
        Game.network().start();
      } else {
        DialogFactory.showClientConnectionDialog();
      }
    }

    if (!Game.isHeadless()) InputManager.init();

    // Multiplayer clients receive level state from the server instead of loading it locally.
    if (!Game.isMultiplayerClient()) {
      if (!DungeonLoader.levelOrder().isEmpty()) {
        if (Game.currentLevel().isEmpty()) DungeonLoader.loadLevel(0); // load the first level
      } else {
        LOGGER.warn("No levels found to load!");
      }
      if (PreRunConfiguration.isNetworkServer()) {
        Game.network().completeServerBootstrap();
      }
    }

    if (Game.isSingleplayer()
        && !showStandaloneCharacterSelection
        && Game.currentLevel().isPresent()) {
      Game.player()
          .ifPresent(
              player -> {
                TrackingRuntime.startSingleplayerSession(player.id());
                Game.playClock().participantJoined((short) 0, player.id());
              });
    }
  }

  private void setupMessageHandlers() {
    GameLoopMessageHandlers.register(
        Game.network().messageDispatcher(),
        () -> {
          initialWorldCompleteReceived = true;
          tryCompleteInitialWorldHandshake();
        },
        GameLoop::placeOnLevelStart);
  }

  private void resetInitialWorldHandshake() {
    initialWorldCompleteReceived = false;
    initialWorldReadySent = false;
    initialWorldClientReady = false;
  }

  private String multiplayerDisconnectReason(String reason) {
    if (reason == null || reason.isBlank()) {
      return trans.text(T_DISCONNECTED_FROM_SERVER);
    }
    return trans.text(T_DISCONNECTED_FROM_SERVER_REASON, reason);
  }

  private void tryCompleteInitialWorldHandshake() {
    if (!Game.isMultiplayerClient()
        || initialWorldClientReady
        || !initialWorldCompleteReceived
        || Game.player().isEmpty()) {
      return;
    }

    if (initialWorldReadySent) {
      return;
    }
    initialWorldReadySent = true;
    Game.network()
        .send(
            (short) 0,
            new InitialWorldReady(
                TrackingRuntime.clientRoomPlayedBefore(), TrackingRuntime.localTrackingConsent()),
            true)
        .whenComplete(
            (success, error) -> {
              if (error == null && Boolean.TRUE.equals(success)) {
                TrackingRuntime.markClientRoomPlayed();
                initialWorldClientReady = true;
                Game.network().markInitialWorldReady();
                return;
              }
              initialWorldReadySent = false;
            });
  }

  /**
   * Called at the beginning of each frame, before the entities are updated and the systems are
   * executed.
   *
   * <p>This is the place to add basic logic that isn't part of any system.
   *
   * @param delta The time since the last loop.
   */
  private void frame(float delta) {
    fullscreenKey();
    if (displayModeTransitionFrames > 0) {
      synchronizeWindowSize();
      displayModeTransitionFrames--;
    }
    PreRunConfiguration.userOnFrame().execute();
  }

  private void fullscreenKey() {
    if (InputManager.isKeyJustPressed(
        engine.configuration.KeyboardConfig.TOGGLE_FULLSCREEN.value())) {
      boolean modeChanged;
      if (!Gdx.graphics.isFullscreen()) {
        modeChanged = Gdx.graphics.setFullscreenMode(Gdx.graphics.getDisplayMode());
      } else {
        modeChanged =
            Gdx.graphics.setWindowedMode(
                PreRunConfiguration.windowWidth(), PreRunConfiguration.windowHeight());
      }
      if (modeChanged) {
        displayModeTransitionFrames = 8;
        synchronizeWindowSize();
        Gdx.graphics.requestRendering();
      }
    }
  }

  /**
   * Set the position of the given entity to the position of the level-start.
   *
   * <p>A {@link PositionComponent} is needed.
   *
   * @param entity entity to set on the start of the level, normally this is the player.
   */
  private static void placeOnLevelStart(final Entity entity) {
    entity
        .fetch(PositionComponent.class)
        .ifPresent(
            pc -> {
              Game.startTile()
                  .ifPresentOrElse(
                      tile -> EntityUtils.setPosition(entity, tile.position().toCenteredPoint()),
                      () -> LOGGER.warn("No start tile found for the current level"));
              pc.viewDirection(Direction.DOWN); // look down by default
            });

    // reset animations
    entity.fetch(DrawComponent.class).ifPresent(DrawComponent::resetState);
  }

  /**
   * Clear the screen. Removes all.
   *
   * <p>Needs to be called before redraw something.
   */
  private void clearScreen() {
    Gdx.gl.glViewport(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
    Gdx.gl.glClearColor(0, 0, 0, 1);
    Gdx.gl.glClear(GL_COLOR_BUFFER_BIT);
  }

  @Override
  public void resize(int width, int height) {
    super.resize(width, height);
    if (width <= 0 || height <= 0) return;
    resizeStageAndListeners(width, height);
  }

  private static void synchronizeWindowSize() {
    int width = Game.windowWidth();
    int height = Game.windowHeight();
    if (width <= 0 || height <= 0) return;
    resizeStageAndListeners(width, height);
    DrawSystem.getInstance().useCurrentWindowSizeImmediately();
  }

  private static void resizeStageAndListeners(int width, int height) {
    stage()
        .ifPresent(
            x -> {
              x.getViewport().setWorldSize(width, height);
              x.getViewport().update(width, height, true);
            });
    resizables.forEach(r -> r.onResize(width, height));
  }

  /**
   * Register an {@link IResizable} to be notified when the window is resized.
   *
   * @param resizable the resizable to register
   */
  public static void registerResizable(IResizable resizable) {
    resizables.add(resizable);
  }

  /**
   * Unregister an {@link IResizable} to stop being notified when the window is resized.
   *
   * @param resizable the resizable to unregister
   * @return true if the resizable was registered and removed, false otherwise
   */
  public static boolean removeResizable(IResizable resizable) {
    return resizables.remove(resizable);
  }

  /**
   * Sets the configured game window title.
   *
   * <p>If a window already exists, the title is updated immediately. Otherwise, the configured
   * title is applied when the window is initialized.
   *
   * @param newTitle the new window title
   */
  public static void windowTitle(final String newTitle) {
    windowTitle = newTitle;
    if (Gdx.graphics != null) {
      Gdx.graphics.setTitle(newTitle);
    }
  }

  /**
   * Returns the configured game window title.
   *
   * @return the configured window title
   */
  public static String windowTitle() {
    return windowTitle;
  }

  /**
   * Get the sound player used by the game.
   *
   * @return The sound player.
   */
  public static ISoundPlayer soundPlayer() {
    return soundPlayer;
  }

  /** Create the systems. */
  private void createSystems() {
    ECSManagement.add(new PositionSystem());
    ECSManagement.add(new CameraSystem());
    ECSManagement.add(new NetworkPositionSmoothingSystem());
    ECSManagement.add(new VelocitySystem());
    ECSManagement.add(new FrictionSystem());
    ECSManagement.add(new MoveSystem());
    ECSManagement.add(new InputSystem());
    ECSManagement.add(new DebugDrawSystem());
    ECSManagement.add(new AttributeBarSystem());
    ECSManagement.add(new QuestLogHudSystem());
    ECSManagement.add(new PauseMenuHudSystem());
    ECSManagement.add(new JoystickSystem());
    ECSManagement.add(new MovementInputSystem());
  }
}
