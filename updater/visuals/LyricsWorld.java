package local.vanillaepic.visuals;

import com.lyricsplus.config.LyricsConfig;
import com.lyricsplus.lyrics.LyricLine;
import com.lyricsplus.lyrics.LyricsManager;
import com.lyricsplus.media.MediaManager;
import com.lyricsplus.media.TrackInfo;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.class_310;
import net.minecraft.class_332;
import net.minecraft.class_243;
import net.minecraft.class_4587;

/** Perspective-projected world anchors, composed after shaders for clear lyrics. */
public final class LyricsWorld implements ClientModInitializer {
    private static boolean reported;
    private static long lastLine = Long.MIN_VALUE;
    private static class_243 camera, anchor;

    public void onInitializeClient() {
        WorldRenderEvents.LAST.register(context -> camera = context.camera().method_19326());
        HudRenderCallback.EVENT.register((draw, counter) -> render(draw));
        System.out.println("VANILLA_LYRICS|WORLD_RENDERER_REGISTERED");
    }
    private static void render(class_332 draw) {
        class_310 client = class_310.method_1551();
        LyricsConfig config = LyricsConfig.getInstance();
        if (client.field_1687 == null || client.field_1724 == null || camera == null || !config.renderIn3D || !config.showLyricsHud) return;
        TrackInfo track = MediaManager.getInstance().getCurrentTrack();
        if (track == null || !track.isValidTrack() || (config.autoHide && !track.isPlaying())) return;
        LyricsManager manager = LyricsManager.getInstance();
        if (!manager.hasLyrics()) return;
        long position = track.getCurrentEstimatedPositionMs(config.timeOffsetMs);
        LyricLine line = manager.getCurrentLine(position);
        if (line == null || line.text().isBlank()) return;
        class_243 look = client.field_1724.method_5828(1.0f);
        double fx=look.field_1352, fy=look.field_1351, fz=look.field_1350;
        double horizontal=Math.max(0.001, Math.sqrt(fx*fx+fz*fz));
        double rx=-fz/horizontal, rz=fx/horizontal;
        double ux=-rz*fy, uy=rz*fx-rx*fz, uz=rx*fy;
        double distance=Math.max(8.0,Math.min(48.0,config.textDistance3D));
        double dx=anchor==null?1000:anchor.field_1352-camera.field_1352;
        double dy=anchor==null?1000:anchor.field_1351-camera.field_1351;
        double dz=anchor==null?1000:anchor.field_1350-camera.field_1350;
        double depth=dx*fx+dy*fy+dz*fz;
        if(anchor==null || line.timestampMs()!=lastLine || depth<distance*0.45 || dx*dx+dy*dy+dz*dz>distance*distance*2.25) {
            anchor=new class_243(camera.field_1352+fx*distance+ux*config.textHeightOffset3D,
                camera.field_1351+fy*distance+uy*config.textHeightOffset3D,
                camera.field_1350+fz*distance+uz*config.textHeightOffset3D);
            lastLine=line.timestampMs();
            dx=anchor.field_1352-camera.field_1352;dy=anchor.field_1351-camera.field_1351;dz=anchor.field_1350-camera.field_1350;
            depth=dx*fx+dy*fy+dz*fz;
        }
        if(depth<1) return;
        int width=client.method_22683().method_4486(), height=client.method_22683().method_4502();
        double fov=client.field_1690.method_41808().method_41753();
        double focal=height*0.5/Math.tan(Math.toRadians(fov)*0.5);
        float x=(float)(width*0.5+(dx*rx+dz*rz)*focal/depth);
        float y=(float)(height*0.5-(dx*ux+dy*uy+dz*uz)*focal/depth);
        if(x < -width || x > width*2 || y < -height || y > height*2) return;
        float scale=(float)(0.085*focal/depth)*Math.max(0.5f,Math.min(2f,config.lyricsScale));
        class_4587 matrices=draw.method_51448();
        matrices.method_22903();
        try {
            matrices.method_22904(x,y,0);
            matrices.method_22905(scale,scale,1);
            int color=0xff000000|(config.lyricsColorHex&0xffffff);
            draw.method_51433(client.field_1772,line.text(),-client.field_1772.method_1727(line.text())/2,0,color,true);
            if(!reported){System.out.println("VANILLA_LYRICS|WORLD_TEXT_DRAWN");reported=true;}
        } finally {matrices.method_22909();}
    }
}
