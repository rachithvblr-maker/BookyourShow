package com.newyear.countdown;

import static org.junit.Assert.assertEquals;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;
import java.time.Duration;
import java.util.GregorianCalendar;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w360dp-h800dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PreviewTest {
    @Test
    public void midnightIsFoundForEveryYear() {
        for (int y = 2026; y < 2100; y++) {
            long lastMinute = new GregorianCalendar(y, 11, 31, 23, 59).getTimeInMillis();
            long midnight = new GregorianCalendar(y + 1, 0, 1).getTimeInMillis();
            assertEquals(midnight, NewYear.next(lastMinute));
            assertEquals(new GregorianCalendar(y + 2, 0, 1).getTimeInMillis(), NewYear.next(midnight));
        }
    }

    @Test
    public void renderScreens() throws Exception {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShowView view = new ShowView(activity, new Sounds(activity));
        view.layout(0, 0, 720, 1600);
        view.start(true);
        shoot(view, "intro", 6500);
        view.start(false);
        shoot(view, "countdown", 100);
        long now = System.currentTimeMillis();
        view.start(false, now + 5_000);
        shoot(view, "last-seconds", 0);
        view.start(false, now - 100);
        shoot(view, "midnight", 2500);
    }

    private void shoot(View view, String name, long ms) throws Exception {
        Bitmap bitmap = Bitmap.createBitmap(720, 1600, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        view.draw(canvas);
        for (long done = 0; done < ms; done += 40) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofMillis(40));
            view.draw(canvas);
        }
        File file = new File("build/previews/" + name + ".png");
        file.getParentFile().mkdirs();
        try (FileOutputStream out = new FileOutputStream(file)) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }
}
