package com.ronan.heyboxlite;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/** Protects the shared splash scene from regressions into the old typewriter UI. */
public class SplashAnimationWiringTest {
    @Test
    public void activityUsesSharedSceneAndSingleTransition() throws Exception {
        String source = readMain("SplashActivity.java");

        assertTrue(source.contains("new SplashSceneView"));
        assertTrue(source.contains("scene.fadeOut(this::openMain)"));
        assertTrue(source.contains("scene.entranceDuration()"));
        assertTrue(source.contains("overridePendingTransition(0, 0)"));
        assertTrue(source.contains("getWindow().setBackgroundDrawable"));
        assertFalse(source.contains("animateText"));
        assertFalse(source.contains("splash_logo"));
    }

    @Test
    public void mainActivityInitialWindowMatchesThemeSurface() throws Exception {
        String pageBackground = "ThemeTokens.pageBackground(session.darkMode())";

        assertTrue(readMain("MainActivity.java").contains(
                "getWindow().setBackgroundDrawable(new ColorDrawable(" + pageBackground + "))"));
        assertTrue(readMain("SplashActivity.java").contains("int background = " + pageBackground));
        assertTrue(readMain("SplashSceneView.java").contains(
                "setBackgroundColor(ThemeTokens.pageBackground(dark))"));
    }

    @Test
    public void previewUsesSameSceneAndNoTypingCursor() throws Exception {
        String settings = readMain("AppSettingsPage.java");
        String scene = readMain("SplashSceneView.java");

        assertTrue(settings.contains("new SplashSceneView"));
        assertTrue(settings.contains("overlay.playEntrance()"));
        assertTrue(scene.contains("about_app_mark"));
        assertTrue(scene.contains("Motions.full()"));
        assertTrue(scene.contains("long messageDelay"));
        assertTrue(scene.contains("setStartDelay(messageDelay)"));
        assertFalse(scene.contains("MONOSPACE"));
        assertFalse(scene.contains("substring("));
    }

    private static String readMain(String name) throws Exception {
        File direct = new File("src/main/java/com/ronan/heyboxlite", name);
        File module = new File("app/src/main/java/com/ronan/heyboxlite", name);
        File source = direct.isFile() ? direct : module;
        return new String(Files.readAllBytes(source.toPath()), StandardCharsets.UTF_8);
    }
}
