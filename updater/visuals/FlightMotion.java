package local.vanillaepic.visuals;

import net.minecraft.class_243;
import net.minecraft.class_3532;
import net.minecraft.class_742;

import java.util.Map;
import java.util.WeakHashMap;

/** Shared render state for the body and both elytra wings. */
public final class FlightMotion {
    private static final Map<class_742, FlightMotion> MOTION = new WeakHashMap<>();
    private float age = Float.NaN;
    private int flightTicks;
    private float bank;

    public static float bank(class_742 player, float animationAge) {
        FlightMotion motion = MOTION.computeIfAbsent(player, ignored -> new FlightMotion());
        int flightTicks = player.method_6003();
        if (Float.isNaN(motion.age) || animationAge - motion.age > 5 || flightTicks < motion.flightTicks) {
            motion.bank = 0;
            motion.age = animationAge - 1;
        }
        motion.flightTicks = flightTicks;
        float elapsed = animationAge - motion.age;
        if (elapsed <= 0) return motion.bank;

        float yaw = player.method_36454();
        float turn = class_3532.method_15393(yaw - player.field_5982);
        class_243 velocity = player.method_18798();
        float drift = 0;
        if (velocity.field_1352 * velocity.field_1352 + velocity.field_1350 * velocity.field_1350 > .12) {
            float heading = (float)Math.toDegrees(Math.atan2(-velocity.field_1352, velocity.field_1350));
            drift = class_3532.method_15393(yaw - heading);
        }
        float target = class_3532.method_15363(turn * 2.75f + drift * .36f, -26f, 26f);
        float weight = (float)(1 - Math.exp(-.26 * elapsed));
        motion.bank += (target - motion.bank) * weight;
        motion.age = animationAge;
        return motion.bank;
    }

    public static float openAmount(class_742 player) {
        float amount = Math.min(1f, player.method_6003() / 12f);
        return amount * amount * (3f - 2f * amount);
    }
}
