package engine.systems;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.zip.Deflater;

import org.junit.jupiter.api.Test;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.Pixmap.Format;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;

public class RenderSceneTest {

    private class FrameBufferDriver extends ApplicationAdapter{

        private FileHandle fileHandle;
        private FrameBuffer frameBuffer;
        private SpriteBatch spriteBatch;
        private Texture textureFile;
        private Texture textureCircle;
        private int width;
        private int height;
        private Format format;
        private boolean hasDepth;

        private boolean drawCircleToFrameBufferFlag;
        private boolean drawPngToFrameBufferFlag;

        public FrameBufferDriver(String pngPath, int width, int height){
            this.fileHandle = new FileHandle(pngPath);
            this.width = width;
            this.height = height;
            this.format = Format.RGBA8888;
            this.hasDepth = false;

            this.drawCircleToFrameBufferFlag = false;
            this.drawPngToFrameBufferFlag = false;
        }
        
        public boolean isGL20active(){
            return Gdx.gl20 != null;
        }
        
        @Override
        public void create() {
            if (this.isGL20active()) {
                this.spriteBatch = new SpriteBatch();
                this.textureFile = new Texture(this.fileHandle);
                this.frameBuffer = new FrameBuffer(this.format, this.width, this.height, this.hasDepth);
                Pixmap pixmapCircle = new Pixmap(this.width, this.height, Format.RGBA8888);
                pixmapCircle.setColor( 1, 1, 1, 1 );
                pixmapCircle.fillCircle( this.width / 2, this.height / 2, Math.min(this.width, this.height) / 4 );
                this.textureCircle = new Texture(pixmapCircle);
                pixmapCircle.dispose();
            }
        }

        @Override
        public void render() {
            if(this.isGL20active()){
                if (this.drawCircleToFrameBufferFlag) {
                    this.drawCircleToFrameBuffer();
                }
                else if (this.drawPngToFrameBufferFlag) {
                    this.drawPngToFrameBuffer();
                }
                Gdx.app.exit();
            }
        }

        private void drawOnScreen(Texture texture){
            // no clear creen before, because draw process only once
            this.spriteBatch.begin();
            this.spriteBatch.draw(texture, 0, 0);
            this.spriteBatch.end();
        }

        private void drawCircleOnScreen(){
            this.drawOnScreen(this.textureCircle);
        }

        public void drawCircleToFrameBuffer(boolean flag){
            this.drawCircleToFrameBufferFlag = flag;
        }

        private void drawCircleToFrameBuffer(){
            this.frameBuffer.begin();
            this.drawCircleOnScreen();
            this.frameBuffer.end();
        }

        private void drawPngOnScreen(){
            this.drawOnScreen(this.textureFile);
        }

        public void drawPngToFrameBuffer(boolean flag){
            this.drawPngToFrameBufferFlag = flag;
        }
        
        private void drawPngToFrameBuffer(){
            this.frameBuffer.begin();
            this.drawPngOnScreen();
            this.frameBuffer.end();
        }

        @Override
        public void dispose() {
            //frameBuffer remains in this object for comparing with other fame buffer
            this.storeFrameBufferToPNG();
            this.spriteBatch.dispose();
            this.textureCircle.dispose();
            this.textureFile.dispose();
            super.dispose();
        }

        private void storeFrameBufferToPNG(){
            Pixmap pixmap = getPixmapFromFrameBuffer(this.frameBuffer);
            PixmapIO.writePNG(this.fileHandle, pixmap, Deflater.DEFAULT_COMPRESSION, true);
            pixmap.dispose();
        }

        private Pixmap getPixmapFromFrameBuffer(FrameBuffer frameBuffer){
            this.frameBuffer.begin();
            Pixmap pixmap = Pixmap.createFromFrameBuffer(0, 0, this.frameBuffer.getWidth(), this.frameBuffer.getHeight());
            this.frameBuffer.end();
            return  pixmap;
        }

        @Override
        public boolean equals (Object scrennDriver){
            if(scrennDriver != null && scrennDriver.getClass() == this.getClass()){
                FrameBufferDriver sd = (FrameBufferDriver) scrennDriver;
                return this.compareFramebuffer(sd.frameBuffer);
            }
            else{
                return false;
            }
        }

        private boolean compareFramebuffer(FrameBuffer fb){
            if ((fb != null) && (this.width == fb.getWidth()) && (this.height == fb.getHeight()) && (this.frameBuffer != null)) {
                Pixmap pma = getPixmapFromFrameBuffer(this.frameBuffer);
                Pixmap pmb = getPixmapFromFrameBuffer(fb);
                for(int y = 0; y < this.height; y++){
                    for(int x = 0; x < this.width; x++){
                        if (pma.getPixel(x, y) != pmb.getPixel(x, y)) {
                            return false;
                        }
                    }
                }
                return true;
            }
            else
            {
                return false;
            }
        }

        public void runLwjgl3ApplicationWithDefaultConfiguration(){
            Lwjgl3ApplicationConfiguration confiuration = new Lwjgl3ApplicationConfiguration();
            confiuration.setTitle("Test");
            confiuration.setWindowedMode(this.width, this.height);
            //run application in a thred. first call of render function will close the application
            new Lwjgl3Application(this, confiuration);
        }
    }

    @Test 
    public void test(){
        FrameBufferDriver driverA = new FrameBufferDriver("/home/general/Schreibtisch/Lagacy/Dungeon/game/test_assets/textures/screenDriverAPixmap.png", 600, 600);
        driverA.drawCircleToFrameBuffer(true);
        driverA.runLwjgl3ApplicationWithDefaultConfiguration();
        FrameBufferDriver driverB = new FrameBufferDriver("/home/general/Schreibtisch/Lagacy/Dungeon/game/test_assets/textures/screenDriverBPixmap.png", 600, 600);
        driverB.drawPngToFrameBuffer(true);
        driverB.runLwjgl3ApplicationWithDefaultConfiguration();
        assertEquals(driverA, driverB);
    }

    @Test 
    public void test2(){
        FrameBufferDriver driverA = new FrameBufferDriver("/home/general/Schreibtisch/Lagacy/Dungeon/game/test_assets/textures/screenDriverAPixmap.png", 600, 600);
        driverA.drawCircleToFrameBuffer(true);
        driverA.runLwjgl3ApplicationWithDefaultConfiguration();
        FrameBufferDriver driverB = new FrameBufferDriver("/home/general/Schreibtisch/Lagacy/Dungeon/game/test_assets/textures/screenDriverBPixmap.png", 600, 600);
        driverB.drawPngToFrameBuffer(true);
        driverB.runLwjgl3ApplicationWithDefaultConfiguration();
        assertEquals(driverA, driverB);
    }
}
