package engine.game.gameloop;

import engine.Entity;
import engine.Game;
import engine.components.PlayerComponent;
import engine.components.PositionComponent;
import engine.components.SoundComponent;
import engine.game.PreRunConfiguration;
import engine.level.loader.LevelParser;
import engine.network.MessageDispatcher;
import engine.network.NetworkTelemetry;
import engine.network.client.ClientNetwork;
import engine.network.codec.ShaderComponentCodec;
import engine.network.config.DefaultEntitySpawnStrategy;
import engine.network.delta.SnapshotDeltaCompressor;
import engine.network.messages.s2c.DebugPong;
import engine.network.messages.s2c.DebugTelemetrySnapshot;
import engine.network.messages.s2c.DeltaSnapshotMessage;
import engine.network.messages.s2c.DialogCloseMessage;
import engine.network.messages.s2c.DialogFeedbackMessage;
import engine.network.messages.s2c.DialogShowMessage;
import engine.network.messages.s2c.EntityDelta;
import engine.network.messages.s2c.EntityDespawnEvent;
import engine.network.messages.s2c.EntitySpawnBatch;
import engine.network.messages.s2c.EntitySpawnEvent;
import engine.network.messages.s2c.EntityState;
import engine.network.messages.s2c.GameOverEvent;
import engine.network.messages.s2c.InitialWorldComplete;
import engine.network.messages.s2c.LevelChangeEvent;
import engine.network.messages.s2c.LevelState;
import engine.network.messages.s2c.PlayClockMessage;
import engine.network.messages.s2c.PrefabChangeMessage;
import engine.network.messages.s2c.QuestLogStateMessage;
import engine.network.messages.s2c.ShaderTargetStateMessage;
import engine.network.messages.s2c.SnapshotMessage;
import engine.network.messages.s2c.SoundPlayMessage;
import engine.network.messages.s2c.SoundStopMessage;
import engine.network.server.ClientState;
import engine.network.server.Session;
import engine.utils.components.draw.DrawComponentFactory;
import engine.utils.logging.DungeonLogger;
import feature.components.UIComponent;
import feature.entities.CharacterClass;
import feature.entities.HeroBuilder;
import feature.hud.UIUtils;
import feature.hud.dialogs.DialogFactory;
import feature.hud.dialogs.DialogFeedbackRouter;
import feature.interaction.InteractionComponent;
import feature.interaction.keypad.TextKeypadSync;
import feature.prefabs.PrefabRuntime;
import feature.puzzle.PuzzleNetworkSync;
import feature.questlog.QuestLogUtil;
import feature.shader.ShaderSyncSystem;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

/** Registers client network message handlers used by the game loop. */
public final class GameLoopMessageHandlers {
  private static final DungeonLogger LOGGER =
      DungeonLogger.getLogger(GameLoopMessageHandlers.class);

  /** Prevents instantiation of this utility class. */
  private GameLoopMessageHandlers() {}

