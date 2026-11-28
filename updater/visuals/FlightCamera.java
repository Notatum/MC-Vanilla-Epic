package local.vanillaepic.visuals;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.class_310;
import net.minecraft.class_5498;
import net.minecraft.class_746;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Properties;

/** Shows the flight pose from behind when starting from first person. */
final class FlightCamera {
    private class_746 player;
    private boolean gliding;
    private boolean changedPerspective;

    static void install() {
        if (autoThirdPerson()) {
            ClientTickEvents.END_CLIENT_TICK.register(new FlightCamera()::tick);
        }
    }

    private void tick(class_310 client) {
        class_746 currentPlayer = client.field_1724;
        if (currentPlayer != player) {
            restore(client);
            player = currentPlayer;
            gliding = false;
        }

        class_5498 perspective = client.field_1690.method_31044();
        if (changedPerspective && perspective != class_5498.field_26665) {
            // F5 takes ownership of the camera for the rest of this flight.
            changedPerspective = false;
        }
        boolean airborne = player != null && player.method_6128();
        if (airborne && !gliding && perspective == class_5498.field_26664) {
            setPerspective(client, class_5498.field_26665);
            changedPerspective = true;
        } else if (!airborne && gliding) {
            restore(client);
        }
        gliding = airborne;
    }

    private void restore(class_310 client) {
        if (changedPerspective && client.field_1690.method_31044() == class_5498.field_26665) {
            setPerspective(client, class_5498.field_26664);
        }
        changedPerspective = false;
    }

    private static void setPerspective(class_310 client, class_5498 perspective) {
        client.field_1690.method_31043(perspective);
        client.field_1773.method_3167(perspective.method_31034() ? client.method_1560() : null);
        if (client.field_1687 != null) client.field_1769.method_3292();
    }

    private static boolean autoThirdPerson() {
        Path path = FabricLoader.getInstance().getConfigDir().resolve("vanilla-epic-visuals.properties");
        try {
            if (Files.notExists(path)) {
                Files.createDirectories(path.getParent());
                Files.writeString(path, "# Automatic rear view when gliding with elytra\nautoThirdPersonOnGlide=true\n",
                    StandardOpenOption.CREATE_NEW);
            }
            Properties properties = new Properties();
            try (Reader reader = Files.newBufferedReader(path)) {
                properties.load(reader);
            }
            return !"false".equalsIgnoreCase(properties.getProperty("autoThirdPersonOnGlide", "true").strip());
        } catch (IOException | IllegalArgumentException error) {
            System.err.println("Vanilla Epic: no se pudieron leer las opciones de la cámara de vuelo: " + error.getMessage());
            return true;
        }
    }
}
