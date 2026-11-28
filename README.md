# Vanilla Epic

Cliente independiente para Minecraft Java **1.21.1 / Fabric 0.20.1**, con terreno de Epic Terrain, ríos de Streams Reflowing, horizonte lejano, shaders, letras sincronizadas y animaciones de vuelo.

## Jugar

1. Descargá `updater/launcher/Vanilla-Launcher.exe` y abrilo. El EXE se puede mover y compartir sin instalar otro launcher.
2. Elegí tu nombre de jugador. En **Servidor**, usá `127.0.0.1:25566` si el servidor corre en tu PC, o la dirección de la PC que lo aloja.
3. Pulsá **Jugar**. Comprueba la publicación, prepara Java/Minecraft/Fabric, sincroniza los archivos y conecta al servidor.

La instancia se guarda en `%LOCALAPPDATA%\VanillaLauncher`. El launcher permite elegir RAM y procesadores; el valor inicial de RAM es **8192 MB** y la CPU usa el **80 %** de los procesadores disponibles. **Abrir carpeta** abre la instancia y **Ver registro** muestra el diagnóstico.

**Actualizar** prepara el cliente sin abrir el juego. **Reparar** vuelve a comprobar y reparar archivos administrados. Ambos verifican hashes; Jugar también sincroniza el pack. Los archivos que ya coinciden se conservan. Las partidas, capturas y archivos personales quedan dentro de la instancia.

## Horizonte e imagen

- **Distant Horizons**, en ambos lados, permite enviar al cliente terreno lejano simplificado. El radio configurado es **256 chunks / 4096 bloques**, además del terreno cercano normal.
- Los LOD se generan y descargan progresivamente. La distancia elegida no significa que un mundo nuevo tenga todo su horizonte calculado al primer segundo; los datos se guardan para próximas sesiones.
- **Iris + Sodium + Complementary Reimagined** proporcionan iluminación, agua y nubes. El perfil de rendimiento usa sombras a 128 bloques y reflejos de bloques más livianos. Podés ajustar el perfil desde las opciones de shaders de Minecraft.
- La distancia de detalle completo y la distancia de Distant Horizons son ajustes diferentes. Aumentar solo los chunks normales exige mucho más trabajo al servidor.
- Las capturas y el reel son una referencia estética: su semilla, construcciones, cámara y ajustes originales no estaban disponibles.

## Rendimiento

El cliente suma ImmediatelyFast para agrupar trabajo de renderizado y Entity Culling para omitir entidades ocultas. Lithium optimiza la lógica del juego y FerriteCore reduce el uso de memoria en ambos lados. El servidor usa Noisium para la generación de terreno y Chunky para preparar zonas antes de explorarlas.

Distant Horizons usa tres hilos con un presupuesto del 65 % por hilo. El servidor limita simultáneamente las solicitudes de generación y sincronización para reducir la competencia con los ticks. El radio visible sigue configurado en 256 chunks. La carga del horizonte nuevo es progresiva.

