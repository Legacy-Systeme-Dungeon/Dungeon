package engine.systems;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.zip.Deflater;

import org.junit.jupiter.api.Test;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Pixmap.Format;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;

/**
 * 
 * RenderSceneTest
 */
public class RenderSceneTest {

    private interface RenderPass {
    
        public boolean isCompiled();
        public void render(SpriteBatch spriteBatch, Texture texture, FrameBuffer frameBuffer);
        public void dispose();
    }

    private class ApplicationDriver extends ApplicationAdapter{
    
        private String path;
        private int width;
        private int height;
        private SpriteBatch spriteBatch;
        private FrameBuffer sceneFrameBuffer;
        private FrameBufferDriver sceneFrameBufferDriver;
        private FrameBuffer lightFrameBuffer;
        private FrameBufferDriver lightFrameBufferDriver;

        private RenderPass scenePass;
        private RenderPass lightPass;

        public ApplicationDriver(String pngPath, int width, int height){
            this.path = pngPath;
            this.width = width;
            this.height = height;
        }

        @Override
        public void create(){
            this.spriteBatch = new SpriteBatch();
            this.sceneFrameBuffer = new FrameBuffer(FrameBufferDriver.FORMAT, this.width, this.height, FrameBufferDriver.NODEPTH);
            this.lightFrameBuffer = new FrameBuffer(FrameBufferDriver.FORMAT, this.width, this.height, FrameBufferDriver.NODEPTH);
            this.scenePass = new SceneRenderPassCircle(this.width, this.height, 200, 200, 200);
            this.lightPass = new LightRenderPass();
        }

        @Override
	    public void render () {
            this.scenePass.render(this.spriteBatch, null, this.sceneFrameBuffer);
            this.lightPass.render(this.spriteBatch, this.sceneFrameBuffer.getColorBufferTexture(), this.lightFrameBuffer);
            Gdx.app.exit();
        }

        @Override
	    public void dispose () {
            this.sceneFrameBufferDriver = new FrameBufferDriver(this.path, "scene", this.sceneFrameBuffer);
            this.lightFrameBufferDriver = new FrameBufferDriver(this.path, "light", this.lightFrameBuffer);
            this.sceneFrameBuffer.dispose();
            this.lightFrameBuffer.dispose();
            this.spriteBatch.dispose();
	    }

        public FrameBufferDriver[] getFrameBufferDriver(){
            return new FrameBufferDriver[]{this.sceneFrameBufferDriver, this.lightFrameBufferDriver};
        }

        public void runApplicationWithDefaultConfiguration(){
            Lwjgl3ApplicationConfiguration confiuration = new Lwjgl3ApplicationConfiguration();
            confiuration.setTitle("Test");
            confiuration.setWindowedMode(this.width, this.height);
            new Lwjgl3Application(this, confiuration);
        }
    }

    private class SceneRenderPassCircle implements RenderPass{

        private Texture textureCircle;
        
        public SceneRenderPassCircle(int width, int height, int x ,int y, int r){//GDX != null
            if (x >= 0 && x < width && y >= 0 && y < height) {
                Pixmap pixmapCircle = new Pixmap(width, height, FrameBufferDriver.FORMAT);
                pixmapCircle.setColor(1, 1, 1, 1);
                pixmapCircle.fillCircle(x, y, r);
                this.textureCircle = new Texture(pixmapCircle);
                pixmapCircle.dispose();
            }
        }

        public boolean isCompiled(){
            return this.textureCircle != null;
        }

        public void render(SpriteBatch spriteBatch, Texture texture, FrameBuffer frameBuffer){
            frameBuffer.begin();
            spriteBatch.begin();
            spriteBatch.draw(this.textureCircle, 0, 0);
            spriteBatch.end();
            frameBuffer.end();
        }

        public void dispose(){
            this.textureCircle.dispose();
        }
    }
    
    private class FrameBufferDriver{

        private FileHandle fileHandle;
        private Pixmap pixMap;
        private int width;
        private int height;

        public static final Format FORMAT = Format.RGBA8888;
        public static final boolean NODEPTH = false;

        public FrameBufferDriver(String pngPath){
            this.fileHandle = new FileHandle(pngPath);
            this.pixMap = new Pixmap(this.fileHandle);
            this.width= this.pixMap.getWidth();
            this.height = this.pixMap.getHeight();
        }

        public FrameBufferDriver(String pngFolder, String pngName, FrameBuffer frameBuffer){
            this.fileHandle = new FileHandle(pngFolder + "/" + pngName + ".png");
            this.width = frameBuffer.getWidth();
            this.height = frameBuffer.getHeight();
            frameBuffer.begin();
            this.pixMap = Pixmap.createFromFrameBuffer(0, 0, this.width, this.height);
            frameBuffer.end();
            PixmapIO.writePNG(this.fileHandle, this.pixMap, Deflater.NO_COMPRESSION, true);
        }
        
        public void dispose() {
            this.pixMap.dispose();
        }