  /**
   * Registers handlers for messages received by the game-loop client.
   *
   * @param dispatcher dispatcher that receives the message-handler registrations
   * @param initialWorldCompleteHandler callback invoked when the initial world transfer completes
   * @param placeOnLevelStart callback used to position a player after a level change
   */
  public static void register(
      MessageDispatcher dispatcher,
      Runnable initialWorldCompleteHandler,
      Consumer<Entity> placeOnLevelStart) {
    dispatcher.registerHandler(
        PlayClockMessage.class,
        (ctx, message) -> Game.playClock().synchronize(message.activeMs(), message.running()));

    dispatcher.registerHandler(
        EntitySpawnEvent.class,
        (ctx, event) -> {
          LOGGER.info("Received EntitySpawnEvent event: " + event.entityId());

          // check if the entity already exists
          if (Game.levelEntities().anyMatch(e -> e.id() == event.entityId())) {
            LOGGER.warn(
                "Received spawn event for already existing entity with ID: " + event.entityId());
            return;
          }

          // is hero?
          if (event.playerComponent() != null) {
            PlayerComponent pc = event.playerComponent();
            boolean alreadyGotAHero = Game.player().isPresent();
            boolean isLocal = Objects.equals(pc.playerName(), PreRunConfiguration.username());

            if (alreadyGotAHero) {
              LOGGER.info("Already got a hero, checking if local player...");
              if (isLocal) {
                LOGGER.warn(
                    "Received spawn event for local player, but we already have a local player! ID: {} ",
                    event.entityId());
                return;
              }
            }

            Entity hero =
                HeroBuilder.builder()
                    .id(event.entityId())
                    .characterClass(CharacterClass.fromByteId(event.characterClassId()))
                    .isLocalPlayer(isLocal)
                    .username(pc.playerName())
                    .build();
            if (event.positionComponent() != null) {
              hero.fetch(PositionComponent.class)
                  .ifPresent(
                      position -> {
                        position.position(event.positionComponent().position());
                        position.viewDirection(event.positionComponent().viewDirection());
                      });
            }
            if (event.shaderComponent() != null) {
              hero.add(ShaderComponentCodec.fromState(event.shaderComponent()));
            }
            Game.add(hero);
            trackNetworkEntity(ctx, event.entityId());
            return;
          }

          Entity newEntity = new Entity(event.entityId());
          if (event.positionComponent() != null) {
            newEntity.add(event.positionComponent());
          }
          PuzzleNetworkSync.ensureTextures(event.metadata());
          if ("true"
              .equals(event.metadata().get(DefaultEntitySpawnStrategy.METADATA_INTERACTABLE))) {
            newEntity.add(new InteractionComponent());
          }
          TextKeypadSync.apply(newEntity, event.metadata());
          if (event.drawInfo() != null) {
            newEntity.add(DrawComponentFactory.fromDrawInfo(event.drawInfo()));
          }
          if (event.shaderComponent() != null) {
            newEntity.add(ShaderComponentCodec.fromState(event.shaderComponent()));
          }
          Game.add(newEntity);
          trackNetworkEntity(ctx, event.entityId());
        });

    dispatcher.registerHandler(
        EntitySpawnBatch.class,
        (ctx, batch) -> batch.entities().forEach(event -> dispatcher.dispatch(ctx, event)));

    dispatcher.registerHandler(
        InitialWorldComplete.class, (ctx, event) -> initialWorldCompleteHandler.run());

    dispatcher.registerHandler(
        EntityDespawnEvent.class,
        (ctx, event) -> {
          LOGGER.info(
              "Received EntityDespawnEvent event: "
                  + event.entityId()
                  + ", reason: "
                  + event.reason());
          untrackNetworkEntity(ctx, event.entityId());
          Entity entity =
              Game.levelEntities().filter(e -> e.id() == event.entityId()).findFirst().orElse(null);
          if (entity == null) {
            LOGGER.warn("Received despawn event for unknown entity with ID: " + event.entityId());
            return;
          }
          Game.remove(entity);
        });

    dispatcher.registerHandler(
        LevelChangeEvent.class,
        (ctx, event) -> {
          LOGGER.info("Received LevelChangeEvent event: {}", event.levelName());
          if (ctx != null) {
            ctx.clientState()
                .ifPresent(
                    state -> {
                      state.clearSnapshotBaseline();
                      state.clearNetworkEntities();
                    });
          }
          try {
            Game.currentLevel(LevelParser.parseLevel(event.levelData(), event.levelName()));
            Game.player().ifPresent(placeOnLevelStart);
          } catch (Exception e) {
            LOGGER.error("Failed to handle LevelChangeEvent: {}", e.getMessage(), e);
          }
        });
    dispatcher.registerHandler(
        GameOverEvent.class,
        (ctx, event) -> {
          LOGGER.info("Received GameOverEvent event (reason: {})", event.reason());
          ClientNetwork.invalidateLastSessionFile();
          Game.exit(event.reason());
        });
    dispatcher.registerHandler(
        DebugTelemetrySnapshot.class,
        (ctx, event) -> {
          NetworkTelemetry.recordServerSnapshot(event);
        });
    dispatcher.registerHandler(
        DebugPong.class,
        (ctx, event) -> {
          NetworkTelemetry.recordDebugPong(event);
        });
    dispatcher.registerHandler(
        SnapshotMessage.class,
        (ctx, event) -> {
          long staleCheckNanos = 0L;
          long fullApplyNanos = 0L;
          long reconcileNanos = 0L;
          long ackNanos = 0L;
          try {
            long applyStartNanos = java.lang.System.nanoTime();
            Optional<ClientState> clientState = clientState(ctx);
            if (clientState.isPresent()) {
              ClientState state = clientState.orElseThrow();
              long staleCheckStartNanos = java.lang.System.nanoTime();
              if (event.serverTick() <= state.latestAppliedSnapshotTick()) {
                staleCheckNanos = java.lang.System.nanoTime() - staleCheckStartNanos;
                NetworkTelemetry.recordHandlerStaleSnapshot(false, event.serverTick());
                NetworkTelemetry.recordSnapshotHandlerTiming(
                    false, event.serverTick(), staleCheckNanos, 0L, 0L, 0L, 0L, true);
                LOGGER.debug("Skipped stale full snapshot at tick {}.", event.serverTick());
                return;
              }
              staleCheckNanos = java.lang.System.nanoTime() - staleCheckStartNanos;
            }
            long fullApplyStartNanos = java.lang.System.nanoTime();
            Game.network().snapshotTranslator().applySnapshot(event, dispatcher);
            fullApplyNanos = java.lang.System.nanoTime() - fullApplyStartNanos;
            if (clientState.isPresent()) {
              ClientState state = clientState.orElseThrow();
              long reconcileStartNanos = java.lang.System.nanoTime();
              state.rememberAppliedSnapshot(event);
              reconcileNetworkEntities(state, event);
              long reconcileEndNanos = java.lang.System.nanoTime();
              long ackStartNanos = java.lang.System.nanoTime();
              Game.network().acknowledgeSnapshot(event.serverTick(), true);
              reconcileNanos = reconcileEndNanos - reconcileStartNanos;
              ackNanos = java.lang.System.nanoTime() - ackStartNanos;
            }
            NetworkTelemetry.recordSnapshotApplied(
                false,
                event.serverTick(),
                event.entities().size(),
                0,
                java.lang.System.nanoTime() - applyStartNanos);
            NetworkTelemetry.recordSnapshotHandlerTiming(
                false,
                event.serverTick(),
                staleCheckNanos,
                fullApplyNanos,
                0L,
                reconcileNanos,
                ackNanos,
                false);
          } catch (Exception e) {
            LOGGER.warn("Error while applying snapshot message: {}", e.getMessage(), e);
          }
        });
    dispatcher.registerHandler(
        DeltaSnapshotMessage.class,
        (ctx, event) -> {
          long staleCheckNanos = 0L;
          long deltaMaterializeNanos = 0L;
          long fullApplyNanos = 0L;
          long reconcileNanos = 0L;
          long ackNanos = 0L;
          try {
            long applyStartNanos = java.lang.System.nanoTime();
            Optional<ClientState> clientState = clientState(ctx);
            if (clientState.isEmpty()) {
              LOGGER.debug("Ignoring delta snapshot without client state.");
              return;
            }
            ClientState state = clientState.orElseThrow();
            long staleCheckStartNanos = java.lang.System.nanoTime();
            if (event.serverTick() <= state.latestAppliedSnapshotTick()) {
              staleCheckNanos = java.lang.System.nanoTime() - staleCheckStartNanos;
              NetworkTelemetry.recordHandlerStaleSnapshot(true, event.serverTick());
              NetworkTelemetry.recordSnapshotHandlerTiming(
                  true, event.serverTick(), staleCheckNanos, 0L, 0L, 0L, 0L, true);
              LOGGER.debug("Ignoring stale delta snapshot at tick {}.", event.serverTick());
              return;
            }

            Optional<SnapshotMessage> baseline = state.appliedSnapshot(event.baseTick());
            if (baseline.isEmpty()) {
              staleCheckNanos = java.lang.System.nanoTime() - staleCheckStartNanos;
              NetworkTelemetry.recordMissingLocalDeltaBaseline(
                  event.baseTick(), event.serverTick());
              Game.network().requestSnapshotResync(event.baseTick(), event.serverTick());
              NetworkTelemetry.recordSnapshotHandlerTiming(
                  true, event.serverTick(), staleCheckNanos, 0L, 0L, 0L, 0L, true);
              LOGGER.debug(
                  "Ignoring delta snapshot for base tick {}; no matching local baseline.",
                  event.baseTick());
              return;
            }
            staleCheckNanos = java.lang.System.nanoTime() - staleCheckStartNanos;

            long materializeStartNanos = java.lang.System.nanoTime();
            SnapshotMessage materializedSnapshot =
                SnapshotDeltaCompressor.materializeSnapshot(baseline.orElseThrow(), event);
            SnapshotMessage changedSnapshot = changedSnapshotForDelta(event, materializedSnapshot);
            deltaMaterializeNanos = java.lang.System.nanoTime() - materializeStartNanos;
            long removalReconcileStartNanos = java.lang.System.nanoTime();
            event
                .removedEntityIds()
                .forEach(
                    entityId -> {
                      Game.findEntityById(entityId).ifPresent(Game::remove);
                      state.untrackNetworkEntity(entityId);
                    });
            reconcileNanos += java.lang.System.nanoTime() - removalReconcileStartNanos;
            long fullApplyStartNanos = java.lang.System.nanoTime();
            Game.network().snapshotTranslator().applySnapshot(changedSnapshot, dispatcher);
            fullApplyNanos = java.lang.System.nanoTime() - fullApplyStartNanos;
            long reconcileStartNanos = java.lang.System.nanoTime();
            state.rememberAppliedSnapshot(materializedSnapshot, List.of(event.baseTick()));
            reconcileNetworkEntities(state, materializedSnapshot);
            reconcileNanos += java.lang.System.nanoTime() - reconcileStartNanos;
            long ackStartNanos = java.lang.System.nanoTime();
            Game.network().acknowledgeSnapshot(event.serverTick());
            ackNanos = java.lang.System.nanoTime() - ackStartNanos;
            NetworkTelemetry.recordSnapshotApplied(
                true,
                event.serverTick(),
                changedSnapshot.entities().size(),
                event.removedEntityIds().size(),
                java.lang.System.nanoTime() - applyStartNanos);
            NetworkTelemetry.recordSnapshotHandlerTiming(
                true,
                event.serverTick(),
                staleCheckNanos,
                fullApplyNanos,
                deltaMaterializeNanos,
                reconcileNanos,
                ackNanos,
                false);
          } catch (Exception e) {
            LOGGER.warn("Error while applying delta snapshot message: {}", e.getMessage(), e);
          }
        });

    dispatcher.registerHandler(
        PrefabChangeMessage.class,
        (ctx, msg) -> {
          try {
            PrefabRuntime.apply(msg);
          } catch (RuntimeException e) {
            LOGGER.error(
                "Failed to apply {} of prefab '{}': {}",
                msg.action(),
                msg.name(),
                e.getMessage(),
                e);
          }
        });

    dispatcher.registerHandler(
        ShaderTargetStateMessage.class,
        (ctx, msg) ->
            Game.system(ShaderSyncSystem.class, shaderSync -> shaderSync.applyTargetState(msg)));

    dispatcher.registerHandler(
        QuestLogStateMessage.class, (ctx, msg) -> QuestLogUtil.applyClientState(msg));

    dispatcher.registerHandler(
        SoundPlayMessage.class,
        (ctx, msg) -> {
          LOGGER.debug(
              "Received SoundPlayMessage: {} (instance={})",
              msg.soundSpec().soundName(),
              msg.soundSpec().instanceId());

          Optional<Entity> entity = Game.findEntityById(msg.entityId());
          if (entity.isEmpty() && msg.soundSpec().maxDistance() > 0f) {
            LOGGER.warn(
                "Entity {} not found for positional sound {}",
                msg.entityId(),
                msg.soundSpec().soundName());
            return;
          }

          Entity targetEntity = entity.orElseGet(() -> Game.audio().ensureSoundHub());
          SoundComponent sc =
              targetEntity
                  .fetch(SoundComponent.class)
                  .orElseGet(
                      () -> {
                        SoundComponent newSc = new SoundComponent();
                        targetEntity.add(newSc);
                        return newSc;
                      });
          sc.add(msg.soundSpec());
        });

    dispatcher.registerHandler(
        SoundStopMessage.class,
        (ctx, msg) -> {
          LOGGER.debug("Received SoundStopMessage: {}", msg.soundInstanceId());
          Game.audio().stopInstance(msg.soundInstanceId());
        });

    dispatcher.registerHandler(
        DialogShowMessage.class,
        (ctx, msg) -> {
          LOGGER.debug("Received DialogShowMessage for dialog: {}", msg.context().dialogId());

          // Synchronization describes an open dialog, not a request to restart its presentation.
          if (Game.levelEntities()
              .flatMap(entity -> entity.fetch(UIComponent.class).stream())
              .anyMatch(ui -> msg.context().dialogId().equals(ui.dialogContext().dialogId()))) {
            return;
          }
          DialogFactory.show(msg.context(), false, msg.canBeClosed());
        });

    dispatcher.registerHandler(
        DialogCloseMessage.class,
        (ctx, msg) -> {
          LOGGER.debug("Received DialogCloseMessage for dialog: {}", msg.dialogId());
          // Find and remove the UiComponent with the given dialogId
          Game.levelEntities()
              .filter(
                  e ->
                      e.fetch(UIComponent.class)
                          .map(
                              comp ->
                                  comp.dialogContext() != null
                                      && msg.dialogId().equals(comp.dialogContext().dialogId()))
                          .orElse(false))
              .findFirst()
              .flatMap(e -> e.fetch(UIComponent.class))
              .ifPresent(component -> UIUtils.closeDialog(component, true));
        });

    dispatcher.registerHandler(
        DialogFeedbackMessage.class,
        (ctx, msg) -> {
          LOGGER.debug("Received dialog feedback for dialog: {}", msg.dialogId());
          DialogFeedbackRouter.deliver(msg);
        });
  }

