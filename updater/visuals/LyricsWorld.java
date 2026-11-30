package local.vanillaepic.visuals;

import com.lyricsplus.config.LyricsConfig;
import com.lyricsplus.lyrics.LyricLine;
import com.lyricsplus.lyrics.LyricsManager;
import com.lyricsplus.media.MediaManager;
import com.lyricsplus.media.TrackInfo;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.class_1299;
import net.minecraft.class_239;
import net.minecraft.class_243;
import net.minecraft.class_2487;
import net.minecraft.class_2509;
import net.minecraft.class_2561;
import net.minecraft.class_2583;
import net.minecraft.class_2902;
import net.minecraft.class_310;
import net.minecraft.class_3959;
import net.minecraft.class_4590;
import net.minecraft.class_5250;
import net.minecraft.class_638;
import net.minecraft.class_8113.class_8123;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Objects;

/** One client-side text display per lyric cue, placed on loaded terrain. */
public final class LyricsWorld implements ClientModInitializer {
    private static final int[][] PALETTE = {
        {0x37E8B6, 0x7CBFFF}, {0xFFCF66, 0xFF849C},
        {0xBD9AFF, 0xFF9ADE}, {0x66C9FF, 0xB2FF9B},
    };
    private static final int WRAP_WIDTH = 183;

    private record Placement(class_243 position, float scale) {}

