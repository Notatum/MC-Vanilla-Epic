package local.vanillaepic.visuals;

import com.lyricsplus.config.LyricsConfig;
import com.lyricsplus.lyrics.LyricLine;
import com.lyricsplus.lyrics.LyricsManager;
import com.lyricsplus.media.MediaManager;
import com.lyricsplus.media.TrackInfo;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.class_2561;
import net.minecraft.class_2583;
import net.minecraft.class_310;
import net.minecraft.class_327;
import net.minecraft.class_332;
import net.minecraft.class_4587;
import net.minecraft.class_5481;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** A caption moves into place on a new lyric cue and then holds its screen position. */
public final class LyricsWorld implements ClientModInitializer {
    private static final float BASE_SCALE = 1.92f;
    private static final long ENTRANCE_NS = 340_000_000L;
    private static final int[][] PALETTE = {
        {0x37E8B6, 0x7CBFFF},
        {0xFFCF66, 0xFF849C},
        {0xBD9AFF, 0xFF9ADE},
        {0x66C9FF, 0xB2FF9B},
    };

    private record Glyph(class_2583 style, int codePoint) {}
    private record Row(class_5481 plain, class_5481 colored, int width) {}
    private record Layout(int screenWidth, int screenHeight, float requestedScale,
                          class_327 font, float scale, List<Row> rows) {}

    private String trackKey;
    private LyricLine activeCue;
    private long playbackPosition;
    private long enteredAt;
    private int paletteIndex;
    private Layout layout;
    private boolean reported;

    @Override
    public void onInitializeClient() {
        HudRenderCallback.EVENT.register((draw, counter) -> render(draw));
        FlightCamera.install();
        System.out.println("VANILLA_LYRICS|STABLE_CAPTIONS_REGISTERED");
    }

    private void render(class_332 draw) {
        class_310 client = class_310.method_1551();
        LyricsConfig config = LyricsConfig.getInstance();
        if (client.field_1687 == null || client.field_1724 == null || !config.renderIn3D || !config.showLyricsHud) return;
        if (config.autoHideInScreens && client.field_1755 != null) return;

        TrackInfo track = MediaManager.getInstance().getCurrentTrack();
        if (track == null || !track.isValidTrack()) {
            trackKey = null;
            activeCue = null;
            layout = null;
            return;
        }
        if (config.autoHide && !track.isPlaying()) return;

        LyricsManager manager = LyricsManager.getInstance();
        if (!manager.hasLyrics()) return;
        String key = track.getTrackKey();
        boolean sameTrack = Objects.equals(trackKey, key);
        long position = track.getCurrentEstimatedPositionMs(config.timeOffsetMs);
        // Ignore small desktop media polling corrections. A seek selects another cue.
        if (sameTrack && position < playbackPosition && playbackPosition - position < 160) {
            position = playbackPosition;
        }
        playbackPosition = position;
        LyricLine cue = manager.getCurrentLine(position);
        long now = System.nanoTime();
        if (!sameTrack || !Objects.equals(activeCue, cue)) {
            trackKey = key;
            activeCue = cue;
            layout = null;
            enteredAt = now;
            if (cue != null) paletteIndex = Math.floorMod(manager.getLyrics().indexOf(cue), PALETTE.length);
        }
        if (cue == null || cue.text().isBlank()) return;

        int width = draw.method_51421();
        int height = draw.method_51443();
        float requestedScale = Float.isFinite(config.lyricsScale) ? config.lyricsScale : 1;
        if (layout == null || layout.screenWidth != width || layout.screenHeight != height
                || layout.requestedScale != requestedScale || layout.font != client.field_1772) {
            layout = makeLayout(client.field_1772, cue.text(), width, height, requestedScale);
        }

        float progress = config.smoothLyricTransition ? Math.min(1f, (float)(now - enteredAt) / ENTRANCE_NS) : 1f;
        float remaining = 1f - progress;
        float slide = 11f * remaining * remaining * remaining;
        int opacity = Math.round(255f * (1f - remaining * remaining));
        if (opacity < 4) return;
        drawCaption(draw, layout, slide, opacity, config.lyricsGlowEffect);
        if (!reported) {
            System.out.println("VANILLA_LYRICS|WORLD_TEXT_DRAWN");
            reported = true;
        }
    }