  /**
   * Returns the client state attached to a session, if the session has one.
   *
   * @param ctx session that received the message, or {@code null}
   * @return the session's client state, or an empty optional when none is available
   */
  private static Optional<ClientState> clientState(Session ctx) {
    return ctx == null ? Optional.empty() : ctx.clientState();
  }

  /**
   * Adds an entity ID to the client state's set of network-synchronized entities.
   *
   * @param ctx session whose client state should track the entity
   * @param entityId ID of the network-synchronized entity
   */
  private static void trackNetworkEntity(Session ctx, int entityId) {
    clientState(ctx).ifPresent(state -> state.trackNetworkEntity(entityId));
  }

  /**
   * Removes an entity ID from the client state's set of network-synchronized entities.
   *
   * @param ctx session whose client state should stop tracking the entity
   * @param entityId ID of the network-synchronized entity
   */
  private static void untrackNetworkEntity(Session ctx, int entityId) {
    clientState(ctx).ifPresent(state -> state.untrackNetworkEntity(entityId));
  }

  /**
   * Removes network-synchronized entities that are absent from an authoritative snapshot.
   *
   * <p>Only entities tracked by the client state are considered; local entities are left untouched.
   * Removed entities are also removed from the client's tracked entity IDs.
   *
   * @param state client state containing the tracked network entity IDs
   * @param snapshot authoritative snapshot whose entity IDs define the current network entities
   */
  public static void reconcileNetworkEntities(ClientState state, SnapshotMessage snapshot) {
    Set<Integer> snapshotEntityIds = new HashSet<>();
    snapshot.entities().forEach(entityState -> snapshotEntityIds.add(entityState.entityId()));
    for (Integer entityId : state.networkSyncedEntityIds()) {
      if (snapshotEntityIds.contains(entityId)) continue;
      Game.findEntityById(entityId).ifPresent(Game::remove);
      state.untrackNetworkEntity(entityId);
    }
  }

  /**
   * Creates a snapshot containing only the entities changed by a delta, using materialized state.
   *
   * <p>The level state is taken from the delta's materialized snapshot so it includes the complete
   * resulting level state.
   *
   * @param delta delta snapshot identifying the changed entities
   * @param materializedSnapshot complete snapshot after applying the delta to its baseline
   * @return a snapshot containing changed entities and the resulting level state
   */
  public static SnapshotMessage changedSnapshotForDelta(
      DeltaSnapshotMessage delta, SnapshotMessage materializedSnapshot) {
    Set<Integer> changedEntityIds = new HashSet<>();
    delta.entityDeltas().stream().map(EntityDelta::entityId).forEach(changedEntityIds::add);
    List<EntityState> changedEntities =
        materializedSnapshot.entities().stream()
            .filter(entityState -> changedEntityIds.contains(entityState.entityId()))
            .toList();
    LevelState changedLevelState =
        delta.levelStateDeltaOptional().orElseGet(() -> new LevelState(Set.of()));
    return new SnapshotMessage(delta.serverTick(), changedEntities, changedLevelState);
  }
}
