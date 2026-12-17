# Rocket Island Fantasy Spain

La edición 2.0 se juega en horizontal en Android 6 o posterior. [Descargar la APK firmada](entregas/Rocket-Island-Fantasy-Spain.apk). Funciona sin conexión. Todo el recorrido usa una sola actividad de Android, desde el menú de los Reyes Católicos hasta los almacenes lunares. La APK de esta edición no carga bibliotecas nativas ni depende del juego clásico instalado.

## Cómo jugar

Toca una casilla y, en el siguiente turno, arrastra por dos vecinas de la misma altura. El contador aumenta con cada grupo válido. Puedes añadir una casilla si toca cualquiera de las que ya has seleccionado. Suelta el dedo para confirmar. Un grupo incompleto no gasta turno. El nivel 5 es un cohete listo para salir. Cada cohete lanzado lleva una carga a la Luna y deja una casilla de nivel 0.

Los grupos largos puntúan más. Si no queda un grupo del tamaño que pide el contador, vuelves a uno. En Campaña y Planificación también pierdes terreno por el vórtice. Al reunir al menos tres casillas puede aparecer un premio. **V** recupera terreno o concede un escudo, **+** eleva las casillas vecinas, **T** añade doce segundos y **1** reinicia la cadena sin perder terreno.

## Campaña

Cada mapa abre una edición de la Gaceta y una conversación. Puedes saltar directamente al tablero. El objetivo principal abre el siguiente capítulo. Cumplir también el reto de oro deja una estrella en el distrito lunar. En la pausa puedes consultar el reto, reiniciar o guardar y salir.

| Destino | Meta | Amenaza | Medalla de oro |
| --- | --- | --- | --- |
| Ría de Latón, Bilbao | 3 envíos en 30 turnos | Meteorito | Mantener una ruta de terreno entre las dos marcas doradas |
| Caldera de Cobre, La Palma | 4 en 34 | Lava | Lanzar desde una de las dos casillas centrales |
| Paso de Hielo, Ordesa | 5 en 38 | Grieta | Elevar tres casillas de la fila central en el mismo turno |
| Hemiciclo de Vapor, Madrid | 6 en 42 | Raíces | Lanzar al menos tres leones a la vez |

La superficie lunar muestra el envío de la partida y los totales por destino. Cada distrito tiene un espacio limitado para mostrar cajas y naves. El número incluye toda la carga, incluso la que supera la meta. Los almacenes de Juego libre y Campaña se consultan por separado.

## Juego libre

- **Cuenta atrás** empieza con el tiempo configurado en `gameplay.properties`. Cada cohete añade cuatro segundos.
- **Planificación** no tiene reloj. La partida termina al perder el terreno.
- **Práctica** permite experimentar sin reloj, desastres ni vórtice.
- **Reto diario** comparte tablero y secuencia de amenazas para la misma fecha local y los mismos movimientos. Se puede volver a intentar.
- **Laboratorio** permite activar meteorito, lava o grieta en cualquier mapa. La sesión de laboratorio no se reanuda al salir.

El juego guarda después de cada movimiento. Al cambiar de aplicación se pone en pausa. La primera apertura de la edición 2.0 conserva los capítulos consecutivos que ya registraban lanzamientos en la versión anterior. Los perfiles antiguos mezclaban juego libre y campaña. Sus partidas en curso, puntos y recuentos históricos no se convierten al formato nuevo.

## Proyecto de Android Studio

Abre la raíz que contiene `settings.gradle`. Usa un JDK 21 o posterior. Configura en `local.properties` las rutas descritas en `local.properties.example` para el SDK de Android 36, las herramientas de compilación y tu clave local de firma. Mantén fuera de Git las credenciales y la clave privada. Actualizar una instalación existente requiere la misma firma.

En Windows ejecuta ` .\gradlew.bat probarFantasy construirFantasy ` desde la raíz. La salida queda en `build/outputs/apk/Rocket-Island-Fantasy-Spain.apk`. Las tareas también aparecen en Gradle. `probarFantasy` comprueba grupos, estados, guardado, modos, repetibilidad y dos soluciones con oro para cada tablero. Imprime los índices de las casillas, del 0 al 23 por filas de izquierda a derecha. Un asterisco indica un lanzamiento.

- `fantasy/vapor/Board.java` contiene las reglas y el estado de las 24 casillas.
- `fantasy/vapor/FlightDeck.java` dibuja el tablero, las conversaciones y la colonia. La misma función dibuja cada cohete en tierra, en vuelo y al aterrizar.
- `fantasy/vapor/StoryActivity.java` gestiona el ciclo de vida, la música, los efectos y la importación de capítulos.
- `fantasy/PrepareFantasy.java` prepara las ilustraciones y los sonidos. La tarea `arteFantasy` genera los recursos de la edición integrada.
- `fantasy/islas.properties`, `guion.properties` y `dialogos.properties` contienen los tableros, las portadas, los partes y las conversaciones.
- El [himno de Nacho Pistacho](https://www.youtube.com/watch?v=YeMhMTcQCRo) suena solo en el menú principal. La Marcha del Huerto acompaña las partidas.

## Edición anterior

Las tareas `construirMod` y `construirClasico` se conservan para comparar el motor ARM antiguo. Requieren Apktool y los archivos de la edición anterior. No intervienen en la APK integrada.