    private class_638 world;
    private String trackKey;
    private LyricLine activeCue;
    private long playbackPosition;
    private Placement placement;
    private class_2561 caption;
    private VerseDisplay display;
    private boolean animateNextTick;
    private boolean reported;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        FlightCamera.install();
    }

    private void tick(class_310 client) {
        if (world != client.field_1687) {
            clearCue();
            world = client.field_1687;
        }
        LyricsConfig config = LyricsConfig.getInstance();
        if (world == null || client.field_1724 == null || !config.renderIn3D || !config.showLyricsHud) {
            clearCue();
            return;
        }
        TrackInfo track = MediaManager.getInstance().getCurrentTrack();
        if (track == null || !track.isValidTrack()) {
            clearCue();
            return;
        }
        if ((config.autoHide && !track.isPlaying()) || (config.autoHideInScreens && client.field_1755 != null)) {
            removeDisplay();
            return;
        }

        LyricsManager manager = LyricsManager.getInstance();
        String key = track.getTrackKey();
        boolean sameTrack = Objects.equals(trackKey, key);
        long position = track.getCurrentEstimatedPositionMs(config.timeOffsetMs);
        if (sameTrack && position < playbackPosition && playbackPosition - position < 160) position = playbackPosition;
        playbackPosition = position;
        LyricLine cue = manager.hasLyrics() ? manager.getCurrentLine(position) : null;
        if (!sameTrack || !Objects.equals(activeCue, cue)) {
            clearCue();
            trackKey = key;
            activeCue = cue;
            if (cue != null && !cue.text().isBlank()) {
                int index = Math.floorMod(manager.getLyrics().indexOf(cue), PALETTE.length);
                caption = coloredText(cue.text(), PALETTE[index]);
            }
        }
        if (caption == null) return;
        if (display != null) {
            if (animateNextTick) {
                display.configure(false, true);
                animateNextTick = false;
            }
            return;
        }

        // On a new cue, pick its location once. A hidden caption returns to the same spot.
        boolean newPlacement = placement == null;
        if (newPlacement) placement = findTerrain(client, config);
        if (placement == null) return;
        boolean animate = newPlacement && config.smoothLyricTransition;
        display = new VerseDisplay(world, placement, caption, config.lyricsGlowEffect || config.lyricsDropShadow, animate);
        int id = -713_500;
        while (world.method_8469(id) != null) id--;
        display.method_5838(id);
        world.method_53875(display);
        animateNextTick = animate;
        if (!reported) {
            System.out.println("VANILLA_LYRICS|TERRAIN_DISPLAY_CREATED");
            reported = true;
        }
    }

    private Placement findTerrain(class_310 client, LyricsConfig config) {
        class_243 camera = client.field_1773.method_19418().method_19326();
        class_243 look = client.field_1724.method_5828(1f);
        double horizontal = Math.hypot(look.field_1352, look.field_1350);
        if (horizontal < .01) return null;
        double preferred = Math.clamp(config.textDistance3D, 16, 70);
        if (!Double.isFinite(preferred)) preferred = 24;
        if (client.field_1724.method_6128() && config.elytraFlightAssist) preferred = Math.max(preferred, 52);
        double highestScore = Double.NEGATIVE_INFINITY;
        Placement best = null;
        for (double ahead : new double[]{preferred * .65, preferred, preferred + 16, preferred + 32, 88, 108}) {
            int x = (int)Math.floor(camera.field_1352 + look.field_1352 / horizontal * ahead);
            int z = (int)Math.floor(camera.field_1350 + look.field_1350 / horizontal * ahead);
            if (!world.method_2935().method_12123(x >> 4, z >> 4)) continue;
            int surface = world.method_8624(class_2902.class_2903.field_13202, x, z);
            if (surface <= world.method_31607()) continue;
            double baseY = surface + 1.35;
            class_243 base = new class_243(x + .5, baseY, z + .5);
            double distance = Math.sqrt(camera.method_1025(base));
            float userScale = Float.isFinite(config.lyricsScale) ? Math.clamp(config.lyricsScale, .65f, 1.5f) : 1f;
            float scale = (float)Math.clamp(distance * .245, 2.8, 28) * userScale;
            class_243 center = new class_243(base.field_1352, baseY + scale * .13, base.field_1350);
            double score = center.method_1020(camera).method_1029().method_1026(look)
                - .070 * Math.abs(ahead - preferred) / Math.max(24, preferred);
            var sightLine = new class_3959(camera, center, class_3959.class_3960.field_23142,
                class_3959.class_242.field_1348, client.field_1724);
            if (world.method_17742(sightLine).method_17783() != class_239.class_240.field_1333) score -= .5;
            if (score > highestScore) {
                highestScore = score;
                best = new Placement(base, scale);
            }
        }
        return best;
    }

    private void clearCue() {
        removeDisplay();
        trackKey = null;
        activeCue = null;
        placement = null;
        caption = null;
    }

    private void removeDisplay() {
        if (display != null) {
            display.method_31472();
            display = null;
        }
        animateNextTick = false;
    }

    private static class_2561 coloredText(String words, int[] colors) {
        class_5250 result = class_2561.method_43470("");
        class_2583 bold = class_2583.field_24360.method_10982(true);
        int[] points = words.codePoints().toArray();
        for (int i = 0; i < points.length; i++) {
            float part = (float)i / Math.max(1, points.length - 1);
            int rgb = 0;
            for (int shift = 0; shift <= 16; shift += 8) {
                int from = (colors[0] >>> shift) & 255;
                int to = (colors[1] >>> shift) & 255;
                rgb |= Math.round(from + (to - from) * part) << shift;
            }
            result.method_10852(class_2561.method_43470(new String(Character.toChars(points[i])))
                .method_10862(bold.method_36139(rgb)));
        }
        return result;
    }

    /** Vanilla's entity renderer supplies perspective, depth testing and shader integration. */
    private static final class VerseDisplay extends class_8123 {
        private final Placement placement;
        private final class_2561 caption;
        private final boolean shadow;

        VerseDisplay(class_638 world, Placement placement, class_2561 caption, boolean shadow, boolean entrance) {
            super(class_1299.field_42457, world);
            this.placement = placement;
            this.caption = caption;
            this.shadow = shadow;
            class_243 where = placement.position;
            method_5808(where.field_1352, where.field_1351, where.field_1350, 0, 0);
            configure(entrance, false);
        }

        void configure(boolean entrance, boolean interpolate) {
            class_2487 data = new class_2487();
            if (!interpolate) {
                data.method_10582("text", class_2561.class_2562.method_10867(caption, method_5770().method_30349()));
                data.method_10569("line_width", WRAP_WIDTH);
                data.method_10569("background", 0);
                data.method_10582("billboard", "center");
                data.method_10548("view_range", 4f);
                data.method_10548("width", WRAP_WIDTH * .025f * placement.scale);
                data.method_10548("height", 1f * placement.scale);
                class_2487 light = new class_2487();
                light.method_10569("block", 15);
                light.method_10569("sky", 15);
                data.method_10566("brightness", light);
            }
            data.method_10582("alignment", "center");
            data.method_10556("shadow", shadow);
            data.method_10556("see_through", false);
            data.method_10567("text_opacity", (byte)(entrance ? 45 : 255));
            data.method_10569("interpolation_duration", interpolate ? 7 : 0);
            data.method_10569("start_interpolation", 0);
            class_4590 transform = new class_4590(new Vector3f(0, entrance ? -.70f : 0f, 0), null,
                new Vector3f(placement.scale), new Quaternionf());
            data.method_10566("transformation", class_4590.field_42532.encodeStart(class_2509.field_11560, transform).getOrThrow());
            method_5749(data);
        }
    }
}