        @Override
        public boolean equals (Object driver){
            if(driver != null && driver.getClass() == this.getClass()){
                FrameBufferDriver frameBufferDriver = (FrameBufferDriver) driver;
                if((this.width == frameBufferDriver.width) && (this.height == frameBufferDriver.height) && (this.pixMap != null) && (frameBufferDriver.pixMap != null)){
                    for (int y = 0; y < this.height; y++) {
                        for (int x = 0; x < this.width; x++) {
                            if (this.pixMap.getPixel(x, y) != frameBufferDriver.pixMap.getPixel(x, y)) {
                                return false;
                            }
                        }
                    }
                    return true;
                }
                else{
                    return false;
                }
            }
            else{
                return false;
            }
        }
    }

    private class LightRenderPass implements RenderPass{
    
        private ShaderProgram shader;
        private float lightX;
        private float lightY;
        private float lightR;
        private Color lightColor;

        public LightRenderPass(){
            String vertexShader = "attribute vec4 a_position;\n" + //
                                "attribute vec4 a_color;\n" + //
                                "attribute vec2 a_texCoord0;\n" + //
                                "\n" + //
                                "uniform mat4 u_projTrans;\n" + //
                                "\n" + //
                                "varying vec4 v_color;\n" + //
                                "varying vec2 v_texCoords;\n" + //
                                "\n" + //
                                "void main() {\n" + //
                                "    v_color = a_color;\n" + //
                                "    v_texCoords = a_texCoord0;\n" + //
                                "    gl_Position = u_projTrans * a_position;\n" + //
                                "}";
            String fragmentShader = "#ifdef GL_ES\n" + //
                                "precision mediump float;\n" + //
                                "#endif\n" + //
                                "uniform vec2 u_lightPos;\n" + //
                                "uniform vec3 u_lightColor;\n" + //
                                "uniform float u_lightRadius;\n" + //
                                "\n" + //
                                "varying vec4 v_color;\n" + //
                                "varying vec2 v_texCoords;\n" + //
                                "\n" + //
                                "void main() {\n" + //
                                "    float distanceToLight = distance(gl_FragCoord.xy, u_lightPos);\n" + //
                                "    float falloff = max(0.0, 1.0 - distanceToLight / u_lightRadius);\n" + //
                                "    gl_FragColor = vec4(texColor.rgb * u_lightColor * falloff, 0.0);\n" + //
                                "}";
            this.shader = new ShaderProgram(vertexShader, fragmentShader);
            System.out.println(this.shader.getLog());//TODO
            this.lightX = 200;
            this.lightY = 400;
            this.lightR = 0;
            this.lightColor = Color.BLUE;
        }

        public boolean isCompiled(){
            return this.shader.isCompiled();
        }

        public void render(SpriteBatch spriteBatch, Texture texture, FrameBuffer frameBuffer){
            ShaderProgram.pedantic = false;
            frameBuffer.begin();
            spriteBatch.begin();
            spriteBatch.setShader(this.shader);
            this.shader.setUniformf("u_lightPos", this.lightX, this.lightY);
            this.shader.setUniformf("u_lightColor", this.lightColor.r, this.lightColor.g, this.lightColor.b);
            this.shader.setUniformf("u_lightRadius", this.lightR);
            spriteBatch.draw(texture, 0, 0);
            spriteBatch.setShader(null);
            spriteBatch.end();
            frameBuffer.end();
        }

        public void dispose(){
            this.shader.dispose();
        }

    }

    /**
     * 
     */
    @Test
    public void test(){
        ApplicationDriver applicationDriver = new ApplicationDriver("/home/peter/Schreibtisch/Lagacy/Dungeon/game/test_assets/textures", 600, 600);
        applicationDriver.runApplicationWithDefaultConfiguration();
        FrameBufferDriver[] driverA = applicationDriver.getFrameBufferDriver();
        assertNotNull(driverA[0]);
        for (FrameBufferDriver frameBufferDriver : driverA) {
            frameBufferDriver.dispose();
        }
    }

    /**
     * 
     */
    @Test 
    public void test_NoRunnigApplicationCompareFrameBufferAB_LoadedPNGInFrameBufferAreEquals(){
        FrameBufferDriver driverA = new FrameBufferDriver("/home/peter/Schreibtisch/Lagacy/Dungeon/game/test_assets/textures/screenDriverAPixmap.png");
        FrameBufferDriver driverB = new FrameBufferDriver("/home/peter/Schreibtisch/Lagacy/Dungeon/game/test_assets/textures/screenDriverBPixmap.png");
        assertEquals(driverA, driverB);
        driverA.dispose();
        driverB.dispose();
    }

    /**
     * 
     */
    @Test 
    public void test_NoRunnigApplicationCompareFrameBufferALight_LoadedPNGInFrameBufferNotEquals(){
        FrameBufferDriver driverA = new FrameBufferDriver("/home/peter/Schreibtisch/Lagacy/Dungeon/game/test_assets/textures/screenDriverAPixmap.png");
        FrameBufferDriver driverLight = new FrameBufferDriver("/home/peter/Schreibtisch/Lagacy/Dungeon/game/test_assets/textures/screenDriverLightPixmap.png");
        assertNotEquals(driverA, driverLight);
        driverA.dispose();
        driverLight.dispose();
    }

    /**
     * 
     */
    
    public void test_ShaderDriver(){
        
    }
}
