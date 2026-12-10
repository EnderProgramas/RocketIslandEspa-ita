# Rocket Island Studio

Proyecto Gradle para editar y reconstruir la APK de instalación directa de Rocket Island 1.2.3. El proyecto usa el motor compilado de la APK y permite editar el manifiesto, los recursos, el código Smali y parámetros nativos que ya se hayan localizado. El código fuente C++ original no está incluido en la APK.

## Abrir y compilar

1. En Android Studio, abre la carpeta `Rocket-Island-Studio` con **File → Open**. Usa su JDK integrado para Gradle.
2. En la ventana **Gradle**, dentro de **Rocket Island**, ejecuta `prepararEdicion` para extraer `desmontado/`. También puedes ejecutar `construirMod` directamente, que prepara la carpeta si hace falta.
3. Haz tus cambios y ejecuta `construirMod`. La APK firmada aparece en `build/outputs/apk/Rocket-Island-Laboratorio.apk`.

En la terminal de Windows también puedes ejecutar `.\gradlew.bat construirMod`. La primera ejecución del Wrapper descarga Gradle y comprueba su huella.

En este equipo las rutas de Apktool y las herramientas de Android ya están preparadas. Para mover el proyecto, copia `local.properties.example` como `local.properties` y actualiza las rutas. Necesitas Java 17 o superior, Apktool 3.0.3 y las herramientas de compilación de Android que proporcionan `zipalign` y `apksigner`. Conserva la clave local usada para la APK anterior si quieres instalar una compilación encima de aquella y conservar la partida. La clave y la contraseña se configuran fuera del proyecto.

## Primer cambio de jugabilidad

`gameplay.properties` fija el tiempo con el que empieza el **modo Acción**. La compilación de ejemplo empieza con **120 segundos**. El original usa **60**. El valor se puede cambiar entre 15 y 300 antes de compilar. El modo Casual sigue con sus reglas sin límite de tiempo.

El valor sale de `Difficulty::setMode` y el constructor de `GameScene` lo copia a su temporizador. El proceso comprueba la identidad de `libmain.so` y el valor anterior antes de cambiarlo. El binario editado se escribe en una copia temporal. Si quieres trabajar directamente sobre el motor, usa `60` en la configuración para que la tarea omita este parche.

La comparación en el emulador de Android 11 mostró 60 segundos al empezar el modo Acción en la APK base y 120 segundos en la compilación del proyecto. También se verificó que la APK del proyecto se instala encima de la base con la misma firma.

## Dónde hacer otros cambios

| Qué quieres cambiar | Dónde trabajar |
| --- | --- |
| Texto, gráficos o sonido | `desmontado/assets/`. Para mantener tus variantes aparte, pon sustituciones en `overrides/assets/` siguiendo la misma ruta relativa. |
| Sprites y temas | `assets/images/`. Cada atlas tiene un PNG y un XML que asigna los recortes. Revisa la versión normal y la variante `-hd`. Conserva las dimensiones del PNG al sustituirlo. |
| Permisos y pantallas de Android | `desmontado/AndroidManifest.xml` y `desmontado/smali/`. |
| Reglas de partida sin parámetro disponible | `desmontado/lib/armeabi-v7a/libmain.so`. Ahí están símbolos como `GameScene`, `Difficulty`, `HudLayer` y `GameConfig`. Cada cambio nuevo requiere localizar su lógica y probarla en partida. |

Esta compilación comparte identificador de paquete y firma con la APK de instalación directa. Sigue necesitando un dispositivo capaz de ejecutar aplicaciones ARM de 32 bits.

## Rocket Island Fantasy Spain

Ejecuta `construirFantasy` en Android Studio para generar `build/outputs/apk/Rocket-Island-Fantasy-Spain.apk`. Esta APK reúne los cuatro mapas y se instala tocando el archivo en Android.

| Isla | Comando de Gradle | Rasgo del tablero |
| --- | --- | --- |
| Ría de Latón, Bilbao | `construirFantasy -Pisla=puerto` | Dos grupos avanzados separados por una franja baja. |
| Caldera de Cobre, La Palma | `construirFantasy -Pisla=caldera` | Casillas avanzadas en el interior y espacio para crecer alrededor. |
| Paso de Hielo, Ordesa | `construirFantasy -Pisla=hielo` | Grupos avanzados repartidos a ambos lados de la franja baja. |
| Hemiciclo de Vapor, Madrid | `construirFantasy -Pisla=congreso` | El suelo del Congreso sustituye al mar, con escaños y cohetes de bronce. |

En **Campaña**, lanza un cohete en cada mapa y usa **Mapas** para regresar al selector y abrir el siguiente capítulo. En **Juego libre**, los cuatro mapas están disponibles desde el inicio. Cada mapa conserva su propio guardado. Los argumentos de la tabla permiten también compilar una edición individual para depuración.

- `fantasy/guion.properties` contiene las portadas editables de 1492 y del futuro. Las imágenes y el texto se reúnen al compilar.
- `fantasy/dialogos.properties` contiene las réplicas por mapa. En **Campaña**, después de elegir un capítulo se muestran sus cuatro portadas y la conversación con retratos. **Juego libre** abre directamente el menú de la partida.
- `fantasy/islas.properties` configura el nombre, el color del agua y los estados iniciales de las 24 casillas en filas de 4, 5, 6, 5 y 4.
- `fantasy/art/` contiene la placa del título, los Reyes Católicos en el menú, el invernadero, el grabado, los paisajes, el Congreso y el cohete león. El compilador los inserta en las versiones normal y HD de los atlas.
- `fantasy/himno.ogg` contiene [Himno de España [Shittyflute], de Nacho Pistacho](https://www.youtube.com/watch?v=YeMhMTcQCRo), en Ogg Vorbis. La pantalla principal lo reproduce en bucle. Los efectos y las pistas de partida del motor siguen en `desmontado/assets/sounds/`.

Se conservan los dos modos del motor. Cuenta atrás es el modo Acción y Planificación es el modo Casual. El tutorial conserva sus casillas propias y puede aparecer antes del tablero del mapa en la primera partida.

Para compilar Fantasy en otro equipo también se necesita el `android.jar` de la plataforma SDK 36 y un JDK con `javac` y `jar`. La actividad que muestra las portadas está en `fantasy/StoryActivity.java`.

### Último punto de trabajo · 24 de noviembre de 2026

La última APK firmada se archiva en `entregas/Rocket-Island-Fantasy-Spain.apk`. Reúne los cuatro mapas, con campaña, juego libre y la versión de Nacho Pistacho en bucle en el menú principal. El código, los gráficos, la música y los diálogos de esa compilación están en `fantasy/`.

Se comprobó en el emulador el acceso a los cuatro tableros desde la app unificada. Tras el último ajuste, se verificaron la firma, la instalación y que Bilbao escribe su perfil en su propia carpeta. Quedan pendientes un recorrido completo de campaña con lanzamientos reales y la prueba de la APK unificada en el Redmi Note 15 Pro.

Para reanudar, abre esta carpeta en Android Studio. La tarea `construirFantasy` genera otra APK sin reemplazar la copia de `entregas/`. En este equipo, `local.properties` conserva las rutas de compilación y firma.
