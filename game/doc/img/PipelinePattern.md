```mermaid
classDiagram
    System <|.. DrawSystem
    DrawSystem *-- RenderPipeline
    RenderPipeline "1" *-- RenderContext
    RenderPipeline "n" *-- RenderPass

    RenderPass <|-- EntityRenderPass
    RenderPass <|-- HiddenAreasRenderPass
    %% for simplicity so the additional RPs are vertical
    HiddenAreasRenderPass -- LevelRenderPass
    EntityRenderPass -- EntityDepthGroupRenderPass
    LevelRenderPass -- LayerCompositonPass
    EntityDepthGroupRenderPass -- EmissivePass

    DrawHandler <.. RenderPass : used by render passes
    RenderContext o-- AtmosphereRenderer

    class System {
        <<interface>>
    }
    class DrawSystem{
        +execute()
        +render()
        +changeEntityDepth(Entity entity, int depth)
        +processShaders(TextureRegion region, ShaderList shaders) FrameBuffer
        +secondsElapsed() float$
        +shadersActiveLastFrame() int$
        +atmosphere() AtmosphereRenderer
    }
    namespace RenderingPipeline {
        class RenderPipeline{
            -renderPassList RenderPass[]
            -context RenderContext
            +execute() void
            +context(RenderContext context) void
        }
        class RenderPass{
            <<abstract>>
            ~processShaders(TextureRegion region, ShaderList shaders, PostionComponent pc) FrameBuffer
            ~drawToIntermediateFbo(Runnable renderAction, ShaderList shaders, int width, int height) FrameBuffer
            ~setTextureFiltering(Texture t) void
            ~drawFboToBatch(FrameBuffer fbo, int width, int height) void
            ~applyShadersAndCompose(FrameBuffer fboA, FrameBuffer fboB, ShaderList shaders, int width, int height) FrameBuffer
            +render (RenderContext r) void
        }
        class RenderContext {
            <<record>>
            +FBO_POOL: FrameBufferPool
            +sortedEntities: TreeMap &lt;Integer, List&lt;Entity>>
            +fboProjectionMatrix: Matrix4
            +fboRegion: TexuteRegion
            +emissiveSprite: Sprite
            +entityFboCache: Map&lt;Entity, FrameBuffer>
            +outlined: Map&lt;DSData, FrameBuffer>
            +levelShaders: ShaderList
            +atmosphereRenderer: AtmosphereRenderer
            +fboA: FrameBuffer
            +fboB: FrameBuffer
            +levelBuffer: FrameBuffer
            +depthFbos: Tree&lt;Integer, FrameBuffer>
            +drawn: List&lt;DSData>
        }
        class DrawHandler {
            +drawShaded(static void draw(RenderContext renderContext, final Point position, final Texture texture, final DrawConfig config)$ void
            +draw(RenderContext renderContext, final Point position, final Texture texture, final DrawConfig config)$ void
            +draw(RenderContext renderContext, final Point position, final Sprite sprite, final DrawConfig config)$ void
            +draw(RenderContext renderContext, final DSData dsd)$ void
            +makeConfig(DSData dsd, Vector2 size, Vector2 scale)$ DrawConfig
            +shouldDraw(DSData data)$ boolean
            +makeTransform(Point pos, DrawConfig cfg)$ Affine2
            +isGrounded(RenderContext renderContext, DrawComponent dc)$ boolean

        }
    }
    namespace RenderPasses {
        class EntityRenderPass {
            +render (RenderContext context) void
            -isGrounded(RenderContext renderContext, DrawComponent dc) boolean
            -processShaderPassesSingleEntity(final DSData dsd, RenderContext renderContext) void
            -drawOutlines(ShaderList shaders, boolean draw) void
        }
        class HiddenAreasRenderPass {
            +render(RenderContext context) void
            -hiddenAreas(RenderContext context) List&lt;Rectangle>
        }
        class HiddenAreasRenderPass {
            +render(RenderContext context) void
        }
        class LevelRenderPass {
            +render(RenderContext context) void
            -drawLevel(RenderContext context) void
        }
        class EntityDepthGroupRenderPass {
            +render(RenderContext context) void
            -drawFinal(RenderContext context, DSData dsd) void
            -hasOutline(Shaderlist shaders) boolean
        }
        class LayerCompositonPass {
            +render(RenderContext context) void
            todo()
        }
        class EmissivePass {
            +render(RenderContext context) void
            todo()
        }
    }
```
