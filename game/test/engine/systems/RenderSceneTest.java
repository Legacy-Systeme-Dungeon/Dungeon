package engine.systems;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.zip.Deflater;

import org.junit.jupiter.api.Test;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Pixmap.Format;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;

public class RenderSceneTest {

    private abstract class ApplicationDriver extends ApplicationAdapter{
    
        private String path;
        private int width;
        private int height;
        private SpriteBatch spriteBatch;
        private FrameBuffer frameBuffer;
        private FrameBufferDriver frameBufferDriver;

        public ApplicationDriver(String pngPath, int width, int height){
            this.path = pngPath;
            this.width = width;
            this.height = height;
        }

        @Override
        public void create(){
            this.spriteBatch = new SpriteBatch();
            this.frameBuffer = new FrameBuffer(FrameBufferDriver.FORMAT, this.width, this.height, FrameBufferDriver.HASDEPTH);     
        }

        @Override
	    public void render () {
            this.frameBuffer.begin();
            this.spriteBatch.begin();
            this.spriteBatch.draw(getTextureToRenderIntoFrameBuffer(), 0, 0);
            this.spriteBatch.end();
            this.frameBuffer.end();
            Gdx.app.exit();
        }

        public abstract Texture getTextureToRenderIntoFrameBuffer();

        @Override
	    public void dispose () {
            this.frameBufferDriver = new FrameBufferDriver(this.path, this.frameBuffer);
            this.frameBuffer.dispose();
            this.spriteBatch.dispose();
	    }

        public FrameBufferDriver getFrameBufferDriver(){
            return this.frameBufferDriver;
        }

        public void runApplicationWithDefaultConfiguration(){
            Lwjgl3ApplicationConfiguration confiuration = new Lwjgl3ApplicationConfiguration();
            confiuration.setTitle("Test");
            confiuration.setWindowedMode(this.width, this.height);
            new Lwjgl3Application(this, confiuration);
        }
    }

    private class ApplicationDriverCircle extends ApplicationDriver{

        private Texture textureCircle;
        
        public ApplicationDriverCircle(String pngPath, int width, int height){
            super(pngPath, width, height);
        }
        
        @Override
        public void create(){
            super.create();
            Pixmap pixmapCircle = new Pixmap(super.width, super.height, FrameBufferDriver.FORMAT);
            pixmapCircle.setColor(1, 1, 1, 1);
            pixmapCircle.fillCircle(super.width / 2, super.height / 2, Math.min(super.width, super.height) / 4);
            this.textureCircle = new Texture(pixmapCircle);
            pixmapCircle.dispose();
        }
        
        @Override
        public Texture getTextureToRenderIntoFrameBuffer() {
            return this.textureCircle;
        }

        @Override
        public void dispose(){
            super.dispose();
            this.textureCircle.dispose();
        }
    }
    
    private class FrameBufferDriver{

        private FileHandle fileHandle;
        private Pixmap pixMap;
        private int width;
        private int height;

        public final static Format FORMAT = Format.RGBA8888;
        public final static boolean HASDEPTH = false;

        public FrameBufferDriver(String pngPath){
            this.fileHandle = new FileHandle(pngPath);
            this.pixMap = new Pixmap(this.fileHandle);
            this.width= this.pixMap.getWidth();
            this.height = this.pixMap.getHeight();
        }

        public FrameBufferDriver(String pngPath, FrameBuffer frameBuffer){
            this.fileHandle = new FileHandle(pngPath);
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

    @Test
    public void test(){
        ApplicationDriver applicationDriver = new ApplicationDriverCircle("/home/peter/Schreibtisch/Lagacy/Dungeon/game/test_assets/textures/screenDriverAPixmap.png", 600, 600);
        applicationDriver.runApplicationWithDefaultConfiguration();
        FrameBufferDriver driverA = applicationDriver.getFrameBufferDriver();
        assertNotNull(driverA);
        driverA.dispose();
    }

    @Test 
    public void test_NoRunnigApplication_LoadedPNGEqual(){
        FrameBufferDriver driverA = new FrameBufferDriver("/home/peter/Schreibtisch/Lagacy/Dungeon/game/test_assets/textures/screenDriverAPixmap.png");
        FrameBufferDriver driverB = new FrameBufferDriver("/home/peter/Schreibtisch/Lagacy/Dungeon/game/test_assets/textures/screenDriverBPixmap.png");
        assertEquals(driverA, driverB);
        driverA.dispose();
        driverB.dispose();
    }
}
