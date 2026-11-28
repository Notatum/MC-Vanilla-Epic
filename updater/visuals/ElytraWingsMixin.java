package local.vanillaepic.visuals.mixin;

import local.vanillaepic.visuals.FlightMotion;
import net.minecraft.class_1309;
import net.minecraft.class_563;
import net.minecraft.class_630;
import net.minecraft.class_742;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(class_563.class)
abstract class ElytraWingsMixin {
    @Shadow @Final private class_630 field_3365;
    @Shadow @Final private class_630 field_27412;
    @Unique private static boolean vanillaEpicReportedWings;

    @Inject(method = "method_17079(Lnet/minecraft/class_1309;FFFFF)V", at = @At("TAIL"))
    private void vanillaEpicFlexWings(class_1309 entity, float limbAngle, float limbDistance,
                                     float animationAge, float headYaw, float headPitch, CallbackInfo callback) {
        if (!(entity instanceof class_742 player) || !player.method_6128()) return;
        float spread = FlightMotion.openAmount(player);
        float sweep = (float)Math.sin(animationAge * .20f);
        float flex = (.11f + .065f * sweep) * spread;
        float turn = FlightMotion.bank(player, animationAge) * .006f * spread;

        field_3365.field_3674 -= flex;
        field_27412.field_3674 += flex;
        field_3365.field_3654 += sweep * .095f * spread + turn;
        field_27412.field_3654 += sweep * .095f * spread - turn;
        if (!vanillaEpicReportedWings && spread > .8f) {
            vanillaEpicReportedWings = true;
            System.out.println("VANILLA_FLIGHT|WINGS_RENDERED");
        }
    }
}