    private Layout makeLayout(class_327 font, String words, int width, int height, float requestedScale) {
        float scale = BASE_SCALE * Math.max(.65f, Math.min(1.5f, requestedScale));
        class_2561 text = class_2561.method_43470(words).method_10862(class_2583.field_24360.method_10982(true));
        float availableWidth = width * .84f;
        List<class_5481> wrapped = font.method_1728(text, Math.max(16, (int)(availableWidth / scale)));
        float availableHeight = height * .27f;
        while (wrapped.size() * 11 * scale > availableHeight && scale > .60f) {
            scale *= .88f;
            wrapped = font.method_1728(text, Math.max(16, (int)(availableWidth / scale)));
        }
        List<Row> rows = new ArrayList<>(wrapped.size());
        for (class_5481 row : wrapped) {
            rows.add(new Row(row, gradient(row, PALETTE[paletteIndex]), font.method_30880(row)));
        }
        return new Layout(width, height, requestedScale, font, scale, List.copyOf(rows));
    }

    private static class_5481 gradient(class_5481 row, int[] colors) {
        List<Glyph> glyphs = new ArrayList<>();
        row.accept((index, style, codePoint) -> {
            glyphs.add(new Glyph(style, codePoint));
            return true;
        });
        List<Glyph> colored = new ArrayList<>(glyphs.size());
        for (int i = 0; i < glyphs.size(); i++) {
            Glyph glyph = glyphs.get(i);
            float mix = (float)i / Math.max(1, glyphs.size() - 1);
            int rgb = blend(colors[0], colors[1], mix);
            colored.add(new Glyph(glyph.style.method_36139(rgb), glyph.codePoint));
        }
        return visitor -> {
            for (int i = 0; i < colored.size(); i++) {
                Glyph glyph = colored.get(i);
                if (!visitor.accept(i, glyph.style, glyph.codePoint)) return false;
            }
            return true;
        };
    }

    private static int blend(int first, int second, float mix) {
        int color = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int from = (first >>> shift) & 255;
            int to = (second >>> shift) & 255;
            color |= Math.round(from + (to - from) * mix) << shift;
        }
        return color;
    }

    private static void drawCaption(class_332 draw, Layout layout, float slide, int opacity, boolean glow) {
        class_4587 matrices = draw.method_51448();
        matrices.method_22903();
        try {
            matrices.method_22904(layout.screenWidth * .5f, layout.screenHeight * .33f + slide, 0);
            matrices.method_22905(layout.scale, layout.scale, 1);
            int startY = -(layout.rows.size() - 1) * 11 / 2;
            if (glow) {
                int outline = (Math.max(4, opacity * 4 / 5) << 24) | 0x121C36;
                int y = startY;
                for (Row row : layout.rows) {
                    int x = -row.width / 2;
                    draw.method_51430(layout.font, row.plain, x - 1, y, outline, false);
                    draw.method_51430(layout.font, row.plain, x + 1, y, outline, false);
                    draw.method_51430(layout.font, row.plain, x, y + 1, outline, false);
                    y += 11;
                }
                // Text batches from render mods can reorder draws on a shared depth plane.
                matrices.method_22904(0, 0, 1);
            }
            int y = startY;
            for (Row row : layout.rows) {
                draw.method_51430(layout.font, row.colored, -row.width / 2, y,
                    (opacity << 24) | 0xFFFFFF, !glow);
                y += 11;
            }
        } finally {
            matrices.method_22909();
        }
    }
}
