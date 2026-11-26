package engine.systems;

import org.junit.jupiter.api.Test;

import com.badlogic.gdx.ApplicationListener;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;

public class RenderSceneTest {

    private class ScreenDriver implements ApplicationListener {

        private SpriteBatch spriteBatch;
        private FitViewport viewport;
        private FrameBuffer frameBuffer;
        private Texture hero;
        
        @Override
        public void create() {
            this.spriteBatch = new SpriteBatch();
            this.viewport = new FitViewport(600, 600);
            //viewport.setScreenPosition(100, 100);
            this.hero = new Texture(Gdx.files.absolute("/home/general/Schreibtisch/Lagacy/Dungeon/game/test_assets/textures/test_hero/test_hero.png"));
        }

        @Override
        public void resize(int width, int height) {
            
        }

        @Override
        public void render() {
            //this.frameBuffer.begin();
            Gdx.gl.glClearColor(0f, 0f, 0f, 0f);
            Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
            this.viewport.apply();
            this.spriteBatch.setProjectionMatrix(viewport.getCamera().combined);
            this.spriteBatch.begin();
            this.spriteBatch.setColor(Color.WHITE);
            spriteBatch.draw(this.hero, 100, 100);
            this.spriteBatch.end();
            //this.frameBuffer.end();
        }

        @Override
        public void pause() {
            
        }

        @Override
        public void resume() {
            
        }

        @Override
        public void dispose() {

        }
    }

    @Test 
    public void test(){
        Lwjgl3ApplicationConfiguration confiuration = new Lwjgl3ApplicationConfiguration();
        confiuration.setTitle("Test");
        confiuration.setWindowedMode(600, 600);
        new Lwjgl3Application(new ScreenDriver(), confiuration);
    }
}
