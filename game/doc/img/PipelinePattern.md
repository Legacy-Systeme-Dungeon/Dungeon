```mermaid
classDiagram
    System <|.. DrawSystem
    DrawSystem *-- RenderPipeline
    RenderPipeline *-- RenderContext
    RenderPipeline *-- RenderPass
    RenderPass <|-- EntityRenderPass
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
    note for DrawSystem "Geht bestimmt auch schöner.
    ProcessShader temporär da lassen"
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
    class EntityRenderPass {
        +render (RenderContext context) void
    }
    class RenderContext {
        <<record>>
        +FBO_POOL: FrameBufferPool
        +sortedEntities: TreeMap &lt;Integer, List&lt;Entity>>
        + fboProjectionMatrix: Matrix4
        + fboRegion: TexuteRegion
        + emissiveSprite: Sprite
        + entityFboCache: Map&lt;Entity, FrameBuffer>
        + outlined: Map&lt;DSData, FrameBuffer>
        + levelShaders: ShaderList
        + atmosphereRenderer: AtmosphereRenderer
        + fboA: FrameBuffer
        + fboB: FrameBuffer
        + levelBuffer: FrameBuffer
        + depthFbos: Tree&lt;Integer, FrameBuffer>
        + drawn: List&lt;DSData>
    }
```
