package local.vanillaepic.visuals.mixin;

import local.vanillaepic.visuals.FlightMotion;
import net.minecraft.class_1007;
import net.minecraft.class_4587;
import net.minecraft.class_742;
import net.minecraft.class_7833;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(class_1007.class)
abstract class PlayerFlightMixin {
    @Unique private static boolean vanillaEpicReportedBank;

    @Inject(method = "method_4212(Lnet/minecraft/class_742;Lnet/minecraft/class_4587;FFFF)V", at = @At("TAIL"))
    private void vanillaEpicBankOnTurn(class_742 player, class_4587 matrices, float animationAge,
                                      float bodyYaw, float tickDelta, float scale, CallbackInfo callback) {
        if (!player.method_6128()) return;
        float roll = FlightMotion.bank(player, animationAge) * FlightMotion.openAmount(player);
        // Once vanilla tilts the glider forward, local Y runs along the torso.
        matrices.method_22907(class_7833.field_40716.rotationDegrees(roll));
        if (!vanillaEpicReportedBank && Math.abs(roll) > 7f) {
            vanillaEpicReportedBank = true;
            System.out.println("VANILLA_FLIGHT|BANK_RENDERED");
        }
    }
}