Para preparar terreno en el servidor, el comando `chunky start minecraft:overworld square 0 0 512` genera los chunks de un cuadrado de radio 512 bloques alrededor del origen. Se puede consultar con `chunky progress` y pausar con `chunky pause`. Programá estas tareas cuando el servidor esté vacío. La generación y sincronización del horizonte de Distant Horizons sigue su propio proceso. [Comandos de Chunky](https://github.com/pop4959/Chunky/wiki/Commands)

## Música y letras

**LyricsPlus** toma la música del reproductor del escritorio y busca letras sincronizadas en LRCLIB. El modo de letras cinematográficas se activa desde la opción **3D** de LyricsPlus.

**Vanilla Epic - Letras y Vuelo** dibuja los versos en negrita con degradados y contorno. Cada verso entra con un desplazamiento y un fundido de 340 ms. Después conserva su posición y tamaño en pantalla hasta el cambio de verso, también al girar o volar. Las líneas largas se ajustan al ancho de la pantalla. El módulo usa las interfaces públicas de LyricsPlus para leer la música y los versos. Su código está en `updater/visuals/`.

Reproducí música en Spotify, YouTube Music u otro reproductor compatible con los controles multimedia de Windows. En Minecraft:

| Tecla inicial | Acción |
| --- | --- |
| Flecha abajo | Ajustes de LyricsPlus |
| Flecha arriba | Mostrar u ocultar HUD |
| Flechas izquierda / derecha | Pista anterior / siguiente |
| Barra invertida | Reproducir o pausar |

Las teclas se pueden cambiar en Controles. La letra depende de que el reproductor publique la canción y de que LRCLIB tenga esa versión de la canción.

## Vuelo con élitros

El personaje se inclina al cambiar de dirección y las alas se abren y flexionan durante el planeo. Al despegar en primera persona, la cámara pasa a la vista trasera. Vuelve a primera persona cuando termina el planeo. Si cambiás de vista con **F5**, tu elección se mantiene durante ese vuelo. Podés desactivar el cambio automático con `autoThirdPersonOnGlide=false` en `config/vanilla-epic-visuals.properties`.

El módulo aplica estas animaciones en el cliente. Los controles y la física de Minecraft se conservan.

## Actualizaciones

El origen es [Notatum/MC-Vanilla-Epic](https://github.com/Notatum/MC-Vanilla-Epic). El launcher fija el commit de la publicación para descargar manifiestos y motor de una misma revisión. Verifica SHA-256 antes de aplicar archivos y conserva una copia de los mods reemplazados. Una descarga fallida revierte los cambios de mods de esa operación.

El mismo EXE puede actualizar su motor y, cuando se publique una versión mayor del launcher, sustituir su ejecutable después de cerrar la versión anterior. Se conserva `.previous`. Distant Horizons tiene desactivado su actualizador independiente para mantener la combinación probada del pack.

Los mods, shaders y archivos de Minecraft se descargan desde los servidores originales de sus autores. Este repositorio contiene manifiestos, ajustes y código del launcher; no incluye mundos ni datos de jugadores.

## Componentes y versiones

Los identificadores de versión, URLs y hashes exactos están en [pack.json](pack.json). Las dependencias se fijan por compatibilidad; no se elige de forma automática cualquier versión nueva de un mod al jugar.

| Componente | Versión |
| --- | --- |
| Minecraft / Fabric | 1.21.1 / 0.20.1 |
| Epic Terrain | 0.1.4 |
| Streams Reflowing | 2.17.5 |
| WorldgenFeatureFix | 1.0.1 |
| Fabric API | 0.116.18+1.21.1 |
| Distant Horizons | 3.3.2 |
| Sodium / Iris | 0.8.13 / 1.8.14-beta.1 |
| Complementary Reimagined | r5.6.1 |
| ImmediatelyFast / Entity Culling | 1.6.15 / 1.12.2 |
| Lithium / FerriteCore | 0.15.4 / 7.0.3 |
| Noisium / Chunky | 2.3.0 / 1.4.23 |
| LyricsPlus | 3.0.0 |
| Vanilla Epic - Letras y Vuelo | 1.1.0 |

Epic Terrain anuncia hasta 1.21.4, pero la combinación probada con Streams en NeoForge 1.21.4 falla en FlowingFluidMixin. El archivo de LyricsPlus para esta rama también declara un límite real de 1.21.1 en sus metadatos. Se conserva Minecraft 1.21.1 para esta combinación.

## Fuentes de los componentes

[Epic Terrain](https://modrinth.com/datapack/epicterrain), [Streams Reflowing](https://modrinth.com/mod/streams-reflowing), [WorldgenFeatureFix](https://modrinth.com/mod/worldgenfeaturefix), [Fabric API](https://modrinth.com/mod/fabric-api), [Distant Horizons](https://modrinth.com/mod/distanthorizons), [Sodium](https://modrinth.com/mod/sodium), [Iris](https://modrinth.com/mod/iris), [Complementary Reimagined](https://modrinth.com/shader/complementary-reimagined) y [LyricsPlus](https://modrinth.com/mod/lyrics).

[ImmediatelyFast](https://modrinth.com/mod/immediatelyfast), [Entity Culling](https://modrinth.com/mod/entityculling), [Lithium](https://modrinth.com/mod/lithium), [FerriteCore](https://modrinth.com/mod/ferrite-core), [Noisium](https://modrinth.com/mod/noisium/version/4sGQgiu2) y [Chunky](https://modrinth.com/mod/chunky).

Cada componente conserva la licencia y autoría de su proyecto. Los JAR/ZIP de terceros se obtienen por sus URLs oficiales, sin volver a alojarlos en este repositorio.

## Código del launcher

Las fuentes están en `updater/launcher/Launcher-Ui.cs`, `Launcher-Engine.ps1`, `Launcher-Update.ps1` y `AssetStore.cs`; la sincronización está en `updater/client/Actualizar-Vanilla-Cliente.ps1`. El EXE usa .NET Framework de Windows, sin un navegador incorporado. Los perfiles del juego se construyen a partir de los metadatos originales de Mojang y Fabric.

Proyecto de la comunidad, sin afiliación con Mojang, Microsoft ni los autores de los mods.
