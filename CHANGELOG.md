# Changelog

## Unreleased

### Pincel VDM: relieve con voladizos

- **`/komaedit pincel vdm <nombre> [radio] [fuerza] [paleta]`**: cornisas, arcos, peñascos y bocas de cueva de un clic, en el suelo, en paredes y en techos. El clic derecho saca la forma y el izquierdo la hunde; F la gira 90°.
- **`-f`, Fundir:** une la forma al terreno con una mezcla laplaciana, sin costura ni zonas borrosas.
- **Ocho formas de serie y los EXR del servidor** (Blender, ZBrush) en `config/komaedit/vdm/`.
- **Studio:** Estampar relieve tiene **Voladizos**, con miniaturas de las formas y de los EXR del servidor.
- Permiso nuevo: `komaedit.build.brush.vdm`, en el paquete intermedio.

### Degradados según la forma de la superficie

- **`/komaedit texture normal <máscara> <paleta> [dirección] [radio] [intervalo]`**: el color sale de hacia dónde mira cada cara, también techos y voladizos. Hacia la dirección (`up` de serie), el primer bloque de la paleta; al revés, el último.
- **`/komaedit texture curvature … -media`**: curvatura media de verdad. Lo llano se queda en el centro de la paleta con cualquier inclinación, así que en un terreno ya no salen las franjas de cada escalón. Sin `-media`, `curvature` sigue igual que antes.
- Las dos se combinan en `advanced`: `Normal(Direction, Radius, Interval)` y `Curvature(…, Mean:true)`.
- **Pincel de pintura, `/komaedit pintar` y Studio:** dos modos nuevos, **Orientación** (`orientacion`, con `-l dirección` y `-a grados..grados`) y **Curvatura** (`curvatura`). `-r` dice cuántos bloques alrededor cuentan.

## 2.1.0 (estable, 2026-12-23)

### Auditoría con un servidor de verdad

La primera que se prueba en marcha: un servidor con WorldEdit y jugadores simulados que ejecutan las órdenes de la documentación, comparan el mundo antes y después y lo deshacen con `//undo`. Casi todos los arreglos llevan su prueba.

- **Lo grave:**
  - `/komaedit hotbar import` con un código manipulado (150 letras, cabe en el chat) **tumbaba el servidor**, y bastaba el permiso de las barras. Los datos con más de 128 niveles anidados se rechazan.
  - Una dirección con miles de paréntesis o de signos (`place Cl -k ((((…`), o solo pedir su autocompletado, también lo tumbaba; hacía falta un cliente modificado. Las direcciones tienen tope, y ninguna orden de `/komaedit` ni sus sugerencias puede ya parar el servidor por estar demasiado anidada.
  - **Un plano importado podía traer carteles que ejecutan órdenes al pulsarlos**, o generadores: el saneado se fiaba del tipo que declaraba el archivo. Ahora manda el bloque que hay en cada posición.
  - **Pegar con vista previa, con el fantasma o con cualquier edición grande sobre hierba dejaba huecos** y `//undo` no devolvía las plantas: los vecinos se avisaban a mitad de la obra. Ahora se avisan al final, como en WorldEdit, con el mismo presupuesto por tick.
  - Aceptar una receta compartida con el nombre de un parámetro demasiado largo **expulsaba al jugador cada vez que entraba**, hasta borrar el archivo a mano. No entra, y la que ya estuviera guardada se salta.
  - Un trabajo con el nombre muy largo (sombrear con un degradado de nueve pasos, `pincel stamp` con ocho planos) expulsaba a quien lo lanzaba. El nombre se recorta.
  - El juego se cerraba si te expulsaban (o se paraba el servidor) con el menú circular de barras abierto.
- **Parones y memoria:**
  - `sel encapsulate` con parte de la zona sin cargar paraba el servidor (26 s con 1000×1000 columnas). Ahora lee por tramos, con barra de progreso y `/komaedit cancel`; en ese caso no valen las máscaras de bioma ni `#current`.
  - `flowline -s` cargaba un chunk tras otro siguiendo el suelo. La línea acaba donde acaban los chunks cargados, y el chat lo dice.
  - `sel complement -s` entre dos zonas muy separadas tardaba hasta 25 s. Los chunks sin cargar se saltan enteros.
  - Los biomas, `flowfield`, `loft`, los tubos muy anchos y un `//expand` enorme sobre un lazo miraban el límite después de calcularlo todo, y podían agotar la memoria. Lo miran antes o en cuanto se pasa, y `/komaedit cancel` los para. Los biomas tienen un máximo de 16 000 000 de celdas aunque no tengas límite.
  - El lazo paraba el servidor hasta 200 ms seguidos en selecciones grandes. Trabaja a trozos cortos y selecciona lo mismo.
  - Aceptar un paquete con sellos, listarlos o capturar uno grande lejos de los jugadores ya no para el servidor.
  - Importar un esquema con miles de bloques que faltan tardaba de 8 s a dos minutos; tarda menos de 1 s. La lista enseña los primeros 40 cambios y cuántos más hay.
  - `blueprint export seleccion`, `paste` y `rebuild portapapeles` copiaban o giraban todo antes de decir que no cabía. Lo dicen antes.
  - Los clics de pincel y las acciones con displays tienen un tope por jugador: a mano no se llega, y un cliente modificado ya no puede saturar el servidor con ellos.
- **Cambiar de dimensión:**
  - El degradado de selección, «Pintar selección» y un cálculo que acababa justo al cruzar un portal usaban la dimensión nueva. Los dos primeros siguen en la suya; el cálculo se descarta y lo dice.
  - Retirar o actualizar una instancia del Studio desde otra dimensión borraba allí lo que coincidiera y olvidaba la de verdad. Cada instancia recuerda su dimensión; las guardadas antes se siguen leyendo y avisan una vez si sus bloques no están donde estás.
  - Los puntos de los pinceles, la separación de «Estampar» y lo agarrado con la supervarita no pasan de una dimensión a otra.
  - Con `//world` puesto, KomaEdit leía una dimensión y escribía en la otra. Trabaja siempre donde estás; `//world` solo cuenta para las órdenes de WorldEdit.
- **Datos que se perdían:**
  - La barra guardada se pisaba con lo que llevaras en supervivencia, tras morir o tras un `/clear`. Solo se guarda sola la que pusiste entera en creativo y sigues llevando.
  - `notes.json`, `views.json` o las referencias dañadas se perdían con el siguiente cambio. Se apartan como `*.broken-N.json`.
  - Un cofre o un cartel colocado con el gizmo sobre otro igual se quedaba con el contenido de antes. Se coloca con lo suyo dentro.
  - Los displays montados en otra entidad no volvían con `//undo` ni se podían duplicar. Vuelven montados, y deshacer «Agrupar» quita el grupo.
  - Exportar un `.krecipe` pisaba el de otro jugador e importarlo pisaba tu receta. Con el nombre ocupado se usa otro (`casa_2`) y el chat lo dice; se exporta la receta que se ve, aunque no esté guardada.
  - Si un sello falla a medio guardar, el que había se queda como estaba.
  - Cortar (Ctrl+X) una selección que no se puede borrar ya no cambia el portapapeles.
  - Si algún chunk se descargaba antes de acabar un cambio de bioma, se quedaba sin `//undo`. Se deshace entero con uno solo.
- **Resultado equivocado:**
  - Los marcos y cuadros de un esquema importado aparecían lejos de su sitio. Salen donde estaban; los planos importados antes hay que volver a importarlos.
  - `roof -h` en cono, aguja y otros tejados altos sobre plantas pequeñas bajaba el alero hasta el suelo y lo sustituía. Sin `-r` nada se pisa. `roof spire -lados 4` cubre las plantas alargadas y caben tejados de 512×512.
  - Las piezas de `-w` que asoman de tubos, `loft`, `place`, `array` y `scatter` sustituían el suelo o la pared de al lado. Solo se ponen donde hay aire; al repetir la figura encima con otro material, esas se quedan como estaban.
  - Envejecer cortaba por la mitad plantas dobles, cañas, enredaderas y cadenas, y bajo el agua dejaba bolsas de aire. Ya no.
  - `flowfield` daba pocas líneas o ninguna en selecciones finas o en diagonal, y se saltaba columnas en las inclinadas. Salen todas.
  - La trenza y la red (`engine:exact`) empalman en los recorridos cerrados, y el puente arqueado en curva sale sin huecos.
  - Aplanar con un sello toca también las columnas de su gris neutro. Capturar uno en el Nether guarda el suelo de la caverna, no el techo; `/komaedit cancel` para la captura, y capturar no corta lo que tuvieras calculando.
  - `pincel place Clipboard -p` acepta copias que no son una caja, y las paletas largas viajan enteras en un código o un paquete.
  - La supervarita conserva el alto y los radios al retomar un cilindro o un elipsoide.
  - El pincel de pintura se para en el límite hasta que sueltas y vuelves a pulsar, y dos toques seguidos no se unen con una línea (con el mod actualizado en el cliente).
  - La velocidad de vuelo vuelve a ponerse al reaparecer y se quita al perder el permiso.
  - Una comba que no es un número, un ruido con el mínimo mayor que el máximo y la «cumbre a Y -Infinity» de un terreno que no cambia nada: los dos primeros avisan y la última ya no sale.
- **Permisos y vista previa:**
  - `place "Cl"`, `array` y `scatter` con la estructura entre comillas no pedían `komaedit.clipboard`. Lo piden siempre.
  - Al compartir sellos cuentan sus permisos de administrar, de tope y el del pincel de relieve.
  - `palette place` y los carteles de `retocar encerar` respetan `-v` y «previsualizar siempre»; el cobre y los carteles se deshacen con un solo `//undo`.
- **Studio y cliente:**
  - Al cambiar de servidor podía seguir en pantalla lo del anterior: contornos, regla, notas, planos, permisos. Se limpia todo de una vez.
  - Con el nombre de un sello a medio escribir, **Guardar preset** capturaba un sello. Guarda el preset.
  - En el historial del mundo, la fila pulsada queda como lo último hecho, y un doble clic hace lo mismo que uno.
  - El ojo de vista previa de las figuras cuenta también con **Colocar con gizmo** en «Con -v» o en «Nunca» (hace falta el mod nuevo en los dos lados).
  - **Colocar plano** coloca el elegido aunque el filtro lo esconda, y **Volver** conserva el sitio si el servidor no deja el salto.
  - Los textos que empiezan por `-` o acaban en `\` se escriben tal cual.
  - Mover un display con las flechas y elegir otro enseguida ya no pierde el movimiento.
  - Mayús o Ctrl con «Agacharse» o «Correr» en **Alternar** ya no te dejan agachado o corriendo.
  - **Valores de serie** y **Hecho** caben siempre en los ajustes, y la lista de 17 a 30 puntos, en su tarjeta.
  - Pintar por altura avisa si falta una de las dos, y un ajuste mal escrito que no se ve ya no bloquea su tarjeta.
  - Un tirón del servidor ya no cancela la subida de un esquema.
- **Para desarrollar:** `./gradlew runServer` arranca. Fuera el código del antiguo pincel de figuras, que no se podía usar, y un cambio obligatorio al dibujado de Minecraft que ya no servía.
- **Lo que cuesta:** avisar a los vecinos al final alarga las ediciones grandes entre un 3 y un 5 % (320 000 bloques: de 212 a 219 ticks).
- **Sin probar dentro del cliente de Minecraft:** lo del Studio, el ratón y el menú de barras va solo con pruebas automáticas.

### Auditoría del cliente y de lo que ve el jugador

Repaso del Studio etapa por etapa y tarjeta por tarjeta con las maquetas reales (854×480 con GUI 2, 1080p con GUI 4, 3 y 2, en español e inglés), del dibujo en el mundo, la entrada, el ciclo de vida del cliente, los idiomas, los mensajes y la ayuda. Cada arreglo lleva su prueba.

- **Nada se corta en el Studio** (lo que dejó el #97): una fila reparte su ancho entre la etiqueta y su valor (en ‹ valor ›, según la opción más larga, así las flechas no se mueven) y, si no caben juntos, pasa a **dos líneas** con la etiqueta arriba: «Nivel del agua ‹ Arriba del todo ›», «Muros y hastiales · El de los muros», «Paso al mover», «Pendiente del primer tramo», «Fuente ‹ Sans (Lato Bold) ›», «A lo largo ‹ La de cada relieve ›»… Igual las filas numéricas, las de bloque y los interruptores en compacto. El centro de la simetría, «elige un plano» y los biomas que faltan van en las líneas que haga falta; la descripción de la figura, entera. `StudioTextsFitTest` recorre cada tarjeta y etapa a los cuatro tamaños en los dos idiomas sin admitir ningún «…» (52 cortados en español y 34 en inglés antes).
- **Redimensionar la ventana con el Studio abierto** ya no lo deja sin responder: Minecraft rehace la pantalla con cada cambio de tamaño y cada vez se mandaban la captura de trayectoria y la receta, hasta agotar el freno de los botones del servidor («Vas demasiado deprisa»). La pantalla de vistas pedía el catálogo igual. Al volver al Studio desde Referencias se abre otra vez (con su captura de trayectoria).
- **Mensajes sin textos de Java** (lo que dejó el #95): `FailureReason` es el motivo común de las órdenes y de los ~24 servicios que decían «mensaje o nombre de la clase» (la cola, la vista previa, el fantasma, los pinceles, los planos, compartir, las capacidades —«Error: NullPointerException»—, el terreno, las imágenes…). Lo inesperado: «Fallo inesperado de KomaEdit: avisa a un admin» y el detalle al registro; el límite de WorldEdit con su número y cómo subirlo. Un esquema dañado de la carpeta de WorldEdit (`Schematic(N:…)`, `place Schematic`) lo dice así, sin «Not in GZIP format».
- **Plurales:** «Falta 1 punto», «Construir · falta 1 punto», «1 punto», «1 bloque», «1 cambio», «1 elegido» (antes «Faltan 1 puntos»…).
- **Estados vacíos:** la Trayectoria sin puntos dice cómo se pone el primero también en compacto; la biblioteca de Planos vacía ya no pide elegir de una cuadrícula que no hay.
- **Ayuda:** cada entrada de `/komaedit help` existe en el árbol real de órdenes (prueba nueva) y la lista de temas de la documentación tiene los 34 (faltaban siete y se repetían cinco).
- **Idiomas:** prueba de que ninguna clave sobra y de que cada plural tiene su singular en los dos idiomas.
- **Memoria del cliente:** las miniaturas del Studio tienen tope (las de las variaciones, por material, crecían sin límite).
- Maquetas del antes y el después en `docs/renders/auditoria_cliente/` (`KOMAEDIT_CLIENT_AUDIT_RENDER=<carpeta>`). Las del Studio de la documentación siguen iguales píxel a píxel.
- Nada probado aún dentro de Minecraft.

### Auditoría del servidor: hilos, rendimiento, memoria y ciclo de vida

Repaso entero de lo que corre en otros hilos, lo que cuesta cada tick, lo que se queda en memoria y lo que pasa al arrancar y parar. Cada arreglo lleva su prueba.

- **Lo grave:**
  - Salir del juego mientras se colocaba tu edición podía **tumbar el servidor**: Fabric avisa de la desconexión desde el hilo de red y KomaEdit cerraba ahí la edición a la vez que el tick la seguía colocando. Todo lo de quien se va corre ahora en el hilo del servidor y, al parar, antes de guardar los mundos.
  - Cambiar de dimensión mientras se calculaba un tubo, una figura, un generador, un texto o una imagen la colocaba en la dimensión nueva con las coordenadas de la anterior. Ahora se descarta con un aviso, igual que el **[Construir]** pendiente.
  - Mirar al horizonte con un pincel de colocación en la mano (o pintando) cargaba y generaba los chunks de más allá de la distancia de visión cada pocos ticks. El rayo se para ahora en el primer chunk sin cargar.
  - Con un `//rotate` pendiente, cada clic del pincel de colocación (y `place`, kitbash, doblar, el pegado del editor) copiaba el portapapeles entero antes de mirar si cabía. El tamaño se mira antes.
  - `Schematic(N:…)` leía, descomprimía y recorría del disco hasta 32 archivos en cada clic. Ahora se hace una vez por archivo.
  - La lectura de una selección más grande que la distancia de visión cargaba y soltaba sus chunks una vez por capa, y podía cargar 32 de golpe. Ahora va chunk a chunk.
  - Los sellos propios borrados (y los usados de detalle en cordilleras, costas y valles) se quedaban en memoria para siempre, de 1 a 4 MB cada uno.
- **Varios constructores a la vez:**
  - Lo ligero (fantasma, pinceles, pintura, lazos, vista previa) va por turnos: el fantasma de un objeto enorme dejaba sin tiempo a los pinceles de los demás.
  - Una edición pequeña (hasta 50 000 bloques) no espera detrás de las enormes.
  - Con el motor de cálculo ocupado, un pincel arrastrado llenaba su cola de cálculos ya cancelados y todos recibían «ocupado».
  - Comprobar la zona al confirmar una vista previa sale del presupuesto del tick.
  - La pintura rápida y el pincel de pintura vacían lo escrito tick a tick: lo pintado aparece mientras se pinta, sin el tirón al soltar.
- **Datos y paradas:**
  - Un sello capturado podía quedarse a medio guardar (el PNG sin su JSON, y sin autor) si hacías otro clic mientras se guardaba.
  - Escalar o girar el portapapeles ya no pisa un `//copy` hecho mientras calculaba.
  - Al parar, la cola, la pintura y los biomas se cierran antes de guardar el mundo, y lo que acaba de calcularse ya no se coloca desde otro hilo.
  - Las paletas, ruidos, selecciones y presets leídos se olvidan al irse el jugador y al cerrar el mundo.
  - La máscara `#near` de un pincel o de `//gmask` ya no guarda hasta un millón de respuestas (unos 70 MB) mientras dura.
- **Rendimiento:** la foto del terreno de los pinceles cuesta en la parte de KomaEdit 12,4 ns por bloque en vez de 31,2 (miraba el reloj en cada bloque).
- Nada probado aún dentro de Minecraft.

### Auditoría de las herramientas: que hagan lo que dicen

Repaso entero de figuras, generadores, terreno, pinceles, colocación, gizmo, planos y capacidades contra lo que dicen la ayuda, las tarjetas y la documentación, con los bordes del mundo, coordenadas negativas, giros y volteos. Cada arreglo lleva su prueba.

- **Lo grave:**
  - `build "rings(g:-0.75 …)"` (y cualquier figura por estaciones con hueco negativo) se quedaba en un bucle sin fin que llenaba la memoria del servidor.
  - El terraformado (cráter, restar, río, cañón, erosión) vaciaba columnas por debajo de lo escribible: en un mundo plano quitaba la **bedrock** y abría agujeros al vacío. La bedrock ya no se toca.
  - Bajar el terreno al pie de un **cortado más alto que la zona leída** (pincel de relieve, río, rampa, relieve por la trayectoria) dejaba una muesca con lo de encima colgando. Esas columnas ya no se tocan.
  - `pintar -t` en una selección grande, o el pincel `-t` de radio 32, lanzaba `NullPointerException` sin pintar.
  - `sello capturar` dejaba huecos donde había chunks sin cargar (y leía una columna por tick): ahora los carga.
  - `scatter` y `array -b` tomaban el fondo del mundo (−64, el suelo del Nether) por superficie y colocaban desde dentro de la bedrock.
  - Modelado: fundir o hundir el borde de algo que vuela (copa, puente, alero) pintaba el suelo de debajo con su material; `sculpt set shatter <patrón>` rellenaba las grietas de aire.
  - `noisegen -t` tapaba cada lago con la siguiente entrada de la paleta.
- **Giros y portapapeles:**
  - `place`, `scatter`, `array`, sus pinceles y `place -p` giran raíles, bisagras, mitades de puerta y palancas de techo como el gizmo cuando el giro es de 90° o un volteo (lo que dejó el #96).
  - El portapapeles se usa con su `//rotate` y `//flip` pendientes en `place`/`scatter`/`array Clipboard`, sus pinceles, `ezspline structure`, `bend`, kitbash y el pegado del editor, como en `paste`.
  - `R:` (`Cl`, `Sc`, `Bp`) y `-c` giran en el sentido de `//rotate` (positivo, de este a sur), como `-revolver`, el pincel con `-p`, `pincel stamp -r` y el gizmo; antes iban al revés.
  - `scatter -d forward|left|aim` sigue la mirada (era siempre el este).
  - El centro del portapapeles y de la selección (`place -p` con centro, `scatter -h Active(P:false)`) ya no se mueve un bloque en coordenadas negativas.
- **Figuras y generadores:** `roof cone|spire -h` llega a la altura pedida (salía unos 3 bloques más baja); los árboles del pincel y de varios puntos conservan el rumbo de `-i grados,rumbo`; `scales`, `spiked_scales`, `hexarmor` y `tiles` funcionan con radio 1–4; `smoothblocks` no pone bloques enteros en los huecos cuando el material no tiene losa; `ezsp 2d Strands` no gira salvo con `-t`; `bend -g` negativo acaba con el final del módulo; `noisegen heightmap|terrain` respeta esferas y otras selecciones no cúbicas; la vidriera `-b` no elige coral vivo; `roof … bamboo_stairs` usa tablones de bambú y no la planta; las imágenes en el techo ya no salen en espejo; `texture flow` acepta `-s`.
- **Pinceles y capacidades:** las máscaras de pincel con estado (`-m oak_stairs[half=top]`) van a WorldEdit en vez de ignorar el estado, y `-m a;b` parte por el punto y coma; `pintar` sin Huella pinta el borde de las selecciones grandes con la misma fuerza; `surface … -m … -w` no convierte en piezas lo que protege la máscara; el pincel de selección con Ctrl quita también el aire; Extruir, Encoger y Arrastrar de un solo bloque ya no ofrecen un `//undo` que desharía otra cosa; Retocar no gira media cama ni medio cofre doble; `capability option flyspeed` va de ×0,5 a ×20 (`off`, la normal).
- **Ayuda y documentación:** el ejemplo de `pincel gradient` y la ayuda de `clipboard rotate`; secciones de la vidriera, `surface` y Smoothblocks con sus limitaciones en su sitio; tecla de Planos, fotogramas `k0…k7`/`p1…p6`, figuras que no existían y `#clipboard` en las paletas.
- Renders del antes y el después en `docs/renders/auditoria_herramientas/` (`KOMAEDIT_AUDIT_RENDER=<carpeta>` y `KOMAEDIT_PLACEMENT_RENDER`).
- Nada probado aún dentro de Minecraft.

### Auditoría de seguridad, red y archivos

Repaso entero de lo que llega del cliente (los 24 paquetes), de los archivos que no son nuestros y de lo que el servidor manda al cliente. Cada arreglo lleva su prueba.

- **Servidor:**
  - Una orden de los botones o de la vista previa en vivo que agota la pila al leerse ya no tumba el servidor: se rechaza con «demasiado anidada». Lo mismo al repetirla, al recalcularla o en el pincel de zona.
  - Copiar y cortar por el paquete del editor respetan el límite por edición y solo leen chunks cargados. Cortar pide también `komaedit.build`.
  - Freno para lo pesado del editor (deshacer, copiar, el área mágica…) y para el estado de herramientas del Studio.
  - Las miniaturas de sellos propios no se leen dos veces y tienen tope.
- **Archivos que entran:**
  - El saneado de planos limpia también los objetos que no dicen su cantidad.
  - La paleta corregida se escribe aunque no se junte ninguna entrada.
  - Un `.schem` de una versión más nueva cumple los topes de tamaño, paleta, datos y entidades.
  - El `.schematic` de MCEdit se mide antes de dárselo a WorldEdit.
  - Los PNG de sellos se leen sin descomprimir sus textos.
  - La expresión de `Schematic(N:…)` tiene un tope de trabajo.
  - Un paquete con datos muy anidados se rechaza con mensaje.
  - Un `.schem` que no trae sus bloques no reserva memoria para ellos.
- **Permisos:**
  - Los paquetes del cliente piden acceso a KomaEdit como las órdenes: capacidades, displays, lazo, vistas, barras, pincel y Pegar código.
  - Cada clic de pincel pide el permiso de ese pincel.
  - Con `rootPermissionGrantsAll`, un paquete de permisos ya no da todo; solo `komaedit.use`, como decía la documentación.
- **Cliente** (frente a un servidor malicioso):
  - Las guías de alineación y de simetría rotas no se dibujan.
  - Las vistas previas y los fantasmas a medias tienen tope de memoria y de secciones.
  - Los giros del fantasma solo se recuerdan para estados que existen.
  - Las miniaturas no pedidas, o con un PNG enorme, se ignoran.
  - El código de barras solo va al portapapeles tras pulsar **Exportar**.
  - El cliente guarda como mucho 8 192 notas.
  - Los nombres de descarga `com¹`…`lpt³` se rechazan.
- Documentado: WorldEdit-Fabric concede por su cuenta los nodos que no conoce cuando no hay gestor de permisos (`cheat-mode`, `creative-enable`, operadores de cualquier nivel).

### Auditoría de datos, guardado y deshacer

- **`//undo` con una edición de KomaEdit a medias.** La cola de edición, la reconstrucción y los biomas solo entran en el historial de WorldEdit al acabar. Un `//undo` (o deshacer en el Studio, pensando en la que se coloca) deshacía la edición de antes y, al acabar la nueva, WorldEdit borraba lo que se podía rehacer: la de antes se perdía y el mundo quedaba mezclado. Ahora `//undo`, `//redo`, `/undo`, `/redo` y los botones del Studio esperan y dicen por qué (espera a que acabe o párala con `/komaedit cancel`). Un trazo de pintar abierto se cierra antes, así deshacer quita justo ese trazo.
- **Reconstrucción tras una caída.** Los cofres, barriles y carteles volvían con lo leído al empezar: si alguien sacaba objetos entre la lectura y el vaciado (o una tolva los metía), tras la caída se duplicaban o se perdían. Cada bloque con datos se apunta ahora en `<id>.taken` antes de quitarlo y vuelve con eso.
- **Cancelar una reconstrucción y caerse.** La marca de deshacer se escribía en el hilo de la reconstrucción, que podía estar ordenando la obra de otro jugador; si el servidor se caía entretanto, al arrancar se levantaba la obra que se estaba cancelando. Ahora se escribe al momento.
- **Parar el servidor mientras se ordena una obra enorme.** Si ordenarla tardaba más que la espera al parar (30 s), su archivo se escribía después y la obra se levantaba en el siguiente arranque sin haberla empezado. Ahora se borra.
- **Paletas, ruidos, selecciones y presets de árboles y rocas de una versión más nueva** (al volver de una prerelease a la estable): guardar o borrar uno reescribía el archivo sin lo que esta versión no entiende. Ahora se usan pero no se cambian hasta actualizar.
- **Planos sin miniatura.** Guardar uno sin miniatura (compartir uno que no la tenía) dejaba la copia de la anterior y, al arrancar, la recuperación la volvía a poner.

### Sellos sacados del mundo y relieve a lo largo de la trayectoria

- **Sellos propios del mundo.** Un trozo de terreno que te gusta se guarda como sello con `/komaedit sello capturar [nombre] [descripción…]` o, en **Estampar relieve**, con **Guardar la selección como sello**. Lee la altura del suelo de cada columna (sin troncos, hojas ni plantas y, si no se pide `-w`, sin el agua), la suaviza sin apartarse medio bloque de lo leído para que al escalarlo no salgan escalones, recorta el nivel base del borde, funde el borde y lo guarda en 16 bits con sus proporciones de verdad (lo que sube y lo que hunde). La lectura va repartida entre ticks y el cálculo en un worker.
  - Son del servidor, con su autor, en `config/komaedit/heightmaps/` (PNG y JSON), junto a los PNG puestos a mano. Topes: 200 por servidor, 40 por jugador y 512 × 512 columnas por sello.
  - Salen en la galería, en la pestaña nueva **Míos**, con miniatura (con los colores de la categoría que se elige por lo que había arriba), buscador (también por autor), favoritos y descripción; la altura natural y la paleta automática son las suyas.
  - `sello`, `sello describir` y `sello borrar`; viajan en los `.kpack` como `sello:<nombre>` (el PNG se lee y se vuelve a escribir al llegar).
  - Permisos `komaedit.stamps.capture` (intermedio), `komaedit.admin.stamps` y `komaedit.limit.stamps` (admin).
- **Cordilleras, costas y valles por la trayectoria.** `/komaedit terreno cordillera|costa|valle` y la tarjeta **Trazar relieve** (también en **Usar con** de la etapa Trayectoria):
  - **Cordillera:** cresta seguida con cumbres y collados, ramales y costillas que bajan al pie, y un pie tendido que se funde con el terreno; baja al acercarse a los extremos.
  - **Costa:** acantilado a un lado de la línea con calas, barranqueras, canchal y farallones, y el mar al otro (solo donde no se escapa); la tierra va sola donde ya es más alto.
  - **Valle:** en V, en U o cañón escalonado, con el fondo que siempre baja, valles laterales colgados y, si se pide, un río.
  - Ajustes de ancho, altura, perfil a lo largo, variación con semilla, familia de sellos para el detalle, modo de mezcla (sumar, máximo, aplanar), erosión y paleta. Es un campo continuo sobre la curva, sin estampar por trozos: no hay costuras ni en las curvas cerradas. Vista previa, confirmación de lo grande, `-e`, un `//undo` y `/komaedit cancel` como el resto del terraformado.
  - Permisos `komaedit.build.terrain.range`, `.terrain.coast` y `.terrain.valley` (intermedio).
- **Tras revisar los renders:**
  - **Costa.** El acantilado ya no es una presa: cabos altos y tramos bajos hasta las calas, una orilla que entra y sale y farallones distintos (agujas, torres anchas, un arco caído, cascotes). Abajo, rocas y una playa en cada cala; arriba, sin pretil.
  - **Mar de la costa.** Se llena justo lo que queda encerrado: el nivel nunca pasa del punto más bajo del borde. Si no cabe, el chat lo dice y no pone «con mar».
  - **Valle en V.** Barrancos dendríticos con espaciado, largo, hondura y rumbo distintos, y embudo en los extremos. Se quitan las costillas paralelas, que venían de dos sitios:
    - la punta de cada tramo del cauce, con el lecho más bajo, mordía el anterior;
    - la erosión abría surcos a la misma distancia en una ladera lisa (ahora va por manchas).
  - **Valle en U.** Las paredes suben a hombros y crestas de altura cambiante, con la pendiente variando a lo largo, conos de derrubios al pie de cada canal y valles colgados más anchos. La paleta `glaciar` ya no salpica hielo suelto por las paredes.
  - **Cordillera.** Vertientes asimétricas que cambian de lado, ramales más largos, lomas sueltas en el pie y una caída con ruido: ya no hay anillos concéntricos. Sobre terreno irregular, el pie se suma a los bultos que había, también con `maximo`, y la erosión solo va donde la forma cambia de verdad.
  - **Pintura.** Solo se repinta lo que cambia de naturaleza: paredes, lo que sube mucho y el lecho. Lo tendido conserva su suelo, con una frontera tramada.
  - **Studio.** La descripción de un sello de «Míos» ya no se sale de la columna ni pisa la barra de desplazamiento.
- Renders de los dos (`KOMAEDIT_LANDFORM_RENDER=<carpeta>`) y maquetas del Studio nuevas; `KOMAEDIT_STUDIO_MOCKUPS_ONLY=<texto>` pinta solo las maquetas que lo llevan en el nombre.
- Nada probado aún dentro de Minecraft.

### Planos en .litematic y estructuras .nbt

La biblioteca de planos y Compartir entre servidores solo leían y escribían `.schem` y `.schematic`. Ahora entran y salen también los `.litematic` de Litematica y las estructuras `.nbt` de Minecraft, leídos y escritos por KomaEdit (sin depender de Litematica ni usar su código).

- **Exportar** un plano, el portapapeles o la selección: `/komaedit blueprint export <plano|portapapeles|seleccion> [litematic|nbt|schem] [nombre] [-servidor]`, o **Exportar** en la tarjeta del plano, con el formato a la vista al lado (`‹ .litematic ›`, clic o rueda para cambiarlo). Si el cliente tiene KomaEdit, el archivo baja a su carpeta `schematics`, la de Litematica, sin pisar otro. Si no, o con `-servidor`, va a `config/komaedit/exports`. El `.litematic` sale en la versión 7 del formato, con nombre, autor, descripción, tamaño, bloques, fechas y miniatura.
- **Importar** un `.litematic`, `.nbt`, `.schem` o `.schematic`: desde el Studio (**Importar archivo…** lista «De tu carpeta schematics» y sube el elegido; vacía, dice dónde dejar los archivos), con `/komaedit blueprint import <archivo> [región]` desde `config/komaedit/imports` o con `share import archivo`. Antes de guardar enseña lo que trae y lo que choca, como un paquete.
- **Varias regiones** de un `.litematic` se juntan en un plano, cada una en su sitio; con `<región>` se importa solo una. Las regiones con tamaño negativo se colocan donde tocan.
- **Versiones anteriores** pasan por el DataFixer de Minecraft antes de revisarse (estados, datos de bloque y entidades). Los bloques de mods que faltan se cambian por el más parecido y se avisa. Los cofres, carteles y entidades conservan sus datos con las reglas de los planos de otros servidores.
- **Seguridad:**
  - Al leer se cortan el tamaño descomprimido, el anidamiento, las regiones, la paleta, los datos de bloque y las entidades antes de reservar memoria. Un archivo roto o hecho a mala idea se rechaza con un mensaje claro.
  - Solo se lee de `config/komaedit/imports` y de lo que sube el jugador. Una subida cuenta como importación desde el primer trozo, tiene un ritmo máximo, y el servidor junta pocas a la vez entre todos los jugadores, con un tope de memoria.
  - El cliente solo guarda en `schematics` lo que el jugador pidió: cada exportación (el botón o la orden escrita) deja bajar un archivo durante 2 minutos, y lo que llega sin pedirlo se descarta sin escribir nada ni avisar.
  - Los carteles importados pierden además las líneas de antes de 1.20, que el DataFixer deja con sus clics.
- **WorldEdit** entiende también los `.litematic` y las `.nbt` de su carpeta: `//schem load`, `//schem save … litematic`, `Schematic(N:…)` y `#schemblocks`.
- La carpeta `config/komaedit/imports` admite nombres con espacios, tildes y paréntesis, y sin extensión prueba las de los esquemas.
- **Código:** paquete `schematic` (Java puro: `SchematicData`, `LitematicCodec`, `PackedStates`, `StructureCodec`, `SpongeCodec`, `SchematicNbt`, `SchematicLimits`, `SchematicUpgrade`, `SchematicImport`), `share.SchematicPacks`, `blueprint.BlueprintExport`, `FileChunks` (con su `Pool`), `DownloadPermits`, `DownloadInbox`, `BlueprintTransfers`, `worldedit.KomaClipboardFormats` y `client.blueprint.ClientSchematicFiles`.
- **Pruebas:** `PackedStatesTest` (entradas que cruzan longs comparadas con una referencia bit a bit; paletas de 1, 2, 3, 4, 17 y 300), `LitematicCodecTest`, `StructureCodecTest`, `SpongeCodecTest` (ida y vuelta, tamaños negativos, varias regiones, archivos rotos y bombas), `SchematicUpgradeTest` (con el DataFixer de verdad), `SchematicPacksTest` (un `.litematic` de 1.19.4 con bloques de órdenes, carteles con clics y libros), `FileChunksTest` (con el tope común de envíos y bytes en vuelo), `DownloadInboxTest` (lo no pedido no se junta; una descarga por exportación; caducidad), `BlueprintExportTest` y casos nuevos en `ShareFilesTest` y `StudioShareTest`. Maqueta nueva: `1080p_gui3_planos_importar_es.png`.
- Nada probado aún dentro de Minecraft ni con Litematica abierto.

### Maquetas del Studio

- La escena del fantasma en vivo (`1080p_gui3_fantasma_vivo_es.png`) buscaba en el pie un texto con las medidas («Árbol roble · giro 0° · 7×19×7») que el pie ya no enseña (van en su tooltip). Fallaba y cortaba las maquetas que van detrás. Ahora busca lo que dice el pie.

### Los botones del Studio ya no echan por spam

- **El fallo (apuntado en el #74 y aplazado en el #102):** cada botón del Studio escribía su orden en el chat, y cada orden suma al antispam de Minecraft, que echa a quien no es OP. Con unos once clics casi seguidos (plantar árboles, añadir puntos, probar presets), un builder sin OP salía expulsado.
- **Ahora** todo lo que el cliente manda por su cuenta va por un paquete propio (`button_command`), que no cuenta como chat:
  - Todos los botones del Studio, abrir y cerrar el Studio, las pantallas de notas y vistas, y las teclas de confirmar, descartar, repetir, pegar con el gizmo y la captura de trayectoria.
  - El servidor ejecuta la misma orden como si se escribiera: los mismos permisos, cuotas, sitio del clic, avisos y errores. Solo acepta órdenes de KomaEdit y lleva un freno por jugador muy por encima de lo que da una mano.
  - Siguen en el chat lo que escribe el jugador, los botones del propio chat ([confirmar], [corregir]…) y las órdenes del cliente (`/kegui`, `/kedisplay`), que no salen de él.
- **Versiones mezcladas:** con un servidor anterior, los botones van por el chat como antes, pero el cliente lleva la cuenta del antispam y, antes de que Minecraft eche al jugador, no manda la orden y dice cuánto esperar. Un cliente anterior con un servidor nuevo sigue por el chat.
- **Pruebas:** `ButtonClicksEndToEndTest` (treinta clics en el Studio de verdad: antes, expulsión al undécimo), `ButtonCommandPermissionsTest` (sin el permiso, la misma negativa que la orden), `ButtonCommandServiceTest`, `ButtonCommandsTest`, `CommandRouterTest`, `ChatSpamGuardTest` y `ChatCommandsAuditTest`, que falla si una orden de chat nueva no pasa por `ButtonCommandClient`.
- Nada probado aún dentro de Minecraft.

### Cabos sueltos de las auditorías

Se revisaron sobre el código de hoy los 51 hallazgos que dejaron apuntados sin hacer los PR #65, #74, #79, #88 y #94 a #99. Nueve eran fallos o fricciones de uso y se arreglan aquí, cada uno con una prueba que fallaba antes. De los demás, 8 ya estaban arreglados por PR posteriores, 29 se descartan con su motivo y 5 quedan para más adelante. La tabla completa está en el PR.

- **Clic izquierdo, un solo orden.** Las flechas del fantasma, los displays y su gizmo y la imagen de referencia que se edita van ahora antes que la regla, el pincel de la mano y las capacidades, como ya pasaba con el clic derecho. Antes, con la regla o una capacidad puesta no se agarraban las flechas del gizmo, y con una capacidad que rompe, un clic en un display rompía el bloque de detrás. Un clic en el vacío con displays elegidos los suelta solo si nadie más lo quiere. Reparte el clic `LeftClick` (cliente). Prueba: `ClientInputOrderTest`.
- **Regla: Ctrl+C y Supr ya no hacen dos cosas.** La regla las leía mirando el teclado en cada tick, sin quitárselas a nadie. Con un display elegido, Ctrl+C copiaba el display y además pisaba el portapapeles con las medidas. Con un fantasma, Supr lo quitaba y además borraba los puntos. Ahora van por `KeyboardMixin`, detrás del fantasma, los displays y las referencias. Prueba: `ClientInputOrderTest`.
- **Editor de displays sin nada elegido: Ctrl+1…6 cambian de casilla.** Antes elegían mover, girar o escalar y se comían la tecla al correr. Prueba: `DisplayRulesTest.withNothingChosenNoKeyIsTheEditors`.
- **Studio con un fantasma: Ctrl+Retroceso y Ctrl+Supr vuelven a cancelar el trabajo y a limpiar la trayectoria.** Antes solo quitaban el fantasma. `Retroceso` y `Supr` solos lo siguen quitando. Prueba: `GhostRulesTest.keysDoNotStealAnyoneElsesKey`.
- **Decorar recordado abre el editor de displays.** Al volver al mundo con «Decorar» como herramienta recordada, la tarjeta ofrecía «Cerrar el editor» y un clic en un display no hacía nada. Ahora se abre como al elegirla, una vez por sesión. Prueba: `ToolsPanelTest.aRememberedToolThatWorksInAModeOpensItAgain`.
- **El Studio mueve al personaje con las teclas de Controles.** Antes eran W, A, S, D, espacio, Mayús y Ctrl fijas, y quien las había cambiado no se movía con el Studio abierto. Solo cuentan las del teclado: los botones del ratón son del Studio. Prueba: `ClientInputOrderTest`.
- **Nombres de dispositivo de Windows.** Un plano, recorrido o receta llamado `con`, `nul`, `aux`, `prn`, `com1`… o `lpt1`… no se podía guardar en Windows, y el error decía «Función incorrecta». Ahora se rechaza antes de escribir, en cualquier sistema, con «“con” es un nombre reservado de Windows; elige otro». Leer o borrar uno que ya exista sigue valiendo. Prueba: `AtomicStorageTest.aWindowsDeviceNameIsRefusedBeforeWritingAnything`.
- **Aviso de `terreno pintar`.** El botón [usarla] escribía `/komaedit pintar <paleta> natural` y había que borrar el hueco a mano. Ahora escribe lo que puso el jugador, con `natural` justo detrás de la paleta. Al final no valía: en `pintar`, `-e` lleva valor y se comía la palabra. Prueba: `RenamedCommandsTest.theNewPaintCommandKeepsWhatThePlayerWrote`.
- **Historial de colocación al parar.** El guardado al parar se escribía en el hilo del servidor. Uno periódico aún en curso podía acabar después y pisarlo con posiciones más viejas, que solo usa el orden `historial` de la reconstrucción. Ahora va a la misma cola de un hilo, detrás de lo anterior. Prueba: `PlacementHistoryTest`.
- Nada probado aún dentro de Minecraft.

## 2.0.2 (estable, 2026-10-21)

### La vista previa en vivo se rehace de verdad

- **Lo que fallaba** al cambiar un ajuste con una vista previa a la vista:
  - **El fantasma de los objetos «donde miras» (árbol, roca, texto, agua) saltaba a otra parte.** Cada vez que se rehacía, el servidor buscaba de nuevo el sitio: donde mirase el jugador en ese momento o, desde el #74, el último clic en el mundo, que se olvida al cerrar el Studio. Al girar la cámara para ver el árbol, o al cerrar y abrir el Studio, el nuevo salía en otro sitio (o en ninguno, si se miraba al cielo) y el de antes desaparecía: parecía que no se rehacía.
  - **En las herramientas sobre la selección se apagaba sin decir nada** a partir de 64 000 bloques (una zona de 50×50×26), que es lo normal al pintar o retocar terreno.
  - **La vista previa de bloques parpadeaba:** el servidor la quitaba del cliente al descartarla y no se veía nada hasta que llegaba la nueva.
  - **Iba lenta:** por el chat, al menos 1 s entre dos envíos (el antispam de Minecraft) y nada mientras el servidor calculaba la anterior. El chat se llenaba con el aviso de cada vista previa y el «Creando instancia…» de cada figura.
  - **Por qué no lo vio ninguna prueba:** las del Studio daban por hecho que el servidor rehacía en el mismo sitio, que el fantasma era «del Studio» y que la vista previa seguía a la vista. Esa parte vivía en `GhostClient`, `StudioAim` y `PlanPreviews`, fuera del alcance de las pruebas, y nadie recorría el camino entero.
- **Cómo va ahora** (con un servidor de esta versión; con uno anterior, como antes por el chat):
  - Cada petición de la vista previa en vivo va por un paquete propio (`live_preview_request`), no por el chat: no cuenta para el antispam.
  - Sale a los 0,25 s de dejar de tocar, también mientras el servidor calcula la anterior. El servidor calcula una como mucho por jugador y, detrás, se queda solo con la última: las intermedias se descartan sin calcular y nunca chocan con «ya hay una operación leyendo tu selección».
  - Lo que se coloca «donde miras» cae donde cayó el Construir de la sesión, mire donde mire el jugador.
  - El servidor contesta cada petición. Si sale un fantasma, la respuesta llega antes que él y el cliente sabe sin adivinar que sustituye al del Studio (antes, una ventana de 20 s con un solo aviso). Si falla, el pie lo dice.
  - La vista previa de bloques de antes sigue a la vista hasta que llega la nueva.
  - Al rehacerla, el chat no repite avisos.
- **Obras grandes:** el límite se elige en `/kegui ajustes` → **Vista previa en vivo hasta** (64 000, **250 000** de serie, 1 000 000 o 4 000 000 bloques) y vale para la selección y para el holograma de Figuras. Por encima, el pie lo dice en ámbar y Construir la rehace a mano.
- **El ojo del pie:**
  - Dice en qué está en dos palabras (en vivo, al construir, sin vista previa).
  - Sale tachado sin vista previa y en ámbar en pausa.
  - Ahora también sale en Figuras.
  - Con un fantasma o una vista previa esperando, en vez de desaparecer queda un ojo pequeño que la enciende o la apaga.
  - Se recuerda, con el límite, en `studio.json`.
- **Código:** paquete `studio.live` (`LivePreviewRequestPayload`, `LivePreviewResultPayload`, `LiveQueue`, `LiveAnchors`, `LiveRequests`, `LiveService`), `PreviewHandover`, `StudioGhostLink` (la lógica de «es del Studio» sale de `GhostClient` y se prueba) y `LiveClient`. `StudioAim` fija el sitio de la sesión.
- **Pruebas:**
  - `LivePreviewEndToEndTest` recorre el camino entero: el Studio de verdad cambia un ajuste, una red de prueba lo lleva a un servidor de prueba que usa las piezas del de verdad, y lo que vuelve cambia lo que ve un cliente de prueba con las piezas del cliente. Hay una prueba por cada tipo (tarjeta con fantasma, figura, tarjeta sobre la selección), otra de servidor lento y otra de servidor anterior. Con las reglas de staging fallan las tres de los tipos y la del servidor lento; la del servidor anterior pasa en los dos.
  - Pruebas unitarias de cada pieza y del ojo.
  - Nada probado aún dentro de Minecraft.
### Auditoría de red, permisos y seguridad del servidor

Lo que un cliente modificado podía hacer con los paquetes del Studio y que ahora no:

- **Borrar o reemplazar la selección sin permiso de construir.** El paquete del editor reemplazaba, borraba o pintaba toda la selección con solo `komaedit.select`; ahora pide `komaedit.build`. El cliente normal no manda esas acciones.
- **Llenar la memoria del servidor con la pintura rápida.** Cada paquete con un centro lejano añadía hasta 128 pasadas a una cola sin tope. Ahora la cola tiene un máximo de 1 024, y un trazo se para en `maxBlocksPerOperation` (antes solo en el `//limit` de WorldEdit, sin límite de serie).
- **Atascar el servidor pidiendo miniaturas de planos.** Cada petición se leía del disco y se le calculaba la huella en el hilo del servidor, aunque ya estuviera en camino. Ahora lo pedido no se repite y hay como mucho 1 024 lecturas pendientes por jugador.
- **Cargar o generar chunks lejanos** con la selección mágica: el bloque pulsado tiene que estar cargado.
- **Llenar el disco de recetas.** Guardar no tenía tope; ahora son como mucho 64 por jugador, las que enseña el Studio.
- **Repetir sin fin peticiones caras.** Barras guardadas (cada una escribe el archivo, de hasta 512 KiB), compartir vistas (avisa a todos los jugadores), empezar un trazo del pincel de selección (copia la selección entera) y las acciones de recetas llevan un freno por jugador: `RequestBudget`, unas cuantas seguidas y unas pocas por segundo.
- Pruebas nuevas: `EditorActionPermissionTest`, `MagicAreaTest`, `FastPaintLimitsTest`, `RequestBudgetTest`, `RecipeStoreLimitTest` y dos casos más en `ThumbnailChunksTest`.
### Auditoría de hilos, ciclo de vida y arranque

- **Una caída con una reconstrucción a medias dejaba WorldEdit sin bloques.** Fabric inicia los mods por orden de id, así que el `SERVER_STARTED` de KomaEdit corre antes que el de WorldEdit, que es el que llena sus registros. La recuperación leía su archivo ahí: todas las constantes de `BlockTypes` quedaban a `null` para el resto del proceso (fallaban `//copy`, `//paste`, `//cut`, `//move` y las ediciones de KomaEdit que ponen aire), la obra no se terminaba y el archivo se quedaba, así que volvía a pasar en cada arranque. Ahora se lee en el primer tick.
- **La bitácora de trabajos ya no crece sin fin.** Cada edición dejaba su archivo en `<mundo>/komaedit/players/<uuid>/jobs/` para siempre, y al entrar el jugador se leían todos en el hilo del servidor. Un trabajo que termina o se cancela borra el suyo (también su `.bak`, que si no lo resucitaba como interrumpido al abrir el proyecto). Los que dejaron versiones anteriores se borran la próxima vez que entra el jugador, y uno ilegible ya no impide marcar los demás. `/komaedit project status` cuenta solo los que quedan en disco: los que una caída dejó a medias.
- **La brocha de esculpir y su vista previa se olvidan al desconectarse y al parar el servidor.** La vista previa, con su plan entero, seguía en memoria y, en un solo jugador, pasaba al siguiente mundo, donde `/komaedit sculpt apply` la colocaba: los dos mundos son `minecraft:overworld` y la comprobación de dimensión no lo paraba.
- **La pintura rápida se cierra al cambiar de dimensión o al reaparecer.** Escribía con la sesión del mundo donde empezó y leía el del jugador: los toques pendientes pintaban el mundo anterior según el terreno del nuevo. Lo pintado queda en `//undo`.
- **Pruebas nuevas que siguen el bytecode compilado** (`InitReach`, con ASM):
  - `InitOrderTest` sigue de forma transitiva (inicializadores estáticos incluidos) lo que corre en `onInitialize`, al registrar las órdenes y en `SERVER_STARTING`/`SERVER_STARTED`, y vigila también `onInitializeClient` (aún sin ventana, opciones, texturas, fuente ni idiomas).
  - `ThreadConfinementTest`: nada de lo que se manda a otro hilo (ejecutores, `AsyncEngine.submit` y lo que entrega) toca el mundo, un jugador, el servidor ni una sesión de WorldEdit.
  - `LifecycleCleanupTest`: lo de cada jugador se olvida al desconectarse, nada de un servidor parado llega al siguiente mundo, y lo que tiene una `EditSession` abierta para un jugador se cierra al cambiar de mundo.
### Auditoría de deshacer, transformaciones y datos

- **Retocar un cofre ya no le vacía el contenido.** WorldEdit 7.3.8 vacía siempre un contenedor antes de escribir encima y KomaEdit escribía un estado sin datos: «Retocar» a mano un cofre, barril, horno, tolva, atril o tocadiscos tiraba lo que llevaba y, al ser un solo bloque, no quedaba en `//undo`. También lo vaciaban (con `//undo`) anegar o drenar cofres y retocar una selección. Un cambio de estado del mismo bloque conserva ahora sus datos, y una edición a mano que quita o cambia por otro un bloque con contenido va al historial aunque sea de un bloque. Con la simetría de WorldEdit puesta, la copia sobre el mismo contenedor conserva lo suyo (no duplica objetos).
- **Reconstrucción animada sin duplicar objetos.** Los cofres, hornos y demás bloques con datos volvían con lo que tenían al leer la obra aunque alguien (o una tolva) sacara o metiera cosas antes de quitarlos: lo sacado se duplicaba y lo metido se perdía. Ahora se releen justo al quitarlos.
- **Doblar y estampar planos giran raíles y bisagras.** Usaban el giro de WorldEdit, que no toca la forma de los raíles (una vía doblada por una curva seguía de norte a sur) ni la bisagra de las puertas al voltear. Ahora usan la misma transformación que la simetría, el gizmo y el portapapeles.
- **Crafter reflejado:** uno que mira de lado, reflejado a la vez en horizontal y en vertical (simetría o gizmo), sigue al espejo en vez de quedarse mirando donde estaba.
- **Notas y vistas compartidas que no se pueden leer** (a medias, editadas a mano o de una versión más nueva tras volver a una anterior) se apartan como `notes.broken-N.json` / `views.broken-N.json` en vez de pisarse con la primera nota o vista nueva.
- **Un recorrido borrado ya no vuelve** al entrar de nuevo: se quedaba su copia `.bak` y el proyecto lo recuperaba.
- La documentación de doblar dice que los bloques con datos salen sin ellos, como en la colocación.
- Prueba exhaustiva de estados (`OrientedStatesCoverageTest`) por las 48 orientaciones y los radiales de la simetría: escaleras con cada esquina, losas, troncos, puertas, camas, carteles colgantes, vallas, muros, raíles, cofres dobles, trampillas, palancas, campanas, faroles, estalactitas, crafter, pistones y tolvas.
### Auditoría del Studio y del cliente

- **Teclas que no pisan a nadie.** Minecraft solo atiende una entrada de Controles por tecla, y dos de serie chocaban: con P se quedaba «Interacciones sociales» (la captura de trayectoria no hacía nada) y con Alt izquierdo se quedaba la tira de barras (el «mirar libre» de Cobblemon al montar dejaba de ir). Como el fantasma y las imágenes de referencia, las dos salen ahora **sin asignar** con su atajo de serie leído aparte: **Ctrl+P** para la captura (P sola sigue siendo de Minecraft) y **Alt izquierdo** para la tira, salvo montado. Si ya las tenías guardadas en P o Alt, siguen así hasta que las cambies en Controles. `DefaultKeysTest` vigila que ninguna tecla de serie sea de Minecraft o de Cobblemon.
- **Alt como modificador no abre el menú de barras.** Alt+clic en un display, Ctrl+Alt+R del fantasma o arrastrar sin pasos con Alt abrían el menú circular al soltar Alt (o sacaban la tira encima). Ahora, si con la tecla pulsada se usa otra tecla o el ratón, no es un toque; la rueda sigue siendo de la tira.
- **Deshacer un ajuste se guarda.** Deshacer o rehacer en una tarjeta no marcaba nada para guardar: al abrir otra partida volvía el valor deshecho. Y si deshacer volvía a otra herramienta, se recordaba la de antes.
- **Nada cortado arriba.** El nombre de la herramienta elegida salía cortado («Reconstruir paso…» a 1080p con GUI 3; «Plantar á…», «Estampar…» o «Poner agua o la…» a 854×480 y a 1080p con GUI 4): si no cabe en negrita, va en dos líneas como en la cuadrícula. Con el panel al mínimo, el título de la etapa salía «Herramient…». La fila de bloque daba a la etiqueta solo la mitad aunque el nombre del bloque fuera corto.
- **Nombres repetidos.** En el tejado, el bloque del caballete y su eje se llamaban los dos «Caballete» (ahora «Eje del caballete»); en las barras, en inglés, «From» era a la vez de dónde salen los bloques y el primer color (ahora «Source»). Una prueba lo comprueba en todas las tarjetas, con cada modo, en los dos idiomas.
- **Pruebas:** `StudioCommandsParseTest` pasa todo lo que puede mandar cada tarjeta (Construir, la vista previa, cada botón, con cada modo, opción, preset y los números en sus extremos) por el árbol real de `/komaedit`; no rechazó ninguna.
### Auditoría de órdenes, permisos, ayuda y documentación

- **`/komaedit capability extrude <bloques>` admite lo que dice la documentación.** El atajo compartía el argumento de 1 a 64 de `angel` y `reach`, así que `extrude 512` (el ejemplo de la documentación) y hasta los 256 de serie daban «Integer must not be more than 64». Ahora llega hasta 65 536, como la opción, y el servidor recorta cada valor a su máximo.
- **Las órdenes se ocultan a quien no puede usarlas, como dice la documentación.** Las figuras y tubos (`build`, `estimate`, `bridge`, `pillar`, `pillararches`, `torii`, `cloud`, `web`, `lightning`, `lightningcircle`, `noodles`, `sweep`, `braid`, `noisetube`, `expr`, `ezspline`), `bend`, `weather`, `ivy`, `palette` y `noise` salían en el autocompletado a cualquiera con `komaedit.use` y solo fallaban al ejecutarse. `lightningcircle` cambiaba además la trayectoria antes de mirar el permiso.
- **`/komaedit palette` y `/komaedit noise` sin subórden** listaban aunque faltara `komaedit.palette.list` o `komaedit.noise.list`; ahora piden ese nodo (lo siguen dando `komaedit.use` y los paquetes).
- **El autocompletado de `place`, `array` y `scatter` ya no falla al abrir comillas** (`P:"dirt…`): lanzaba un error en cada tecla hasta cerrarlas.
- **Ningún texto de Java llega al chat.** Un fallo inesperado decía «For input string: "99999999999"» (`color similar 99999999999`), «Index 0 out of bounds for length 0» (`shape cone stone , 5`), el nombre de la excepción si no traía texto o «java.lang.IllegalArgumentException: …» si venía de otro hilo. Ahora sale el texto del error de uso, o «Fallo inesperado de KomaEdit: avisa a un admin (el detalle está en el registro del servidor)», con el detalle en `latest.log`. `shape cone` con una coma suelta en los radios da su error de siempre.
- **`/komaedit quiet` silencia también** «Calculando geometría 3D…» de las figuras (que pasa a la barra de acción, como los demás estados de paso), «Doblando…», «Envejeciendo…» con su semilla, el arranque de la hiedra y el «Colocando…» de `place`, `array`, `scatter` y `blueprint place`.
- **Ayuda y documentación al día:** el ejemplo de la vista previa usaba `texture rockify`, que no existe (`rockify` es de `surface`); un merge había partido la reconstrucción animada y metido su final dentro de «Compartir entre servidores», con el `share.json` cortado y un bloque de código sin cerrar que daba la vuelta a todo lo que venía detrás en GitHub; el índice y la tabla de paquetes de permisos tenían filas repetidas (13 filas para 4 paquetes, ahora una por paquete con lo que da cada uno); la capacidad «Retocar» se llama «Cambiar estado»; `retocar` es la orden y `tweak` el nombre de antes en `EZEDITS_PARITY.md`; Envejecer sí tiene vista previa (`--preview`); `palette print` y `pincel gradient` no tienen vista previa; y `/komaedit brush <figura>`, que nunca existió, ya no se nombra.
- Pruebas nuevas, sin Minecraft: `CommandExamplesTest` (cada ejemplo de la ayuda, la documentación, la paridad y el README lo lee Brigadier hasta una orden y lo acepta el analizador de esa orden), `CommandSuggestionsTest` (el autocompletado de todo el árbol con texto a medias no falla ni tarda), `CommandParsersFuzzTest` (erratas en los analizadores de texto libre dan un error claro), `CommandArgumentRangesTest`, `CommandErrorReasonTest`, `CommandSourceRulesTest` (sin nombres de clase en el chat y los estados de paso con `quiet`), `DocumentationStructureTest` (índice, secciones, bloques de código, JSON y tabla de paquetes) y `CommandTreeSmokeTest` comprueba que cada orden pide su permiso. Nada probado aún dentro de Minecraft.

## 2.0.1 (estable, 2026-10-21)

- Corrige el arranque de la 2.0.0: la reconstrucción animada pedía el aire de WorldEdit al cargar el mod, antes de que WorldEdit tuviera sus registros, y el servidor y el cliente se caían con «WorldEdit is not initialized yet». Una prueba nueva (`InitOrderTest`) vigila que ninguna clase que se carga al iniciar tenga constantes con registros de WorldEdit.

## 2.0.0 (estable, 2026-10-21)

### Imagen de referencia, como en Axiom

- **Calcar una foto, un plano o un pixel art.** `/kegui referencias` (Ctrl+Mayús+I, o la tarjeta **Calcar imagen** de Utilidades en el Studio) abre las imágenes PNG y JPG de `config/komaedit/references/` con su miniatura. Un clic abre una; también se pueden arrastrar archivos a la ventana del juego, que se copian a la carpeta. Es solo del cliente: no cambia el mundo, no pasa por el servidor y funciona en cualquiera.
- **En pantalla:** una ventana flotante que no se mueve con la cámara.
  - Con una pantalla abierta lleva barra: se arrastra, se agranda por la esquina o con la rueda, cambia de opacidad con Mayús+rueda y se oculta.
  - Se puede dejar **«a través»**: el ratón la ignora y se recupera en **Colocar ventanas**.
  - Jugando se ve sin barra.
- **En el mundo:** un plano fijo, de pie delante de ti o tumbado en el suelo.
  - **Mover con el gizmo** pone el gizmo del fantasma en su centro: flechas y cubo para moverla (de bloque en bloque), los tres anillos para girarla (de 15° en 15°) y una esquina en cada punta para escalarla (anchura en bloques enteros). Con Ctrl, todo afinado (1/16 de bloque, 1°).
  - La barra de acción dice lo que cambia mientras arrastras.
  - **Profundidad** (los bloques de delante la tapan) o encima de todo.
  - **Filtro** nítido para pixel art o suave para fotos.
- **Rejilla para contar bloques**, en los dos modos: una celda cada N píxeles (= un bloque), con color, líneas marcadas cada 4, 5, 8, 10 o 16 celdas y desfase para cuadrarla con un borde. Con el ratón encima, en pantalla, dice la columna y la fila. **1 celda = 1 bloque** ajusta el plano para que cada celda mida un bloque.
- **Varias a la vez** (hasta 16), recordadas **por mundo o servidor** en `config/komaedit/references/.worlds/`. **Ctrl+I** (o `/kegui referencias alternar`) las enseña u oculta todas. Las teclas vienen sin asignar en Controles, con esos atajos de serie, como las del fantasma.
- **Código:**
  - Paquete `reference`, lógica pura con 43 pruebas: giro como cuaternión, plano y píxeles, rejilla, ventana, arrastre del gizmo con sus pasos, guardado y carga, la carpeta y que los textos caben con la fuente del juego.
  - Cliente en `client.reference`, y `client.world.ReferenceWorldRenderer`, que dibuja con el `GizmoRenderer` del #62.
  - `KeyboardMixin`, `MouseMixin` y `MinecraftClientMixin` pasan también por las referencias, después del fantasma.
- **Studio:** la tarjeta es solo del cliente como la regla (`clientOnly`, orden `/kegui referencias`, «En tu cliente» en el pie). Una tarjeta sin ajustes enseña su descripción y sus botones a la vista, no plegados en Más ajustes.
- **Maquetas** de los dos modos y de la tarjeta, en `docs/renders/referencias/`. Nada probado aún dentro de Minecraft.

### Reconstrucción animada: ver una obra levantarse bloque a bloque

- **`/komaedit rebuild`** (alias `reconstruir`), como la «Animated Rebuild» de Axiom, para vídeos, timelapses y enseñar obras en el servidor: quita la selección y la vuelve a levantar a la vista de todos, con bloques de verdad. También **`portapapeles`** (donde lo pondría `//paste`, o en `-l x,y,z`; `-a` sin su aire) y **`plano <nombre>`** (un plano de la biblioteca encima del bloque que miras), los dos con su `//undo`. Cofres, carteles y demás bloques con datos vuelven con lo que guardaban.
- **Seis órdenes:** `capas` (de abajo arriba, en zigzag seguido como una impresora 3D), `ondas` (desde un punto, `-c`, o desde el bloque que miras), `eje` (`-e x|-x|y|-y|z|-z`), `azar` (`-s` semilla), **`constructor`** (de serie: cimientos, estructura, paredes, tejado, detalles y vegetación, según la forma de cada bloque y dónde está) e `historial` (en el orden en que se colocó; si nada está apuntado, por capas y lo dice).
- **Ritmo:** bloques por tick (`-b`, también menos de uno) o duración total (`-t`), pausa entre capas o fases (`-p`), retraso extra entre bloques iguales (`-i`) o distintos (`-d`), como en Axiom, y espera con el sitio vacío (`-w`). En segundos o en ticks (`10t`). Partículas (`-f`) y sonido (`-n`) de colocación, discretos: como mucho tres por tick.
- **Mandos:** `pausar`, `seguir`, `velocidad <factor>`, `acelerar`, `frenar`, `terminar` (salta al final) y `cancelar` (también `/komaedit cancel`: lo deja todo como estaba; en la selección, la obra vuelve entera al momento) y `estado`. Barra de progreso con la fase y lo que queda, botones en el chat y en `/komaedit jobs`. Permiso propio `komaedit.build.rebuild` (paquete intermedio).
- **Sin bajar los TPS:** es un trabajo más del presupuesto por tick (#76), por ventanas y por turnos con los demás. Si el servidor no da para el ritmo pedido, la animación va más despacio en vez de amontonar bloques. Se escribe sin actualizaciones: con la obra a medias la arena no cae, las antorchas no saltan y el agua no corre. Lo que alguien cambie mientras tanto se respeta.
- **Ningún reinicio deja la obra a medias.** Antes de vaciar nada se guarda en `<mundo>/komaedit/rebuilds/` lo que debe quedar y lo que había. Al parar el servidor, cada reconstrucción termina al momento antes de guardar el mundo (la que se cancelaba, termina de deshacerse); si se cae, al arrancar se termina sola posición a posición sin pisar lo cambiado a mano.
- **Historial de colocación** para el orden `historial`: por mundo, lo que se coloca a mano (también con las capacidades) y las ediciones pequeñas de WorldEdit y KomaEdit, en `<mundo>/komaedit/placements/` (solo posiciones). Ajustes en `config/komaedit/rebuild.json` (`historyBlocksPerWorld`, `historyMaxEditBlocks`, `effectsPerTick`).
- **Studio:** tarjeta **Reconstruir paso a paso** en Herramientas → Utilidades, con su icono, con presets (Timelapse, Impresora, Magia, Rápida) y los botones Pausar, Seguir, ×2, Al final y Cancelar.
- Código: paquete `rebuild` (Java puro salvo `RebuildService`, `RebuildBlocks` y `PlacementHistory`): `RebuildModel`, `BuilderPhases`, `RebuildSequence`, `RebuildTimeline`, `RebuildRun`, `RebuildRecovery`, `PlacementLog`, `RebuildSettings`; `command.RebuildCommands`, `studio.tools.RebuildCard`. Pruebas: cada orden pone cada bloque una vez (también con un portapapeles sobre terreno), el ritmo tick a tick con reloj de mentira (bloques por tick, fracciones, duración, pausas, retrasos, velocidad), pausar, seguir, saltar al final, cancelar (selección, portapapeles y a medio vaciar), lo cambiado a mano, el presupuesto y la recuperación tras una caída en cualquier momento (también cancelando). Render fuera del juego de una casa levantándose como un constructor en `docs/renders/rebuild/`. Nada probado aún dentro de Minecraft.
### Vistas guardadas, regla y notas en el mundo

- **Vistas guardadas, como en Axiom.** `/kegui vista guardar <nombre>` (o **Guardar aquí** en la lista, `/kegui vistas`) apunta dónde estás y hacia dónde miras, en tu equipo y por sitio: cada mundo y cada servidor tiene su lista, y cada vista su dimensión. Desde la lista se salta con **Ir**: el cliente propone y **el servidor lo comprueba** (permiso `komaedit.view.teleport`, creativo o espectador de serie, otra dimensión solo con `komaedit.view.dimension`, dentro del borde y de la altura del mundo, distancia máxima y una espera entre saltos, todo en `config/komaedit/utilities.json`). La **vista fija** (una por dimensión) va y vuelve con su tecla: te lleva a la vista y, si sigues allí, te devuelve a la obra; si te has movido, otra vez a la vista. `/kegui vista volver` deshace el último salto.
- **Vistas del equipo.** **Compartir** en la lista o `/komaedit vista compartir <nombre>` (la de donde estás) las guarda el servidor en `<mundo>/komaedit/views.json` con autor y fecha; las ve quien tiene `komaedit.view.shared`, en su lista y con `/komaedit vista lista|ir|borrar`. Límites por jugador y por mundo.
- **Regla** (`/kegui regla`, solo del cliente, en cualquier servidor): clic derecho pone un punto en el bloque que miras (con Mayús, en el de al lado de la cara), el izquierdo quita el último, Ctrl+clic cambia de modo, **Ctrl+C copia las medidas** y Supr las borra. **Recorrido** por hasta 32 puntos con distancia euclídea y Manhattan por tramo, por ejes y total (y en línea recta del primero al último); **círculo** con radio, diámetro, bloques de lado a lado (2r + 1), circunferencia y área, horizontal o de pie según los puntos; **caja** con ancho × alto × largo contando los bloques de los extremos, volumen y diagonal. En el mundo, como las medidas de la selección: puntos numerados, tramos que se ven a través de los bloques, patas por ejes del último tramo, el total con el último punto y, mientras apuntas, lo que mediría el siguiente clic.
- **Notas en el mundo** (`/komaedit nota poner <texto> [-c color] [-i icono] [-d distancia] [-e] [-p]`): ancladas al bloque que miras (el rótulo sale de la cara pulsada: encima o delante de la pared) o a donde estás, con nueve colores o `#RRGGBB`, ocho iconos de píxeles y la distancia desde la que se ven (se apagan al final). **Privadas** o **del equipo** (`-e`), con autor y fecha; las guarda el servidor en `<mundo>/komaedit/notes.json` y cada cliente con el mod recibe solo las de su dimensión que puede ver. `/kegui notas` las lista de la más cercana a la más lejana con filtros, **Ir**, **Resolver**/**Reabrir** y **Borrar**; también por el chat con `/komaedit nota lista|ir|resolver|reabrir|borrar|limpiar|ver`. Permisos `komaedit.notes.private|team|share` y `komaedit.admin.notes`; límites de número por jugador y del equipo, de longitud y de distancia.
- **En el Studio, una sola tarjeta: Medir y anotar** (Utilidades), con tres modos arriba como Retocar: **Regla** (qué medir; Medir, y en Más ajustes copiar, borrar y quitarla), **Nota** (texto, icono y equipo a la vista; Poner nota donde haces clic) y **Vista** (nombre; Guardar aquí, y en Más ajustes Ir, Fijar, Compartir aquí, Volver y Lista). El pie dice sobre qué trabaja cada modo (en tu cliente, donde haces clic, donde estás).
- Teclas nuevas en Controles, todas sin asignar de serie: Regla, Vista fija (ir y volver), Volver tras un salto, Lista de vistas y Lista de notas.
- Código: lógica pura con pruebas en `ruler` (medidas, informe y dibujo), `views` (`ViewBook` en el cliente, `SharedViews`, `ViewTeleport`, `ViewTrail`) y `notes` (`NoteBook`, `NoteRequest`, `NoteSketch`, `NoteJump`); `feedback.WorldSketch` es lo que se dibuja (líneas y rótulos con icono) y lo pintan igual el cliente (`client.world.SketchRenderer`) y los renders de las pruebas. Pruebas: medidas de cada modo, guardar y leer vistas y notas (con archivos rotos), la validación del salto y de compartir, la privacidad de las notas, los límites y `utilities.json`. Renders en `docs/renders/utilities/` (`KOMAEDIT_UTILITIES_RENDER`). Nada probado aún dentro de Minecraft.

### Menos herramientas, mejor nombradas y de las dos maneras

- **De diecinueve tarjetas a catorce, sin perder nada.** «Pintar terreno» y «Pintar superficie», que se llamaban casi igual, son ahora **Pintar**, con cinco modos (pendiente, altura, ruido, huella y **Natural**, que es la superficie de antes). Nieve, Drenar, Inundar, Gravedad y Bioma son modos de **Retocar**, que trae también los cuatro retoques de supervivencia que solo tenían orden (desinfestar, fijar las hojas, anegar y encerar).
- **Pincel o selección, con los mismos ajustes.** Pintar, Estampar relieve, Erosionar y Retocar tienen arriba un interruptor **Pincel / Selección** (Plantar árbol y Poner roca, **Con un clic / Pincel**: el «Al pincel» que estaba plegado en Más ajustes). Lo que solo sirve de una manera (el radio, el espaciado) solo sale en esa, y el botón dice lo que pasa («Al pincel», «Pintar la selección», «Nevar», «Drenar»…). En compacto va en la cabecera, en dos iconos, para no gastar una fila.
- **Órdenes nuevas para lo que no se podía:** `/komaedit pintar` pinta la selección con los ajustes del pincel de pintura; `/komaedit relieve` estampa un sello que cubre la selección; `/komaedit pincel zona <radio> <orden>` repite cualquier orden de retocar, pintar o erosionar la selección alrededor de cada clic, y `/komaedit pincel retocar` es el pincel de Retocar.
- **Nombres que dicen lo que hacen:** Plantar árbol, Poner roca, Poner tejado, Unir curvas (antes «Loft»), Escribir texto, Estampar relieve, Pintar, Hacer rampa, Excavar río, Erosionar, Retocar, Contar materiales, Simetría y Construir a mano (antes «Capacidades»), cada una con su icono (nuevo el de Retocar). La capacidad «Retocar» de Construir a mano pasa a **Cambiar estado**, para no llamarse como la tarjeta. Grupos: Naturaleza, Edificios, Terreno, Utilidades y Modos.
- **El modo primero:** en Pintar y Retocar, lo que hace la herramienta sale arriba, y debajo sus presets y sus ajustes (en Retocar, solo los del modo elegido). En Pintar, la forma del pincel se llama **Huella**.
- **Lo de antes sigue funcionando:** `snow`, `drain`, `waterlog`, `gravity`, `biome`, `tweak`, `survival` y `terreno pintar` hacen lo mismo y la primera vez en cada sesión dicen cómo se llaman ahora, con un botón que escribe la nueva. Lo guardado en `studio.json` (ajustes de cada tarjeta, favoritas, recientes, la última herramienta) pasa solo a las tarjetas nuevas (formato 4); recetas, instancias y presets guardados no cambian.
- **Para quien añade tarjetas:** cada una es una línea en `ToolCatalog.ENTRIES` con su categoría y su icono, y las pruebas la recorren sin tocarlas (ver `docs/ARCHITECTURE.md`).
- Clics de las tareas típicas, antes → ahora: plantar un abeto 4 → 4; tejado 4 → 4; río 7 → 7; figura variada 8 → 8; estampar un plano 3 → 3; pintar una ladera con el pincel 3 → 3; nevar la selección 3 → 3; drenar 3 → 4 (el modo; la siguiente vez, 1); repintar la superficie natural 3 → 5; el pincel de árboles 4 y desplazar → 4; el de biomas 4 y desplazar → 5; y lo que antes no se podía desde el Studio: pintar la selección por pendiente (4), estampar sobre la selección (4), drenar con el pincel (5) y erosionar con el pincel (4).
- Pruebas: `ToolConsolidationTest` (cada modo manda lo de la tarjeta de antes, los mismos ajustes de las dos maneras, lo guardado de antes carga), `RenamedCommandsTest` (las órdenes de antes y sus avisos), `PaintSelectionTest` (un toque cubre la selección entera y nada fuera), `TaskClicksTest` con las tareas nuevas, `CompactModeTest` con los modos de Retocar, y el catálogo con un icono por tarjeta. Maquetas del antes y el después en `docs/renders/studio/antes/` y `docs/renders/studio/`. Nada probado aún dentro de Minecraft.

### Lo que faltaba de ezEdits: visualizador de la alineación y más

- **Visualizador de la alineación en los pinceles de colocación.** Con un pincel `place`, `scatter` o `array` en la mano se ve, en el bloque que miras, hacia dónde quedará lo que colocas: flecha verde la primaria (el «arriba» de la estructura), roja la secundaria (su +x) y azul el tercer eje, con sus nombres en la punta y a trazos la secundaria que pediste si no era perpendicular. Es el mismo cálculo que el clic: sigue al terreno con `SurfaceNormal`, espera el clic derecho en `ViewDiff`, va por el tramo siguiente en `array` y avisa en amarillo si la orientación no vale. Con KomaEdit en el cliente se dibuja como el gizmo (encima de todo y del mismo tamaño en pantalla); sin el mod, con block displays de hormigón que solo ve quien pincela, como en ezEdits. Se apaga para todos en `config/komaedit/visualisations.json` (también cada cuánto se recalcula) y cada jugador para sí en `/kegui ajustes` (**Alineación del pincel**).
- **`Constant(D:aim)` es la mirada de cuando configuras el pincel**, como en ezEdits (y cualquier dirección fija que dependa de ti, también `-k aim`); `Aim` sigue la de cada clic. Con `-mirada clic` (alias `-aim click`) vuelve lo de antes.
- **Máscara `#savedselection[nombre]`** (`#savedsel`): los bloques dentro de una selección guardada con `/komaedit sel save`, con su forma.
- **El `=` de las paletas, en el chat**: `##Magma=` propone la paleta desplegada en bloques y el tabulador la escribe, también dentro de `Sh(S:Cone,P:##Magma=` y de `#palette[##Ice=` en WorldEdit; y `C(D:east-z+(0,0.5,0)=` propone la dirección calculada.
- **`//ezspline 3d Braids` como el de ezEdits**: la trenza sale ahora con la fórmula de su gráfica Desmos pública (tres hebras redondas desfasadas un tercio de vuelta, cada una en su franja de la paleta); `Gap` separa los cruces.
- **`/komaedit debugprint`** (admin) con versiones, memoria, límites y el estado del visualizador, para copiarlo en un informe, y **`/komaedit debug clearloadingbars|removevisualiserentities`**, como `//ezdebug`.
- `palette decode` explica por qué un código de ezEdits no se puede leer (su formato no está publicado y cambia con la versión de Minecraft) y qué pegar en su lugar. La tabla de paridad queda con cada fila en «Completo» o con su motivo.
- Código: `placement.AlignmentGuide` (cálculo y dibujo, puro), `AlignmentGuideSettings`, `feedback.AlignmentGuidePayload`, `brush.ez.AlignmentGuides` y `AlignmentGuideDisplays`, `client.world.AlignmentGuideRenderer`; la flecha y el cubo del gizmo salen de `GizmoGeometry` para usarlos los dos. `command.ResultSuggestions` para el `=`. Pruebas: el visualizador frente a la colocación real (once alineaciones), la ladera, `ViewDiff`, `array`, lo que no vale, el paquete, las barras de los displays, `#savedselection` con cada forma, el `=` (también por Brigadier y en las órdenes de verdad), la mirada fija o por clic, la trenza y la ida y vuelta de todas las paletas de serie por `kp1:`. Renders en `docs/renders/alineacion/` (`AlignmentGuideRenderTest`, con `KOMAEDIT_GUIDE_RENDER`). Nada probado aún dentro de Minecraft.
### Barras guardadas, como el Hotbar Swapper de Axiom

- **Guarda tu barra rápida con un nombre y un icono y cambia de una a otra al momento.** Se guardan los nueve huecos con todo lo que llevan (encantamientos, nombres, durabilidad, libros, cajas con contenido…), hasta 64 barras por jugador y mundo.
- **Mantén Alt izquierdo** (como en Axiom; se cambia en Controles) y sale la tira con tus barras sobre la de verdad: la rueda elige otra y al soltar cambias a ella. **Tócala** y se abre el **menú circular**: tus barras con su icono y su nombre, sus nueve huecos al pasar el ratón, clic para usarla, clic derecho para copiar su código y, abajo, guardar la que llevas, pegar un código y copiar todas.
- **Creativo: al instante.** El cliente la pone en ese momento y el servidor la confirma con su copia guardada (el cliente solo dice cuál: nadie puede colar objetos). La barra que dejas se guarda sola en la que estabas usando, como en Axiom (`/komaedit hotbar autosave off` lo apaga), y `/komaedit hotbar undo` vuelve a la de antes.
- **Supervivencia: solo reordena lo que llevas, nunca crea objetos.** Busca cada objeto de la barra en el inventario (el mismo con sus componentes y, si no, el mismo objeto) y lo cambia de sitio; lo que no llevas se queda como estaba y se avisa. La tira y el menú lo dicen en amarillo. Con `komaedit.admin.hotbar.give` (administradores; los operadores lo tienen) se pone tal cual en cualquier modo, y se avisa en naranja de que crea objetos.
- **En el Studio**, la tarjeta **Guardar barras** (Utilidades): tus barras con sus nueve huecos (clic para usarla, clic derecho para copiar su código), guardar la que llevas, pegar y copiar códigos, el guardado al cambiar, volver a la de antes y **Crear barra** desde una paleta, un degradado, la selección, un sello o un tejado. Todo menos Crear va por el paquete de las barras, no por el chat.
- **Barras hechas de otra cosa:** de una paleta (`##Nombre`, `#guardada`, bloques o `kp1:`), del degradado de color en nueve pasos, de los nueve bloques más usados de la selección, de la paleta de un sello de relieve o del pincel de pintura y de un tejado (el material con sus escaleras, losas y demás piezas). Los bloques con estado salen con su `block_state`. `/komaedit color gradient` y `color palette` llevan **[guardar barra]**.
- **Compartir:** `/komaedit hotbar export` da un código `kh1:…` (una barra o todas) e `import` lo guarda; una barra de bloques cabe en el chat, y los códigos largos se pegan desde el menú (hasta 32 000 letras).
- Órdenes: `/komaedit hotbar` (alias `barra`) `save`, `load`, `list`, `palette`, `gradient`, `selection`, `stamp`, `paint`, `roof`, `export`, `import`, `undo`, `autosave`, `rename`, `icon`, `move` y `delete`. Permisos `komaedit.hotbar` (básico) y `komaedit.admin.hotbar.give` (administrador).
- Código: paquete `hotbar` (modelo, almacén, códec `kh1:`, reglas por modo de juego, reordenación de supervivencia y fuentes, en Java puro), `HotbarStacks` con el códec de `ItemStack`, `HotbarService` y tres paquetes de red (`hotbar_action`, `hotbar_sync`, `hotbar_text`); la tira y el menú (`hotbar.ui`) se dibujan sobre `StudioCanvas`, así que las maquetas son el mismo código que el juego. Pruebas: guardar y cargar con componentes, límites, la decisión del servidor en creativo, supervivencia, espectador y con el permiso de administrador, la reordenación con miles de inventarios al azar (nunca crea ni borra), crear desde paletas, degradados, selección y tejados, exportar e importar (con códigos dañados y bombas de compresión), la tecla (mantener, rueda, toque, Alt+Tab) la tira y el menú en pantallas pequeñas, y la tarjeta del Studio (la orden de cada fuente, usar con un clic, sustituir y borrar con un segundo clic). Maquetas en `docs/renders/hotbars/` (1080p con GUI 3 y 854×480 con GUI 2, español e inglés). Nada probado aún dentro de Minecraft.
### Compartir entre servidores: paletas, presets y planos en un código

- **Un paquete con lo que elijas:** paletas, ruidos, presets de árbol, roca y escultura, recetas del Studio y planos, con nombre, autor, versión del mod y versión del formato. `/komaedit share export paleta:rocas arbol:abeto plano:torre -n "Casas de Villa"` (alias `compartir`; `tipo:*` mete todos los de un tipo) da un **código** `kpack1:…` con **[Copiar código]**: lo pequeño (una paleta, un par de presets) cabe en el chat de Minecraft y en Discord; lo grande va a un archivo **`.kpack`** en `config/komaedit/exports/` (o con `-f`). `/komaedit share` lista lo que tienes con un botón por cosa.
- **Importar enseñando antes qué trae:** `/komaedit share import <código>` o `import archivo <nombre>` (un `.kpack` o un `.txt` de `config/komaedit/imports/`) dice de quién es y qué trae, cada cosa nueva, que choca con algo tuyo o que no entra y por qué, y deja elegir **con otro nombre** (`torre_2`), **reemplazar** o **saltar** lo que choca (`/komaedit share accept …`, `cancel`). Los códigos de paleta `kp1:` y los `.krecipe` de antes se siguen leyendo.
- **En el Studio:** **Compartir** en la tarjeta del plano, un icono detrás de cada preset guardado de Plantar árbol y Poner roca y **Tus paletas: compartir** en la etapa Color; el código llega solo al portapapeles. **Pegar código de otro servidor** (etapa Planos) o `Ctrl+V` importan lo copiado, hasta 32 000 caracteres, y abren la ventana **Importar** con lo que trae. El botón que copiaba un plano a los del servidor se llama ahora **Al servidor**.
- **Un código importado es solo datos:** tamaños con tope antes de descomprimir (sin bombas de ZIP ni de NBT), solo se lee de `imports/` y se escribe en `exports/` (nada de `..` ni enlaces que salen), los bloques que no existen en este servidor pasan al más parecido por su nombre (o a aire) con aviso, los bloques de órdenes a aire, las fórmulas por el compilador de la figura Expresión y nada de expresiones de WorldEdit. Los planos llegan sin bloques de órdenes, generadores, datos de otros mods, clics ni selectores en los carteles, objetos con componentes ni criaturas.
- **Permisos y límites propios:** `komaedit.share.export` (intermedio), `komaedit.share.import` (intermedio; no lo da `komaedit.use`, y además hace falta el de guardar cada tipo), `komaedit.share.file` (avanzado) y `komaedit.limit.share` (admin). `config/komaedit/share.json`: tamaños, cosas por paquete e importaciones y exportaciones por jugador y hora.
- Código: paquete `share` (`SharePack`, `ShareCodec`, `ShareKind`/`ShareKinds` para que otros tipos se enganchen, `ShareCheck`, `BlockSubstitutes`, `PatternBlocks`, `SchematicSanitizer`, `ShareImport`, `ShareService`), `ShareDialog` en el Studio y `ClientShare` en el cliente; tres paquetes de red (`share_code`, `share_offer`, `share_import`) y las paletas guardadas en `tool_state`. Pruebas: ida y vuelta de cada tipo, un código de la primera versión, choques y políticas, bloques que faltan, permisos, límites, cuotas, rutas y entradas dañadas o maliciosas (Base64 roto, bombas, `..` en el ZIP, fórmulas peligrosas, esquemas con bloques de órdenes y carteles con clics) y los botones y la ventana del Studio. Maquetas nuevas `docs/renders/studio/*_compartir_es.png` y las de Planos y Árbol, regeneradas. Nada probado aún dentro de Minecraft.

### Decorar con displays: el editor de display entities, como en Axiom

- **Bloques, objetos y textos sueltos** contra el bloque que miras, para decorar con detalle: plantas en macetas, objetos sobre mesas, cuadros, carteles flotantes o piezas giradas a medio bloque. `/komaedit display block [bloque]` (el de la mano o cualquier estado), `item [vista]` (el objeto de la mano, como en un marco, tal cual, de icono, tirado o en la cabeza) y `text` con color, fondo, sombra, alineación, ancho y formato con `&` (`\n` parte líneas). Alias `displays` y `decorar`.
- **Se eligen con un clic aunque no tengan caja de colisión**: el rayo del punto de mira (o del cursor del Studio) va contra el volumen de su modelo, girado y escalado. Contorno amarillo al señalar, cian lo elegido; Mayús+clic suma, Alt+clic elige uno sin su grupo, un clic en el vacío suelta.
- **Gizmo de mover, girar y escalar** en los tres ejes, en **global** o **local** (`Ctrl+4`), con pasos de **1, 1/4 o 1/16** de bloque y de **15° o 5°** (`Ctrl+5`, `Ctrl+6`), y **libre manteniendo Alt**. En global la esquina del objeto cae en la rejilla: un bloque entero queda alineado con los bloques y uno de medio, con los píxeles. Lo que se arrastra se ve al momento; al soltar decide el servidor. Flechas y RePág/AvPág mueven un paso.
- **Gestión**: duplicar en el sitio (`Ctrl+D`), borrar (`Supr`), copiar y pegar el giro y la escala (`Ctrl+C`/`Ctrl+V`), agrupar y desagrupar (`Ctrl+G`, `Ctrl+Mayús+G`: un clic elige el grupo entero y se mueve junto) y elegir varios. Sin el mod, todo con órdenes (`select`, `move`, `rotate`, `scale`, `reset`, `duplicate`, `delete`, `group`, `ungroup`).
- **Ajustes avanzados** plegados: brillo fijo, sombra en el suelo, distancia de vista, billboard y brillo del contorno (`/komaedit display set …`, o todos a la vez con `set all`).
- **Todo lo decide el servidor**: permiso propio `komaedit.build.display` (paquete intermedio) y `komaedit.build.display_others` (avanzado) para tocar los de otros o los que no creó KomaEdit; distancia (48 bloques), zonas donde se puede construir, escala (1/64 a 16), lo lejos que queda el modelo de su entidad, 64 displays por chunk y 2000 por jugador (`config/komaedit/displays.json`; `komaedit.limit.displays` los quita). Todo o nada: si uno no vale, no se toca ninguno.
- **//undo y //redo** deshacen y rehacen crear, borrar, mover, girar, escalar, pegar, agrupar y los ajustes, en el historial de WorldEdit junto con los bloques (WorldEdit no guarda entidades que no tocó: cada edición va con la foto entera de cada display). Un borrado deshecho vuelve con su UUID.
- **Studio**: tarjeta **Decorar (displays)**, en **Edificios** y con su icono. Al elegirla se abre el editor: un clic en un display lo elige y su gizmo se arrastra con el ratón; un clic en un bloque, o **Poner**, crea uno. Teclas en Controles («Displays: …») sin asignar, con atajos de serie, como las del fantasma; `/kedisplay` para lo del cliente. Las tarjetas pueden mandar una orden al elegirse (`ToolCard.selectCommand`).
- Código: paquete `display` (Java puro: `Quat`, `Affine`, `DisplayPose`, `DisplayVolume`, `DisplayPick`, `DisplaySteps`, `DisplayGizmo`, `DisplayDrag`, `DisplayHistory`, `DisplayLimits`, `DisplaySelection`, `DisplayTags`, `DisplayText`, `DisplayLook`, `DisplayPlacement`, `DisplayLedger`, `DisplayKeys`; el servidor en `DisplayService` y `DisplayChange`), `client.display.DisplayEditorClient` y `command.DisplayCommands`. Pruebas: cuaterniones y giros de Minecraft, poses (doblar la guiñada, girar en grupo, escalar sobre el centro), rayo contra volúmenes girados, sin escala y de texto, pasos y arrastres con rayos de verdad, historial de crear, borrar y mover, límites, grupos, textos, ajustes, colocación, teclas y la tarjeta leída con los analizadores del servidor. Renders del gizmo sobre displays en `docs/renders/displays/` y maquetas de la tarjeta en `docs/renders/studio/decorar/`. Nada probado aún dentro de Minecraft.

### Agua y lava: rellenar, bola, cascadas y flujos sueltos

- **Rellenar sin derrames** (como el Floodfill de Axiom): `/komaedit fluido rellenar` llena de agua o lava el hueco del clic hasta un nivel (el del clic, `clic+n`, una altura o `borde`, lo más alto que aguanta) **solo si está cerrado** por los lados y por debajo. Si se escaparía, no pone nada y dice **por dónde**: lo más estrecho del camino del agua hasta la salida, comprobado tapándolo («tápalo y cerrará»), y hasta qué altura sí cierra, con un botón para llenar hasta ahí. En el mundo, durante 10 s, partículas en el hueco y por el camino del agua. Límite de bloques (`-l`), radio de lo que se mira (`-r`), direcciones (`-d`: de lado, hacia abajo y en diagonal) y anegar lo que lo admite (`-w`).
- **Bola de fluido:** `/komaedit fluido bola` pone una esfera de agua, lava o nieve en polvo en el clic, con **solo fuentes** (`-s`), **solo el aire** (`-a`) y **cerrar bordes** (`-c`): quita lo que se derramaría hasta que todo lo que queda lo aguanta el terreno, sin flujos sueltos. Sin `-s` pone también las corrientes que saldrán de ella, ya quietas.
- **Cascadas y ríos cortos:** `/komaedit fluido cascada` mete la fuente en el borde que pulsas, la deja caer y abre una **poza** abajo para que no se extienda (más pequeña o hundida si el suelo no la cierra). Con dos puntos o más (P), un **río corto** que nunca sube (corta el terreno si hace falta), salta en cada escalón y pone orilla donde el terreno de al lado queda más bajo. Si alguna corriente se alejaría más del margen (`-r`), no pone nada y señala dónde.
- **Quitar flujos sueltos:** `/komaedit retocar sueltos` (o `/komaedit fluido limpiar`) quita de la selección las corrientes que no salen de ninguna fuente (las que el juego secaría al tocarlas); con el pincel, `pincel retocar <radio> sueltos`, alrededor de cada clic.
- Las corrientes salen de una **simulación con las reglas del juego** (`FlowableFluid`: caer, extenderse perdiendo nivel, preferir el desnivel más cerca, agua infinita, la lava más corta salvo en el Nether), así que se ven en la vista previa y se deshacen con `//undo` junto a todo lo demás.
- Todo por el motor común: lectura repartida entre ticks, cálculo en un worker, vista previa con `-v`, confirmación si es grande, progreso, `cancel` y un solo `//undo`. Permisos `komaedit.build.fluid.fill` y `.fluid.clean` (básico) y `.fluid.ball` y `.fluid.fall` (intermedio). En el Studio, una tarjeta en Utilidades, **Poner agua o lava**, con tres modos (Rellenar hueco, Bola y Cascada: cada uno enseña solo sus ajustes y sus presets, como Piscina, Una capa, Charca, Excavar o Manantial), y el modo **Quitar flujos sueltos** de **Retocar**, con la selección o con el pincel. `ToolCard.modeTarget` deja que cada modo trabaje sobre algo distinto (la cascada sigue los puntos; el relleno y la bola, el clic).
- Código: paquete `fluid` (`FloodFill`, `FlowSim`, `FluidBall`, `Cascade`, `LooseFlows`, sin Minecraft, y `FluidService`/`LeakMarkers` en el servidor); `BlockKinds` sabe qué se lleva el agua (`washable`, la regla de `canFill`) y el nivel de cada líquido. Pruebas: hueco cerrado contra uno con un hueco en el muro y otro con un agujero en el suelo (el punto de fuga exacto, tapable), niveles, límite, direcciones, anegar, lava, la simulación (rombo de 7 bloques, hacia el desnivel, agua infinita, lava y Nether), bola con bordes cerrados, cascada con poza (también en pendiente) y su derrame sin ella, río que nunca sube con cortes y orillas, flujos sueltos y //undo del relleno y de la cascada con el historial de WorldEdit. Renders fuera del juego en `docs/renders/fluidos/` (lago rellenado, lago con fuga, cascada, río). Nada probado aún dentro de Minecraft.
### Selección a mano: lazo y pincel, como en Axiom

- **Lazo.** En el Studio, **Herramientas → Utilidades → Seleccionar → Lazo**: se rodea con el ratón lo que se quiere y al soltar se selecciona lo que se ve dentro, sin lo tapado. **Profundidad**: solo la superficie, de 1 a 64 capas hacia dentro desde la cara que se ve o **hasta el fondo** (hasta salir de la materia). **Lo no sólido**: apagado, el lazo atraviesa plantas, flores y agua y coge lo de debajo; encendido, las coge. Lo calcula el servidor con rayos desde la cámara de cuando se empezó, por una rejilla que se afina donde lo que se ve está lejos o de canto (sin huecos), en tramos de como mucho 8 ms por tick.
- **A mano alzada.** **Mano alzada** (el pincel de selección): se pinta la selección arrastrando sobre el mundo con una esfera, un cubo o un octaedro de radio 0 a 16; coge lo que hay (nunca el aire) y cambia al momento, con su círculo bajo el cursor.
- **Sumar, restar e intersecar.** Sin tecla, cada lazo o trazo es una selección nueva; con **Mayús** se suma, con **Ctrl** se resta (en el pincel, borra) y con **Alt** se queda lo común. Ahí Mayús y Ctrl no mueven al jugador y la vista no se mueve mientras se dibuja; **Esc** descarta el lazo.
- **Deshacer, ampliar, reducir, invertir.** **Aplicar** de la tarjeta (y `/komaedit sel grow|shrink|complement|box|clear`) amplía o reduce de 1 a 16 bloques, invierte, pasa a caja o quita la selección; en volumen o **por la superficie** (`-s`, columna a columna sobre el terreno o la fachada que se ve: bajo un árbol sigue el suelo). **Deshacer trazo** y `/komaedit sel undo` vuelven atrás el último lazo, trazo u operación (los 16 últimos). Valen también con una caja o una esfera de WorldEdit.
- **Una selección de WorldEdit de verdad.** WorldEdit no tiene regiones de bloques sueltos y KomaEdit trae la suya: `//set`, `//replace`, `//count`, `//walls`, `//faces`, `//hollow`, `//deform`, `//setbiome`, `//copy`, `//cut`, `//move`, `//stack`, `//regen` y todo lo de KomaEdit que trabaja sobre la selección la usan bloque a bloque; `//overlay`, `//naturalize`, `//flora` y `//forest`, por sus columnas; `//expand` y `//contract` se adaptan (estirar cada bloque, recortar desde el borde) y `//shift` la mueve. La máscara `#sel` de WorldEdit acepta solo lo seleccionado: `//gmask #sel` limita cualquier edición a ello. `//line` y `//curve` no la admiten; la varita o `//pos1` la cambian por una caja.
- **Se ve como las guías de la vista previa:** su contorno (las aristas donde dobla) con el número de bloques encima y las medidas de su caja. Muy grande (más de 200 000 bloques), solo la caja y el número.
- **Límites:** 1 000 000 de bloques seleccionados (o `maxBlocksPerOperation` si es menor; 2 000 000 con `komaedit.limit.unrestricted`); lazos de hasta 512 puntos, 250 000 rayos y 256 bloques de alcance, y el servidor rechaza una cámara a más de 8 bloques de los ojos. Permisos nuevos `komaedit.select.lasso`, `brush`, `grow`, `shrink`, `complement`, `undo`, `box` y `clear` (paquete básico).
- Código: `selection` (`BlockSet`, `LassoCamera`, `LassoPolygon`, `LassoProjection`, `BrushShape`, `SelectionMorphology`, `SelectionCombine`, `SelectionHistory`, `SelectionOutline`, sin Minecraft; `SelectionToolService`, `SelectionNetwork`, `ServerVoxels` y los paquetes `selection_lasso`, `selection_brush` y `selection_outline`), `worldedit.BlockSetRegion` y `BlockSetSelector`, `studio.tools.SelectionCard`, `studio.world.LassoDraw` y `SelectionStroke`. Pruebas: `LassoProjectionTest` (cámara sintética: sin huecos de cerca, de lejos y de canto, lo tapado, la forma, la profundidad, lo no sólido, trozos sin cargar, límites, por tramos), `SelectionOperationsTest` y `BlockSetRegionTest` (visitantes de WorldEdit, `#sel`, columnas, `//expand`, `//contract`, varita). Renders del lazo sobre un terreno y maquetas de la tarjeta en `docs/renders/seleccion/`. Nada probado aún dentro de Minecraft.

## 1.9.1 (estable, 2026-10-21)

### Bienvenida guiada: lo primero que ve quien abre el Studio

- **Cinco pasos sobre el mundo de verdad, en un par de minutos.** La primera vez que alguien abre el Studio sale **Primeros pasos en el Studio**: plantar un árbol con un clic donde apunta el cursor, moverlo con el gizmo y colocarlo, levantar una montaña con el sello de relieve y cambiarle la semilla, pintarla con el preset **Cumbres** del pincel de pintura y deshacer desde el historial. Cada paso enseña algo que se usa siempre: elegir, ver antes de colocar, confirmar y deshacer.
- **Una burbuja corta junto a lo que hay que tocar**, que lleva un borde de acento con una luz que le da la vuelta: en qué paso va, una frase de qué hacer y por qué, y **Saltar paso** y **Saltar bienvenida**. Va sobre el mundo, al lado del panel, sin tapar controles. Cada paso avanza solo cuando el jugador lo hace (el fantasma sale, se mueve, se coloca, el pincel pinta, se deshace…); si se va a otra herramienta, espera y sigue donde iba.
- **Segura en cualquier servidor.** Nada se coloca sin confirmar: durante la bienvenida Construir va con vista previa y los pinceles con la vista previa de cada clic, que se aplica o descarta desde la burbuja; al acabar, saltarla o cerrar el Studio vuelve lo que tenías. Sin el permiso de un paso, ese paso se salta solo y se dice; en supervivencia o sin permisos de construir solo enseña, con **Siguiente**, sin mandar nada. La entrada y el paso de colocar avisan de que `Ctrl+Z` lo deshace todo.
- **Sale una vez por jugador** (queda en `config/komaedit/studio.json`) y se vuelve a lanzar desde la chuleta (`F1` o `?`, **Bienvenida guiada**) y con **`/komaedit tutorial`** o **`/komaedit bienvenida`**, que abren el Studio con ella. En español e inglés.
- Código: `WelcomeTour` (máquina de estados sin Minecraft), `WelcomeGuide` (enganche con `StudioView`) y `WelcomeBubble` (dibujo); anclas con nombre en `StudioUi` para señalar controles; paquete `studio_welcome` del servidor al cliente para la orden. Pruebas: `WelcomeTourTest` (avanzar con la acción real, saltar, sin permisos, supervivencia, relanzar), `StudioWelcomeTest` (el recorrido entero con los controles, que nada se manda sin vista previa ni sin Aplicar, que se guarda que ya se vio y que al cerrar vuelve lo de antes) y su sitio junto al panel; contraste en los cuatro temas. Maquetas de cada paso a 1080p con GUI 3 y a 854×480 con GUI 2, en español e inglés, en `docs/renders/studio/bienvenida/`; la chuleta, regenerada. Nada probado aún dentro de Minecraft.

### Pasada de calidad sobre lo que entró desde la 1.5.0

- **El clic del Studio en el mundo llega al servidor.** El paquete «donde haces clic» (`studio_aim`) nunca se había registrado: el cliente se lo callaba, así que colocar un árbol, una roca, un texto o un plano con un clic, o pintar arrastrando con el Studio abierto, iba al centro de la pantalla y no al cursor. Ahora se registra, se apunta antes que la orden que va detrás (otro `execute` lo dejaba para después de ella) y se olvida al salir y al parar el servidor.
- **Sin expulsiones por spam.** Minecraft echa a quien no es OP si manda más de una orden por segundo de media, y el pincel que sigue a su tarjeta del Studio mandaba `pincel actualizar` a cada cambio (pulsando «+» cada 0,35 s, unos 16 clics bastaban); la vista previa en vivo, una cada 0,7 s. Ahora las dos dejan al menos 1 s entre órdenes y el último cambio sigue llegando.
- **La documentación se lee entera.** Un bloque de ejemplos sin cerrar en «Superficie» ponía del revés, en GitHub, todo lo que venía después (desde Texturizado). El índice tiene las tres secciones que faltaban (Escalar y girar el portapapeles, Pinceles de modelado y Biblioteca de planos) y ya no habla de las etapas Modificadores, Material ni Envejecer.
- **Fuera lo que dejaron los rediseños:** 15 claves de idioma sin uso (Fusión y Kitbash, «Al chat», «Actualizar» de Planos, la etapa Estructuras, el rango de los números de antes…), los iconos y colores de las etapas Modificadores y Material, métodos y constantes sin uso y las maquetas viejas de `docs/renders/studio/antes/`.
- **Build más rápido** (`./gradlew build --rerun-tasks`, de unos 3 min a poco más de 1 min, medido en un PC de 16 hilos): las pruebas se reparten entre varias JVM; los benchmarks del pincel y de la pintura solo corren con su variable (`KOMAEDIT_BRUSH_BENCHMARK`, `KOMAEDIT_PAINT_BENCHMARK`), y las exhaustivas (formas de `ezspline`, especies y semillas de árboles, los 80 PNG de sellos frente a sus recetas) pasan en cada build por una muestra fija y enteras con `KOMAEDIT_FULL_TESTS=1`.
- **Pruebas que no dependen del PC:** los nombres de bloque en español del caché de Loom solo se leen al pintar las maquetas. La foto del terreno de los pinceles reparte su presupuesto por tick con un reloj que se le pasa, y sus pruebas usan uno falso (en el CI fallaban con la máquina cargada); los límites de tiempo de reloj de las pruebas de rendimiento solo se comprueban con `KOMAEDIT_FULL_TESTS=1`. `NetworkRegistrationTest` exige que cada paquete esté registrado una vez y tenga su receptor al otro lado.
- Código: los rasterizadores de los renders de prueba comparten la lectura de texturas (`preview.TextureTiles`). Nada probado dentro de Minecraft.

### Ediciones enormes en servidores con gente

- **Ningún tick se va de las manos.** Todo lo que KomaEdit hace en el hilo del servidor (leer selecciones, colocar, pintar biomas, preparar vistas previas, pinceles…) sale de un mismo presupuesto por tick: `tickBudgetMillis`, 6 ms de serie. Baja solo si el servidor ya gasta casi todo el tick, y por debajo de 20 TPS se queda en el mínimo (`tickBudgetMinMillis`, 1 ms) hasta que se recupera. Antes cada parte tenía el suyo y podían sumarse (12 ms la colocación, 4 la lectura, 5 los pinceles…).
- **La colocación ya no lo escribe todo al final.** WorldEdit guarda en un búfer todo lo que se coloca hasta cerrar la sesión, y deja la luz, los vecinos y el envío a los clientes para ese momento; KomaEdit no lo vaciaba, así que una edición enorme caía entera en el último tick (con un millón de bloques, varios segundos de servidor parado) y nadie veía nada hasta entonces. Ahora coloca por ventanas que pasan al mundo con su luz, vecinos y envío dentro del presupuesto, agrupadas por chunk y sección: los bloques aparecen poco a poco y sigue siendo un solo //undo.
- **Cola justa.** El trabajo pesado se reparte por turnos entre jugadores en cada tick: una edición de millones de bloques no bloquea las pequeñas de los demás. Si ya colocan `maxConcurrentJobs` ediciones, la tuya espera su turno en vez de rechazarse («la cola de KomaEdit está llena»): la barra y el pie del Studio dicen el puesto y cuándo empezará, y `/komaedit cancel` la saca de la cola.
- **El plan de una edición enorme ya no ocupa gigas.** Por encima de 131 072 bloques (`planCompressAboveBlocks`) se guarda comprimido por páginas con paleta, como las secciones de un chunk: un relleno de 20 millones de bloques pasa de 310 MB a 4 MB, y montarlo, de unos 2 GB de pico a menos de 100 MB. Si aun así pasa de `planMemoryMegabytes` (128 MB), el resto va a un archivo temporal que se borra solo.
- **Límites claros antes de empezar.** Si una edición pasa del límite del servidor, de lo que KomaEdit lee de una vez o de tu `//limit` de WorldEdit, se dice antes de leer nada: cuántos bloques tiene, cuál es el límite y en cuántos trozos partirla. Con una selección en caja, los trozos vienen listos: **[trozo 1] [trozo 2] …** o `/komaedit trozo <n>`. Antes, el `//limit` paraba la edición a medias.
- **`/komaedit jobs` para administradores** (permiso `komaedit.admin.jobs`, en el paquete admin): TPS, milisegundos por tick, lo que usa KomaEdit y una línea por jugador con su fase, bloques y tiempo, con botones para **pausar**, **reanudar** y **cancelar**. Una edición en pausa termina la ventana que vaciaba, deja su sitio en la cola y sigue donde iba al reanudarla.
- **Arreglado:** las instancias del Studio (Construir) apuntaban el bloque de antes de colocar en vez del colocado, porque se leía el mundo con lo escrito aún en el búfer de WorldEdit; ahora se lee al acabar cada ventana.
- Las operaciones sobre la selección ya no se cortan en 1,5 millones de cambios para quien no tiene límite (`komaedit.limit.unrestricted`), y su plan se monta en el hilo del cálculo, no en el del servidor. La lectura de la selección cuesta un tercio menos por bloque.
- Código: `performance.TickBudget`, `FairShare`, `JobQueue`, `QueueEstimate`, `RateMeter` y `ServerWork`; `edit.PlacementRun`, `PlanPages`, `PlanSpill` y `EditLimits`; `region.RegionReader` y `SelectionParts`; `command.JobCommands`. Explicado en `docs/ARCHITECTURE.md` («Presupuesto por tick, cola y memoria»). Pruebas con reloj de mentira: el presupuesto se respeta (también por debajo de 20 TPS), el reparto es justo y la pequeña no espera a la grande, la cancelación en cada fase, el plan comprimido y el volcado a disco dan exactamente las mismas entradas, el //undo cubre todo lo colocado (también cancelando a media ventana) y los avisos de límite. `./gradlew benchmark` (o `KOMAEDIT_FULL_TESTS=1`) mide las fases con 1, 5 y 20 millones de bloques; en cada build solo corre lo que no depende del reloj (tablas en `docs/MOD_DOCUMENTATION.md`, «Rendimiento»). Nada probado aún dentro de Minecraft.

## 1.9.0 (estable, 2026-10-21)

### Temas de color del Studio (el rojo ya solo es peligro)

- **Cuatro temas, Pizarra de serie.** El acento rosa sobre gris muy oscuro deja paso a **Pizarra** (grises azulados y acento azul lapislázuli). Se pueden elegir también **Prismarina** (azul de mar y turquesa), **Bosque** (musgo y verde salvia) y **Clásico** (claro, con la piedra y el texto del inventario y el morado de los encantamientos). Pizarra va de serie porque el azul no se confunde con ningún estado, se aleja de la madera, la tierra y la hierba del mundo de al lado y es el acento que se espera en un editor.
- **Se elige en el Studio y en los ajustes.** En la chuleta (`F1` o `?`) hay una fila **Tema** que lo cambia al momento; también desde `Ctrl+K` («tema») y en `/kegui ajustes` → **Tema del Studio**. Se recuerda por jugador en `config/komaedit/studio.json`.
- **Colores con reglas.** Todo el texto llega a WCAG AA (4,5:1) en los cuatro temas, también la fuente de píxel a GUI 2; las marcas de selección, a 3:1. El rojo queda para peligro (borrar, cancelar, errores), el ámbar para aviso y el verde o turquesa para éxito, lejos del acento. El punto del icono de vista previa en vivo pasa a verde y el holograma oculto se tacha en el color del icono, sin rojo.
- **Estados por la forma.** Lo elegido lleva su marca de acento (también las pastillas, con una barra debajo); lo que está bajo el ratón, un borde en botones y pastillas; un botón desactivado va hueco, solo con su contorno, en vez de parecer uno normal con el texto gris.
- **Miniaturas más legibles.** Las de especies, tejados, rocas, sellos, planos y variaciones van sobre un fondo propio, más claro y neutro que la tarjeta: el abeto ya no se pierde en los temas oscuros. La huella de **Pintar terreno** pasa de una mancha clara sobre un cuadro casi negro a una mancha de hierba que se transparenta, sobre ese mismo fondo.
- **Lo nuevo del Studio, con fichas.** Las tarjetas de variación (encendidas: tintadas, con barra de acento y el pulsador a la derecha), la leyenda del mundo, los extremos que salen al arrastrar un número, la galería de sellos y las muestras de Pintar terreno usan las fichas y pasan el contraste en los cuatro temas. Los colores de las guías del ratón en el mundo (las caras de la caja de selección) y del resto de lo que se dibuja en el mundo quedan como fichas fijas `WORLD_…`: no siguen al tema, porque su fondo es el mundo.
- De paso: las teclas de las etapas en la navegación iban en el gris de lo desactivado (no llegaban al contraste); ahora van en el de las notas.
- Código: los colores del Studio son **fichas** con nombre en `StudioTheme` (fondo, superficie, tarjeta, borde, foco, acento, acento suave, texto sobre el acento, texto, texto secundario, notas, desactivado, éxito, aviso, peligro, fondo de miniatura…), rellenas por el tema elegido (`StudioPalette`) con `StudioTheme.use`. `WHITE` desaparece: `TEXT_STRONG` sobre fondos y `ON_ACCENT` sobre el acento; `ACCENT_TEXT` es el acento como texto o icono. Ningún color se escribe a mano fuera de las fichas: lo vigila `StudioThemeTokensTest` (los colores del mundo de las miniaturas van en constantes con nombre). `StudioThemeContrastTest` mide cada pareja texto/fondo de cada tema, la forma de cada estado (también la tarjeta de variación encendida y apagada) y, además, cada texto del Studio pintado de verdad con cada tema en 31 pantallas a 1080p y a 854×480 (variaciones, sellos, Pintar terreno, la ayuda de un número, el arrastre y la leyenda del mundo incluidos); `StudioThemeSwitchTest` prueba el cambio desde la chuleta, la paleta y las preferencias. Maquetas de Herramientas, Árbol, Tejado, Planos, Variaciones, Sello y Pintar terreno con cada tema, cinco comparativas de los cuatro temas y la hoja de fichas en `docs/renders/studio/temas/`; las demás maquetas, regeneradas con Pizarra. Nada probado aún dentro de Minecraft.

### Biblioteca de sellos de relieve: la forma fácil de hacer terreno

- **80 sellos de serie en 14 categorías** (antes 20): montañas y picos, cordilleras, colinas suaves, mesetas y mesas, acantilados y escarpes, cañones y gargantas, cráteres y calderas, volcanes, dunas, islas y atolones, terrazas y bancales, glaciares y morrenas, rocas y peñascos, y detalle (arrugas, grietas, cárcavas, arroyos…). Generados por código con ruido por capas, crestas y valles y con la **erosión hidráulica y térmica del terraformado horneada**: tienen cauces, crestas y faldas de derrubios en vez de conos lisos, y las dunas su cara de sotavento a 33°. Cada uno baja suave a su gris neutro antes del borde. Los 20 nombres de antes siguen valiendo.
- **Van ya hechos dentro del jar** como PNG de 16 bits (unos 1,6 MB): se leen en milisegundos y el cliente y el servidor ven exactamente el mismo sello. Generarlos al arrancar costaría unos 12 s de CPU la primera vez y la erosión podría salir algo distinta en otra Java. Una prueba comprueba que los PNG son los de las recetas.
- **Cada clic, distinto:** de la semilla del pincel y el número de clic salen a la vez giro (±25°), escala (±20 %), espejo y un ruido fino que mueve las crestas, según la variación (`-x`, 60 % de serie). **Mayús+F** da una semilla nueva; `-s` la fija y `-k` la bloquea para repetir exacto. En el Studio, **Azar** y **Bloquear semilla**.
- **Modos de mezcla:** sumar, restar, **máximo** (no hunde lo que ya está más alto: las montañas que se pisan no se apilan), **aplanar a la altura del sello** (antes aplanaba hacia la altura del clic) y **suavizar** (funde bordes y costuras). `elevar`, `bajar` y `aplanar` siguen valiendo.
- **Materiales por categoría:** sin paleta (o con `auto`), la de la categoría del sello, y se puede cambiar. Paletas nuevas `alpino`, `costa`, `rocoso`, `isla`, `bancal`, `ceniza` y `glaciar`, y la cumbre relativa `cumbre@70%`: la nieve sale en el tercio de arriba de la montaña estampada, esté a la altura que esté, y nunca en un llano ni en un hoyo.
- **Altura natural:** sin escribir la altura, la del sello para ese radio (una colina sale baja, un pico alto).
- **Galería del Studio:** miniaturas en color con sombreado (nieve, arena, estratos, agua alrededor de las islas), una categoría a la vista, buscador en todas a la vez (Intro elige el primero) y favoritos con la estrella o el clic derecho, guardados en `studio.json`. El tooltip de cada sello es corto y sale debajo de la miniatura, y el pie dice el sello, el modo y la semilla en vez de repetir «Al pincel». Presets nuevos Cordillera y Cañón; Lomas en modo máximo.
- `/komaedit terreno sellos` los lista por categoría; `sellos <categoría>` los explica; `sellos exportar <sello>` (administración) deja una copia en `config/komaedit/heightmaps` para retocarla. Los de serie ya no se copian a esa carpeta (se crea con un `LEEME.txt`), y las plantillas que escribía la 1.8, si siguen sin tocar, ya no tapan a los sellos nuevos del mismo nombre.
- **API** para otras herramientas (el pincel de pintura con sellos): `StampLibrary.all()`, `thumbnail`, `get`, y `StampVariation`/`StampPlacement` para muestrear con giro, escala, espejo y semilla. Explicada en `docs/ARCHITECTURE.md`.
- Pruebas: cada sello carga del jar con el borde en su gris neutro, coincide con su receta y es determinista por semilla; ningún par se parece más de 0,97 (con giros cada 15° y espejo); los cinco modos; la variación por clic y la semilla bloqueada; la colocación (giro, escala, espejo, ruido fino); paletas por categoría y cumbre relativa; plantillas de la 1.8; galería con buscador y favoritos. Renders en `docs/renders/terreno/` (hoja de contacto y tres paisajes hechos solo estampando) y maquetas en `docs/renders/studio/`. Nada probado aún dentro de Minecraft.

### Lo que pidió el autor tras probar la 1.8.0: que el Studio se entienda y todo se haga con el ratón

- **Modificadores y Material, dentro de Figuras.** Solo valían para la figura y, como etapas aparte, obligaban a saltar entre tres pantallas y parecían afectar a todo. Figuras tiene ahora, de arriba abajo, **Tamaño**, **Material** (el bloque con su cuentagotas y un interruptor **Degradado**) y **Variaciones**, con lo poco usado en **Más ajustes**. Las etapas pasan a ser siete: `1` Herramientas, `2` Trayectoria, `3` Figuras, `4` Color, `5` Planos, `6` Recetas y `7` Instancias; quien las tenía guardadas abre en Figuras.
- **Variaciones con nombre de lo que hacen.** Lo que era «escala inicial y final, espaciado, torsión total, curva, fusión, conformado, kitbash» es ahora **Afinar**, **Retorcer**, **Otra figura encima**, **Pegar al terreno** y **Repetir lo copiado**: cada una es una fila con un dibujo hecho con el generador de verdad, una frase de lo que hace y un interruptor; se pone de un clic con un valor que se nota (40 % al final, una vuelta…) y sus controles salen debajo. Las estructuras solo ofrecen pegar al terreno. «Pegar al terreno» al suelo o al techo se ve ya en el holograma. Las recetas de antes se leen igual.
- **Cada control se explica solo.** Al pasar el ratón, todos los números de todas las etapas dicen qué le pasa a lo que construyes («Lo ancha que se abre la copa», «Cuántas ramas salen del tronco»), sin banderas ni nombres internos, y sus extremos en palabras («de estrecha a ancha»); sobre el número, la versión corta. Al arrastrar, la fila enseña los extremos a cada lado. Los gestos los dice el pie. Una prueba exige que cada ajuste nuevo traiga su explicación.
- **El pie dice qué hace cada clic.** Con el ratón sobre el mundo, la línea de debajo del pie dice qué hace un clic en esta etapa, y al dejarlo quieto sale arriba a la izquierda la leyenda entera. La chuleta (`F1`) lista los gestos del ratón.
- **Todo con el ratón, sin cerrar el Studio.** Seleccionar arrastrando una caja y ajustarla tirando de sus caras, con medidas (como la Box Select de Axiom), y doble clic para la selección mágica; poner, arrastrar y meter puntos de la trayectoria también desde Figuras; pintar con el pincel de la mano manteniendo el clic; **Alt+clic** en un bloque lo pone de material (figura, herramienta o degradado de Color). Antes la selección solo se hacía fuera del Studio con //pos1 y //pos2 y los pinceles solo con el Studio cerrado.
- **Remates del #65.** Los planos se colocan con un clic, como los árboles; el texto colocado con clic se orienta según la cara pulsada (pared, suelo o techo); el pincel de estampar sigue a la etapa Planos (otro plano u otro radio le llegan solos), y al rehacerse el fantasma en vivo el de antes sigue a la vista hasta que el nuevo está listo, sin el parpadeo de un fotograma.
- **Clics de las tareas típicas** (`TaskClicksTest`, antes → ahora): plantar un árbol, 4 → 4 (2 la siguiente vez); tejado sobre una casa seleccionada, 4 → 4, y sin selección previa ya no hay que cerrar el Studio (un arrastre); un río con una trayectoria, 7 → 7; estampar planos, 3 → 3, y ahora se estampa en el mundo con el Studio abierto; **hacer una figura y variarla, 9 clics y 2 arrastres → 8 clics**.
- De paso: textos que contestan a quien abre el Studio por primera vez (Figuras sin puntos dice cómo ponerlos; Recetas e Instancias dicen para qué son; «Cerrar anillo» y «Exportar» ya no se cortan), dos ayudas que solo repetían su etiqueta y las cifras de bloques de las instancias con separador. La tarjeta **Pintar terreno** también dice qué le pasa al terreno con cada número y sus extremos, y deja **Bloquear semilla** en Más ajustes (a la vista: paleta, huella, degradado, radio, fuerza y semilla).
- Código: `FigureVariation`, `VariationThumbnails`, `ControlHelp`, `SurfaceConform` (sin Minecraft, para el servidor, el cliente y las pruebas), `StudioView.worldAction`, `BoxSelect`, `PathDrag`, `BrushStroke` y `MeshHandover`; los pinceles y la colocación apuntan con `StudioAim`. Pruebas JUnit de todo ello (variaciones, ayudas de cada control, caja y caras, puntos, trazo, relevo de mallas, orientación del texto, pincel de estampar, cuentagotas, qué hace cada clic en cada etapa) y maquetas nuevas en `docs/renders/studio/`. Nada probado aún dentro de Minecraft.

### Pintar el terreno con un pincel

Lo pidió el autor pensando en los que empiezan: un pincel como el de los sellos de relieve, pero para pintar, con semilla como en Axiom y un degradado dentro de la pincelada; hasta ahora pintar bonito solo se podía sobre una selección.

- **Nuevo `/komaedit pincel paint` (alias `pintar`)**: recolorea la superficie con un degradado de la paleta sin cambiar alturas. Mantener el clic derecho y arrastrar pinta a lo largo del trazo, y **todo el trazo es un solo //undo**. Sin escribir nada más pinta hierba en lo llano y piedra en lo empinado.
- **Huella:** un círculo, un cuadrado o cualquier sello de relieve (de serie o un PNG propio) como máscara de intensidad, con la dureza del borde (`-u`).
- **Cuatro degradados:** por pendiente (de serie), por altura (la franja se mide sola en el terreno de alrededor al empezar el trazo, o con `-y`), por ruido (manchas con la semilla) y por la huella (del centro al borde). Mezcla tramada entre tonos vecinos y fronteras movidas con ruido (`-j`): sin bandas.
- **Pasadas que acumulan:** la fuerza es la de un trazo, como la opacidad de un pincel de dibujo; los toques que se solapan no se suman y cada pasada empuja un poco más hacia el tono, sin saltar del primero al último. Lo que no es de la paleta se cubre poco a poco y el borde se funde.
- **Semilla a la vista, como en Axiom:** F pone otra (🎲) y Mayús + F la bloquea. Libre, cada clic gira la huella y cambia un poco su tamaño; bloqueada, el mismo trazo pinta lo mismo.
- **Qué toca:** solo la superficie (`-d` capas, `-t` todo el volumen), también escaleras y losas con su forma (`-c` para no), solo terreno natural y la paleta para no repintar casas (`-x` cualquier bloque), `-b` una lista de bloques y `-m` una máscara de WorldEdit.
- **Paletas de serie del pincel:** `hierba_piedra`, `bosque`, `musgo`, `nevado`, `cumbres`, `costa`, `desierto`, `mesa` y `volcanico`; vale cualquier paleta de KomaEdit (`##Nombre`, `#guardada`, una lista).
- **Studio:** tarjeta **Pintar terreno** en Herramientas, junto al sello de relieve, con la muestra del degradado de cada paleta, la miniatura de cada huella, presets (Ladera, Cumbres, Manchas, Desierto), **Azar** y **Bloquear semilla**; lo demás, en Más ajustes. El pincel sigue los cambios de la tarjeta y, si la semilla está en automático, conserva la suya. Una tarjeta puede acortar sus galerías (`ToolCard.galleryRows`) para que sus ajustes quepan a la vista.
- **Rendimiento:** paleta, huella, máscaras y ruidos se preparan una vez por pincel; ningún clic lee del disco. Tandas de toques con foto repartida entre ticks, cálculo en un worker propio y escritura con presupuesto por tick. Un toque cuesta en el worker unos 0,4 ms con radio 8 y 2 ms con radio 16.
- Código: paquete `brush.paint` (lógica pura con pruebas: `PaintFootprint`, `FootprintLibrary`, `PaintPainter`, `PaintStroke`, `PaintConfig`; en el juego `PaintBrush`, `PaintStrokes` y `PaintOperation`). Pruebas JUnit de la huella y la máscara de intensidad, de cada degradado, de la acumulación por pasadas y de que un trazo no se suma, de la trama, de las máscaras y las capas, de escaleras y losas, del determinismo con la semilla bloqueada, de BrushSync con cada ajuste de la tarjeta y del tiempo de un trazo largo. Renders en `docs/renders/paint/` (`KOMAEDIT_RENDER_DIR=<carpeta> ./gradlew test --tests "*PaintRenderDump"`) y maquetas de la tarjeta en `docs/renders/studio/`. Nada probado aún dentro de Minecraft.

## 1.8.0 (estable, 2026-10-20)

### Lo que pidió el autor tras probar la 1.7.0: trabajar más deprisa

- **Presets que no rompen la copa.** Cada preset (Joven, Viejo, Azotado, Pelado; los de rocas, tejados, sello de relieve, texto y nieve) deja la herramienta en un estado completo y conocido: lo que no define vuelve al de serie de la especie o el tipo. Antes solo tocaban algunos valores y el resto se quedaba con lo del preset anterior: tras «Pelado» la densidad de copa seguía en 0 aunque se eligiera «Joven». Se conservan la especie o el tipo, los materiales, los textos, la semilla y los interruptores de cómo se coloca (vista previa en cada clic, reemplazar…). La pastilla del preset puesto sale marcada, y un preset del sello quita el sello propio escrito (si no, la orden seguía usándolo).
- **Vista previa en vivo, encendida de serie.** Construir enseña la vista previa (el fantasma del gizmo en árboles, rocas, texto…) y, mientras se ve, cada cambio de un ajuste la rehace sola a los 0,35 s (como mucho una vez cada 0,7 s y nunca mientras el servidor calcula la anterior). El fantasma nuevo sale donde dejaste el anterior, con su giro y sus opciones. En Figuras, el fantasma de lo construido sigue también a la figura (hasta 250 000 bloques). Antes estaba apagada de serie y, encendida, abría vistas previas por su cuenta. Quien tenía guardado «sin vista previa» de la 1.7.0 (lo de serie) pasa una vez a en vivo.
- **El pincel se entera de los cambios del Studio.** Lo que cambies en la tarjeta del pincel que hiciste (Al pincel de árbol, roca y bioma, y el sello de relieve) le llega al momento con la nueva `/komaedit pincel actualizar`, que solo cambia el pincel que ya está en la mano y avisa en la barra de acción. Antes había que volver a pulsar Al pincel: quitar «Vista previa en cada clic» no se lo quitaba.
- **Pinceles más ágiles con cualquier paleta.** Medido antes de tocar nada (`BrushPaletteBenchmarkTest`, radio 10): lo que dependía de la paleta crecía con su tamaño en las máscaras (1,4 ms por clic con `##Magma` frente a 0,3 con un bloque) y las paletas guardadas se leían del disco en cada uso. Ahora cada pincel recuerda su paleta resuelta, lo que pone cada entrada sobre cada estado y sus máscaras sencillas (se rehacen solo al reconfigurarlo, también desde el Studio); los ids del mundo no se copian para compararlos; las máscaras con muchos bloques los buscan en un conjunto, y las paletas guardadas no se releen mientras el archivo no cambie. Pintar con una máscara de `##Magma` baja de 1,38 a 0,35 ms, desplazar paleta de 0,36 a 0,19 ms y leer una paleta guardada anidada de 0,44 a 0,17 ms. Además, la foto del terreno de cada clic aprovecha todo el presupuesto del tick: un pincel de radio 12 empieza a calcular en un tick en vez de en dos o tres. El ruido (`-n`) y la luz de los bloques que alumbran siguen costando lo mismo: es el cálculo del ruido y la iluminación de Minecraft.
- **Colocar con el ratón.** Con el Studio abierto, un clic en el mundo pone ahí el árbol, la roca o el texto (rayo desde el cursor, no desde el centro de la pantalla) y el pie dice «Donde haces clic» y luego «Clic en x, y, z». Con un fantasma a la vista, un clic lo lleva a donde apunta el cursor y arrastrando se mueve por el terreno; el gizmo sigue sirviendo para afinar. Fuera del Studio, todo como antes.
- **Sin perder herramientas con el inventario lleno.** El pincel de Minecraft del esculpido (`/komaedit sculpt`) y del brush de figuras ya no se tira al suelo: va a la mano si está vacía o a un hueco, y si no cabe, un aviso dice que hagas sitio. Los pinceles de KomaEdit y la supervarita ya iban siempre en la mano.
- **Fuera la figura Mandala** (del Studio, `/komaedit mandala`, la ayuda, los permisos y la documentación). Una receta guardada con ella se salta con el aviso de siempre de receta ilegible y las demás se siguen cargando.
- **Fuera la etapa Envejecer del Studio.** Queda la orden `/komaedit weather` (`envejecer`), documentada como avanzada. Las teclas de las etapas pasan a ser del `1` al `9`: `7` Planos, `8` Recetas y `9` Instancias.
- De paso: en una herramienta de trayectoria o selección sin ninguna de las dos, el pie decía «Donde miras»; ahora dice «Sin selección».
- Código: `ToolCard.apply` parte de los valores de serie; `LivePreview` rehace solo la vista previa pedida (`arm`) y `GhostSession.follow` deja el fantasma nuevo donde estaba el anterior; `BrushSync` sigue al pincel de la mano por su id; `StudioAimPayload` y `StudioAim` llevan el clic al servidor (árbol, roca y texto lo usan con el Studio abierto); `ToolHandout` entrega herramientas sin tirarlas. Pruebas JUnit de cada arreglo (presets encadenados, preferencias, vista en vivo, pincel con cada opción de cada tarjeta comprobada con el analizador del servidor, clic en el mundo, entrega con el inventario lleno, receta con Mandala) y maquetas nuevas en `docs/renders/studio/`. Nada probado aún dentro de Minecraft.

## 1.7.0 (estable, 2026-10-20)

### Colocar con gizmo, como en Axiom

- **Lo que se coloca se mueve antes.** Con KomaEdit en el cliente, pegar (`/komaedit paste`, o **Ctrl+V** en el mundo), `place`, los planos, las figuras y estructuras de la trayectoria (también Construir del Studio), los árboles, las rocas, los tejados, el texto y las imágenes salen como **fantasma** translúcido con un **gizmo**: flechas por eje (rojo X, verde Y, azul Z), anillos de giro y un cubo central, del mismo tamaño en pantalla a cualquier distancia y resaltados al pasar el punto de mira. Lo que lee el terreno o la selección (terraformar, envejecer, texturizar, suavizar, hiedra, `scatter`…) sigue con su vista previa de siempre. Sin el mod nada cambia.
- **Mover:** arrastrando las flechas (de bloque en bloque) o el cubo (por el suelo) con el punto de mira, sin soltar el ratón ni cambiar de modo; con las flechas del teclado y RePág/AvPág (Mayús, de 5 en 5); con la rueda en la dirección de la mirada, y con **G**, a donde miras. En el Studio, con el cursor.
- **Girar y voltear:** Ctrl+R (90° en Y; Mayús al revés, Alt lo tumba), los anillos y Ctrl+F. Escaleras, troncos, puertas, raíles, `facing` y `axis` giran con él con la transformación de la simetría; tumbarlo solo se ofrece si todo el objeto lo admite.
- **Opciones a la vista:** apoyar en el suelo (Ctrl+B), conservar lo que hay (Ctrl+E) y pegar el aire (Ctrl+X), en la barra de acción, en el pie del Studio y en botones del chat.
- **Confirmar:** Intro o clic derecho coloca exactamente lo que se ve, en un solo //undo y con la barra de progreso; **Ctrl+clic** coloca una copia y sigue moviendo; Esc lo quita. El cliente solo manda la transformación: el servidor comprueba permisos, altura, borde, distancia, chunks cargados y dónde puedes construir, y lee el destino al confirmar con escrituras condicionales.
- **Ajustes:** **Colocar con gizmo** (Siempre, Con -v o Nunca) y **Rueda mueve el fantasma** en `/kegui ajustes`; las teclas, en Controles → KomaEdit (sin asignar de serie para no quitar la F ni la R a nadie; valen los atajos de serie).
- Nueva orden `/komaedit paste [-a] [-o]` (alias `pegar`), con el `//rotate` pendiente y los bloques con datos.
- Código: paquete `gizmo` (lógica pura con pruebas, adaptador de estados, red y `GhostService`) y `client.gizmo`; `PlanPreviewRenderer` dibuja también mallas con ancla y giro. Pruebas JUnit de la matemática del gizmo (rayo contra eje y plano, pasos de bloque, tamaño en pantalla, selección de piezas), de las 48 orientaciones y los estados (giros, volteos, combinaciones, idempotencia), de la colocación («lo que se coloca es lo que se veía», en las 48), de la validación del servidor, de la máquina de estados (mover, arrastrar, girar, confirmar, rechazar, cancelar, copias), de apoyar en el suelo, de las teclas y del pie del Studio. Renders fuera del juego en `docs/renders/gizmo/` y maquetas del pie en `docs/renders/studio/`. Nada probado aún dentro de Minecraft.

## 1.6.0 (estable, 2026-10-20)

### Procedural Studio: menos texto, más claro

- **Etapas en tres grupos:** Crear (`1` Herramientas, `2` Trayectoria, `3` Figuras), Ajustar (`4` Modificadores, `5` Material, `6` Color, `7` Envejecer) y Biblioteca (`8` Planos, `9` Recetas, `0` Instancias). **Cambian las teclas:** Herramientas pasa del `0` al `1`, y Estructuras deja de ser una etapa y es una familia de Figuras. La barra de arriba lleva el nombre de la etapa y los botones; ya no hay cabecera con subtítulo. Con la navegación en iconos, al pasar el ratón sale a su lado la lista con el nombre y la tecla de cada etapa.
- **El panel deja sitio al mundo:** de serie el 38 % del ancho (a 1080p con GUI 3 era la mitad), arrastrable desde su borde (con un asa) entre 230 píxeles y el 45 %; se guarda como parte de la pantalla y el clic derecho en el borde vuelve al de serie.
- **Ningún nombre cortado:** bajo las miniaturas, en las cuadrículas de herramientas y figuras y en los planos, el nombre va en dos líneas si no cabe, y la cuadrícula pone menos columnas si hace falta. Con un panel alto las galerías enseñan todas sus opciones.
- **Herramientas:** cuadrícula de iconos por grupos (Naturaleza, Tejados, Terreno, Utilidades y Modos) que se pliega al elegir una, dejando a la vista su nombre, sus recientes, la ★ y copiar la orden. El panel ya no enseña órdenes `/komaedit` ni descripciones largas: la ayuda va en tooltips cortos. Los ajustes esenciales salen a la vista y el resto en **Más ajustes** (plegado, con cuántos has cambiado); los presets, en una fila de pastillas.
- **Miniaturas** con el nombre debajo para lo que se elige viendo: especies de árbol, tipos de roca, tipos de tejado (sobre una casa de 9×7) y sellos de relieve, dibujadas por el propio generador en segundo plano. **Figuras** funciona igual: cuadrícula por familias que se pliega en la elegida.
- **Controles numéricos con unidad** (`18 bloques`, `50 %`, `45°`, `×1,5`, `Y 64`) y una barra con el rango, el valor y una marca en el de serie; un punto rosa dice que ya no es el de serie. Clic derecho lo devuelve, arrastrar lo desliza (recorre el rango en unos 240 píxeles; con Mayús, fino), un clic deja escribirlo (con la unidad o sin ella) y el tooltip dice rango, de serie y gestos.
- **Bloques:** cada fila de bloque lleva su icono, su nombre traducido y un **cuentagotas** que pone el que miras; sin bloque dice qué se usará («Como el tejado», «El de los muros»). Arreglo: «Caballete: De serie» salía con un cuadro rosa. La biblioteca de bloques busca también por el nombre traducido y enseña el que miras, la barra rápida y los recientes. Un bloque sin traducción (algunos de mods) sale con un nombre legible sacado de su id («Mossy Slate Tiles»), no con el id.
- **Pie:** dice sobre qué se trabaja (selección con su tamaño, puntos o donde miras), la estimación y el botón principal de cada etapa (Construir, Colocar plano, Sombrear selección, Envejecer selección; «Elige una herramienta» si no hay ninguna). Sus textos siempre caben: se quita lo menos importante, nunca a media palabra.
- **Modo compacto** con menos de 300 píxeles de alto (854×480 con GUI 2, 1080p con GUI 4): sin descripciones, todo más bajo, galerías en una fila con páginas, botones de opción como ciclo y presets dentro de Más ajustes. Elegir, ajustar y construir se ve sin desplazar en las quince herramientas de uso diario.
- **Paleta de órdenes** (`Ctrl+K`): etapas, herramientas, presets, figuras y planos en un buscador.
- **Historial del mundo** (el reloj de la barra): los últimos 12 cambios de tu sesión de WorldEdit con su nombre (el de la operación, «Trazo», «Pegar»…) y sus bloques; un clic deshace o rehace hasta ahí. El servidor lo manda en el estado del Studio (`EditHistory`).
- **Vista previa en tres modos** (el ojo del pie): sin vista previa, al construir, o **en vivo**, que se rehace sola al dejar de tocar un ajuste (0,7 s de espera, 1,5 s entre envíos, nada mientras otra obra está en marcha y solo hasta 64 000 bloques).
- **Se recuerda** en `studio.json`: la etapa y la herramienta, los ajustes de cada herramienta, el desplazamiento de cada etapa y herramienta y las secciones abiertas. Los archivos de antes se leen igual.
- **Planos:** el plano elegido va en una tarjeta de alto fijo encima de la cuadrícula (Estampar, Radio, Cargar, Compartir; dos filas si no caben) y se coloca con el botón del pie; Mostrar (Todos, Míos, Servidor) va junto al buscador y las etiquetas en una fila.
- Clics para cuatro tareas, contados por `TaskClicksTest`: plantar un abeto donde miras, 4 (2 las siguientes veces, porque abre en el árbol); tejado a cuatro aguas sobre la selección, 4 sin desplazar (cambiar el material por el que miras, +1); río por 4 puntos, 7; estampar un plano, 3 sin desplazar.
- Código: todo el Studio es común y sin Minecraft (`StudioView`, `StudioUi` sobre un `StudioCanvas`, `StudioLayout`); el juego lo pinta con `DrawContextCanvas` y las pruebas con `ImageCanvas` (fuente e iconos del juego), así que las maquetas son la pantalla de verdad. Pruebas JUnit nuevas: controles numéricos (rango, de serie, restablecer, arrastre), paleta, modo compacto, pie, vista previa en vivo, historial, recordar ajustes y clics de las tareas. Maquetas en `docs/renders/studio/` (1080p con GUI 3 y 4 y 854×480 con GUI 2, en español e inglés).

### En el mundo: vista previa, guías, mensajes y teclas

- **La vista previa la dibuja el cliente con KomaEdit**, desde un plan compacto troceado por red (`preview_plan`, unos 5 bytes por bloque, partes de 32 KiB repartidas entre ticks), en lugar de cientos de block displays: cada bloque que quedará, translúcido (50 % de serie) con un tinte leve verdoso o azulado; lo que se quita, cubierto de rojo; el contorno de la figura sin la rejilla de cada bloque (verde, azul claro y rojo) y la caja con sus medidas. Transparencia de una sola capa, a plena luz, sin z-fighting (polygon offset en lugar de tamaños de 1,004) y sin aparecer a trozos. Se aclara al acercarse y tiene un modo **solo contorno**. Solo llega la superficie, con sus caras al descubierto calculadas en el servidor, hasta 250 000 bloques. Los clientes sin el mod siguen viendo block displays (ahora sin parpadeo en lo que sustituye y hasta unos 160 bloques).
- **Selección de WorldEdit con medidas** (ancho×alto×largo en las aristas más cercanas, también la forma si no es un cuboide), y medidas en la caja de la vista previa, de la herramienta Caja del Studio y del holograma de las brochas. Apagado de serie si está WorldEditCUI.
- **Trayectorias numeradas**: el número de cada punto encima, el primero en verde y el último en naranja. Arreglado: las líneas de la curva, del gizmo y de la esfera de pintura llevaban mal la normal y casi desaparecían según el ángulo.
- **Radio del pincel** sobre la superficie que se mira, como en Axiom (el radio viaja en los datos del objeto).
- **Simetría sin partículas** con el mod: marcos con una rejilla tenue cada 4 bloques, eje y brazos con líneas. Sin el mod, las partículas pasan de una rejilla de 81 puntos por plano a un marco con cruz de 45.
- **Mensajes con un estilo común** (`feedback.Feedback`): prefijo corto `KE ·`, colores con sentido (ok, consulta, información, aviso, error), números con separador de miles y una línea por acción (la vista previa con sus botones y el detalle al pasar el ratón, el final de cada edición con lo conservado y la causa si falla, el Build grande en espera). Lo efímero («leyendo…», «calculando…», «en cola», «aplicando…») va a la barra de acción. Los errores de «desconocido» con propuesta llevan **[corregir]**, que escribe la orden corregida, y la falta de selección un **[//wand]**. `/komaedit quiet` silencia también lo de la barra de acción.
- **Teclas sin abrir el Studio**: Intro aplica y Retroceso descarta la vista previa que espera (solo entonces), **repetir la última operación** donde estás (`/komaedit repeat`, alias `repetir`; con Mayús o `-v`, con vista previa) y **cuentagotas** de bloque hasta 192 bloques (con Mayús copia el estado exacto). Las dos últimas, sin asignar de serie.
- **Sonidos sutiles y opcionales** al confirmar, al terminar una edición de tres segundos o más y al fallar.
- **Ajustes del cliente** (`/kegui ajustes` o su tecla): estilo y opacidad de la vista previa, atenuar al acercarse, selección, medidas, números, radio del pincel, simetría y sonidos, en `config/komaedit-client.json`.
- Pruebas JUnit de la superficie y sus caras, del plan por red (ida y vuelta, troceado, partes en cualquier orden, planes sustituidos, datos rotos), del contorno (cubo, lámina, esquina hacia dentro, frontera entre tipos, corte por secciones), del formato de los mensajes y los números, del modo silencioso, de los ajustes del cliente, de `repeat` y de la orden corregida. Renders de antes y después en `docs/renders/vista_previa/` (`KOMAEDIT_PREVIEW_RENDER`).

## 1.5.0 (estable, 2026-10-20)

### Vista previa, progreso y cancelación

- **Vista previa universal.** Cualquier orden que calcule un plan de bloques (figuras, tubos, `ezspline`, `bend`, `place`/`array`/`scatter`, `deform`, `surface`, `smooth`, `inflate`, `smoothblocks`, `texture` y sus modos, la vidriera, `image`, los generadores, `weather`, `ivy`, `tweak`, `palette swap`…) acepta `-v` o `--preview`: calcula, enseña el resultado solo a quien edita y espera a `/komaedit confirm` o `/komaedit cancel`, con botones en el chat. Donde ezEdits ya usa `-v` (`deform noise`/`voxelize`, `texture blend`/`blocklight`, `weather -v <vida>`, `shape polydome -v <patrón>`, `text -v` (de pie), `pincel gradient`, `palette print`) se respeta el suyo y la vista previa es `--preview`.
- Se ve con block displays enviados solo a tu cliente: lo nuevo con su bloque y contorno verde, lo que se quita en cristal rojo, y la caja. Hasta `previewMaxDisplays` (1 500); con más cambios, la superficie o una muestra repartida y la caja.
- Confirmar aplica el mismo plan, sin recalcular: los patrones (también los aleatorios) se resuelven al preparar la vista previa. Si la zona cambió entre medias, avisa dónde y recalcula la operación, que vuelve a enseñarse.
- La vista previa caduca a los `previewTimeoutSeconds` (90 s) y se descarta al salir, al cambiar de dimensión, al reaparecer y al reiniciar; los displays no existen en el mundo, y cualquier entidad con la etiqueta `komaedit_preview` que se cargue se borra.
- Añade `/komaedit preview always <bloques>` (alias `vistaprevia siempre`) para previsualizar siempre a partir de N bloques, y `/komaedit preview off`.
- **Progreso en una bossbar** para las operaciones largas: lectura de la selección, cálculo, preparación y espera de la vista previa, comprobación y colocación, con porcentaje, bloques por segundo y tiempo restante.
- Añade **`/komaedit cancel`** (alias `cancelar`): para la lectura, el cálculo y la colocación y descarta la vista previa o el Build en espera; lo ya colocado queda en una sola entrada de //undo.
- **Estimación antes de empezar:** las operaciones sobre la selección dicen cuántos bloques leerán y cuánto tardarán, las colocaciones largas avisan de su duración y cualquier plan que supere tu `//limit` de WorldEdit lo avisa antes de empezar.
- Código: `preview.PlanPreviews` (la puerta de `BatchEditService`), `PreviewFlags` (la bandera en el árbol de Brigadier), `EditRequests` (la petición de la orden a través de la captura y el worker), `PreviewFlow`, `ZoneCheck`, `DisplaySampler`, `edit.PlanApplication` (recorrido por tramos de los planes) y `progress.ProgressBars`; `AsyncEngine.progress(hecho, total)` permite a un cálculo informar de su porcentaje. Pruebas JUnit de la bandera, del plan aplicado idéntico, de los cambios en la zona, de caducidad y limpieza, de la cancelación a medias con //undo coherente y del límite de displays.

### Construir a mano

- Añade las **capacidades de construcción a mano**, como el modo Builder de Axiom: **Reemplazar** (clic derecho cambia el bloque apuntado por el de la mano y conserva sus propiedades; opción «reemplazar familia», que cambia el material y conserva la forma: planchas de abeto convierten una escalera de roble en escalera de abeto), **Retocar** (clic derecho con la mano vacía recorre la propiedad elegida; `F` cambia de propiedad y `Mayús` va hacia atrás), **Extruir** (con el mismo bloque en la mano, clic derecho copia hacia fuera la capa conectada y el izquierdo la encoge, por tipo o por estado y hasta N bloques), **Arrastrar** (estira un bloque o una fila entre dos clics con el eje de la cara bloqueado), **Colocar en el aire**, **Alcance largo** (atributo de Minecraft, también sin el mod en el cliente), **Colocación rápida** y **Sin actualizaciones** (arena que flota, agua quieta). Cada una se activa por separado y se recuerda por jugador y mundo.
- **Menú rápido** circular al mantener `Z`: las ocho capacidades con sus opciones (clic derecho y rueda), la velocidad de vuelo y el modo de juego. Cada capacidad tiene además su atajo en Controles, y `/komaedit capability` (alias `capacidad`) hace lo mismo desde el chat. Vista previa en el mundo de la capa que se extruye, del bloque en el aire y del arrastre, y las activas a la derecha de la barra rápida.
- Todo lo decide el servidor: permiso por capacidad (`komaedit.capability.<id>` en los paquetes básico e intermedio, `komaedit.admin.gamemode` y `komaedit.admin.anymode` en admin), creativo o `komaedit.admin.anymode`, distancia, que se pueda construir ahí (spawn, borde, aventura, mods de protección por `PlayerBlockBreakEvents.BEFORE`) y un freno por tick. Límites en `config/komaedit/capabilities.json`. Las acciones de más de un bloque son un solo `//undo`.
- Añade el evento `HandEditEvents.COLLECT` para que otros mods (la simetría) añadan bloques a una acción de las capacidades dentro de la misma operación.
- Añade pruebas JUnit del recorrido de propiedades, el reemplazo con propiedades y por familia, la capa de la extrusión, el arrastre (fila, eje y final), el reparto de clics, las reglas del servidor, el guardado y los textos de idioma.

### Simetría

- **Pinceles de modelado** (lo que faltaba de Axiom): `/komaedit pincel sculpt <modo>` (alias `modelar`, o el modo directamente: `/komaedit pincel soldar 8`) y los mismos tipos en `/komaedit sculpt set`.
  - **Esculpir** (`draw`): empuja o hunde la superficie a lo largo de su normal media, calculada con los vecinos, con altura, caída, suavizado (`-s`) y clic izquierdo para invertir. Funciona en suelos, paredes y techos.
  - **Roca** (`rock`): un poliedro de caras al azar con ruido fractal que asoma de la superficie y se funde con ella con una unión suave (`-k`); clic izquierdo, la talla.
  - **Soldar y fundir** (`weld`, `melt`): desenfoque gaussiano del volumen con umbral; soldar solo añade (une piezas sueltas, rellena rincones) y fundir solo quita (redondea aristas).
  - **Rugosidad** (`roughen`): más caras a la vista con casi el mismo volumen.
  - **Grietas** (`shatter`): aristas de Voronoi en 3D o en columnas a lo largo de un eje (`-e`), solo sobre bloques existentes, con ancho, tamaño de celda, profundidad y relleno de aire o de una paleta (`-b`).
  - Lo añadido toma el material de alrededor (la hierba enterrada pasa a tierra) o el de una paleta (`-b`); al hundir, el terreno conserva su piel. Máscara `-m`, vista previa `-p` y una sola entrada de //undo por clic, con el motor común. Permiso `komaedit.build.brush.sculpt` (paquete intermedio); ayuda en `/komaedit help sculpt`.
- **Escalar y girar el portapapeles sin dientes de sierra:** `/komaedit clipboard scale <factor> [nearest|scale2x|scale3x|rotsprite]`, `rotate <grados> [rotsprite|nearest]` y `restore` (alias `portapapeles escalar|girar|restaurar`). Scale2x y Scale3x llevados a 3D (en una capa dan exactamente los 2D) y RotSprite para cualquier factor o ángulo; escaleras, troncos, vallas, raíles y carteles giran con la estructura y los bloques con datos conservan los suyos.
- **Copias en `place`:** `-copias <n>` con `-desplazar x,y,z`, `-revolver <grados>` alrededor de `-pivote x,y,z` y `-torcer <grados>`, como «Modify copies» de Axiom: escaleras de caracol, coronas de columnas o hélices en una sola orden (también en el pincel de colocación).
- Pruebas JUnit: normales en planos, paredes y esferas, distancia con signo exacta, esculpir hacia fuera y hacia dentro, soldar con umbral bajo (más masa) y alto (menos), roca unida al suelo, rugosidad que conserva el volumen, grietas solo sobre bloques existentes y en columnas, máscara respetada y determinismo de los seis modos; Scale2x y Scale3x contra los algoritmos 2D clásicos, volumen proporcional, cuartos de vuelta exactos, muros cerrados y conectados con RotSprite, giro de estados y anclas y giros de las copias. Renders en `docs/renders/modelado/` y `docs/renders/portapapeles/` (`KOMAEDIT_SCULPT_RENDER`, `KOMAEDIT_CLIPBOARD_RENDER`).
- **Biblioteca de planos**, como los Blueprints de Axiom: `/komaedit blueprint` (alias `planos`, `plano`) con `save <nombre> [etiquetas]`, `list`/`search` por nombre y `#etiqueta`, `info`, `load` (al portapapeles), `place` (con la colocación de KomaEdit: alineación, giros, `-w` y la vista previa `-v`), `tags`, `share` y `delete`. Guarda el portapapeles de WorldEdit (con su `//rotate` aplicado) como esquema `sponge.3` más un JSON con autor, fechas, tamaño, bloques y etiquetas, y una **miniatura isométrica** de 128×128 pintada en el servidor con los colores medios de bloque del mod. Planos por jugador y compartidos del servidor (`servidor/<nombre>`) en `config/komaedit/blueprints/`.
- Los planos son una estructura más de `place`, `scatter`, `array` y sus pinceles: **`Blueprint(N:…,T:…)`** (`Bp`), con nombres, etiquetas y pesos (`Bp(N:roca_1:3|roca_2,T:arbustos)`) y origen de serie en el centro de la base.
- **Pincel `stamp`** (`estampar`): coloca al azar planos de una lista o de una etiqueta en el bloque que miras o repartidos en un radio, con probabilidad (`-n`), separación mínima también entre clics (`-d`), giro (`-r`) y volteo (`-f`) al azar, ajuste al suelo (`-g apoyar|centro|no`, `-y`), máscara de suelo (`-m`) y vista previa (`-p`). Una pasada, una entrada de `//undo`.
- **Etapa Planos del Studio** (tecla `0`): cuadrícula de miniaturas, buscador por nombre y etiqueta, filtro de propios o del servidor, pastillas de etiquetas y botones Cargar, Colocar, Estampar (también una etiqueta entera) y Compartir. Las miniaturas viajan en trozos de 4 KiB con un presupuesto por tick y el cliente las guarda por su huella. Las etapas encogen hasta 12 píxeles para que las diez quepan a 854×480.
- Permisos nuevos: `komaedit.blueprint.load`, `.save`, `komaedit.build.blueprint` y `komaedit.build.brush.stamp` (intermedio), `komaedit.blueprint.share` (avanzado), `komaedit.admin.blueprints` y `komaedit.limit.blueprints` (admin). Límites en `config/komaedit/blueprints.json` (planos por jugador, compartidos, tamaño, archivo y si se puede compartir). Ayuda: `/komaedit help blueprint`.
- Pruebas JUnit: ida y vuelta de guardado y carga con los metadatos, compartir y borrar, búsqueda por etiqueta, límites, separación y aleatoriedad determinista del estampado (con apoyo en ladera y matrices de giro y volteo), troceado de miniaturas por red (desorden, mezcla, huella, cola con presupuesto y códecs) y la miniatura. Maqueta de la etapa en `docs/renders/planos/` (`KOMAEDIT_BLUEPRINT_RENDER`).

- **Herramientas en el Procedural Studio.** Nueva etapa **Herramientas** (tecla `0`) con las herramientas que antes solo tenían orden, como tarjetas con buscador, familias, favoritas y recientes: árbol y roca (especie o tipo, altura y forma, materiales, semilla, presets rápidos y los guardados, al pincel y guardar preset), tejado y loft, sello de relieve con galería de miniaturas, rampa, río o cañón, erosión y pintar superficie, texto con selector de fuente (también las propias del servidor), materiales con la lista en la tarjeta y botón para copiarla, gravedad, nieve, drenar, inundar, bioma con buscador entre los del servidor, simetría (modo, brazos, centro, encendido y reflejar WorldEdit, siguiendo el estado del servidor) y capacidades de construcción rápida (interruptores y números, como el menú de la `Z`).
  - Construir manda exactamente la orden que se escribiría (se ve y se copia en la tarjeta): el servidor la analiza y decide con sus permisos. Interruptor **Vista previa (-v)** para pedir la vista previa universal desde el Studio.
  - Mismos controles que el resto del Studio (filas numéricas con rueda, arrastre, escribir y clic derecho; ciclos, botones, interruptores, biblioteca de bloques) con ayuda, rango y valor de serie; valores **auto** que no mandan bandera; deshacer y rehacer de los ajustes de cada tarjeta (`Z`/`Y`).
  - El Studio pregunta al servidor qué permisos, selección, fuentes, presets y simetría tiene el jugador: una herramienta sin permiso sale apagada con un candado y el nodo que falta; si falta la selección o los puntos, Construir lo dice. Antes de mandar se comprueban texto vacío, espacios y caracteres que el chat no admite (`§`).
- **Progreso en el pie del Studio**, en todas las etapas: fase, porcentaje, ritmo y tiempo restante de lo que tengas en marcha, con una barra fina, **Confirmar**/**Descartar** cuando una vista previa espera (`Intro` / `Ctrl+Retroceso`) y **Cancelar** mientras se lee, calcula o coloca. Paquetes nuevos solo para clientes con KomaEdit: estado de herramientas, progreso y lista de materiales.
- Las etapas del Studio encogen su fila hasta 12 px y el hueco entre ellas a 1 px cuando no caben: las diez caben en 854×480 con GUI 2.
- Arreglo: el `-v` de `text` (de pie) y de `biome` (relleno vertical) ya no lo toma la vista previa universal; en esas dos órdenes la vista previa es `--preview`.
- Pruebas JUnit del modelo de cada tarjeta (cada orden se lee con el analizador del propio servidor: árbol, roca, tejado, loft, texto y simetría), de permisos, requisitos, validación, buscador, preferencias y textos en `es_es` y `en_us`, y de la etapa entera sin Minecraft (`ToolsPanel`, con pulsaciones y teclado). Maquetas PNG con la fuente del juego en `docs/renders/studio/` (`KOMAEDIT_STUDIO_MOCKUPS`).
- **Árboles y rocas procedurales.** `/komaedit tree` (alias `arbol`) planta un árbol donde miras o en cada punto P (hasta 16, cada uno distinto) con doce especies: roble, abeto, abedul, jungla, acacia, cerezo, sauce llorón, roble oscuro, árbol muerto, palmera, baobab y uno fantástico curvo y retorcido. Tronco, ramas y raíces salen del espacio de tubo (radio que se estrecha, inclinación y curvatura con ruido); las frondosas se ramifican por colonización del espacio con grosores del modelo de tuberías, el abeto por verticilos, la acacia en guías con copas planas, la palmera con frondas en arco y el baobab en botella. Copas en bultos con ruido, más densas por fuera, raíces que siguen el terreno y se hunden, troncos con el `axis` de su rama y hojas siempre con `persistent=true` y su `distance`. Se ajustan altura, grosor (`-g`), ramas (`-b`), densidad (`-d`), ancho (`-w`), inclinación (`-i`), curvatura (`-c`), semilla (`-s`), materiales de tronco, hojas y raíces (`-t`, `-h`, `-r`, con bloques o paletas `##`) y máscara (`-m`).
- `/komaedit rock` (alias `roca`): rocas, peñascos y agujas con caras talladas, ruido distorsionado, grietas de Voronoi y estratos, hundidas en el terreno y con la base siguiendo la ladera; sombreadas con una paleta de oscuro a claro según la altura, la orientación y lo encajonado de cada bloque, y con musgo opcional por arriba (`-u`).
- Presets guardables por jugador y mundo (`tree save|list|delete`, `rock save|list|delete`) que se usan con `#nombre`, y pinceles `/komaedit pincel tree` y `pincel rock` con una variante nueva en cada clic (`-x`).
- Las dos órdenes calculan en un worker, se colocan en una sola entrada de //undo, respetan `//gmask` y `-m`, y llevan la vista previa universal (`-v`), la barra de progreso y `/komaedit cancel`. Permisos `komaedit.build.tree`, `.rock`, `.brush.tree` y `.brush.rock` en el paquete intermedio; ayuda en `/komaedit help nature`.
- Pruebas JUnit: nada flotando (madera unida al suelo y hojas a 6 pasos o menos de la madera, en llano, colina y ladera y con muchas semillas y ajustes), orientación de los troncos, `persistent=true`, determinismo por semilla, rocas de una pieza y hundidas, y ejemplos de la documentación. Renders de comprobación en `docs/renders/arboles/` (`KOMAEDIT_NATURE_RENDER`).
- Añade **`/komaedit roof <tipo> [material] [banderas]`** (alias `tejado`): tejado completo sobre la planta de la selección o, con `-d`, sobre la que dibujan los muros (también en L, T, U o con patio). Tipos: a dos aguas (`gable`), a cuatro aguas (`hip`), mansarda, a un agua (`shed`), holandés (`gablet`), cúpula, cono, aguja poligonal (`spire`), pagoda con las puntas del alero levantadas y plano con pretil (`flat`).
  - Pendiente como subida:avance (`1:1`, `1:2`, `2:1`) o en grados, alero, grosor, caballete de otro material (`-c`), buhardillas con ventana (`-b`), hastiales cerrados con el material del muro de debajo (o `-m`), escaleras y losas de otro material y cualquier paleta `##` en degradado por altura. `-r` para pisar bloques; sin ella el tejado solo va donde hay aire.
  - Escaleras mirando al caballete, escaleras colgadas (`half=top`) bajo el alero para que no salgan muescas, esquinas interiores y exteriores en limahoyas y limatesas (orientadas para que Minecraft les dé la forma justa) y losas arriba o abajo según la altura. Cúpula, cono y agujas, por anillos de escaleras sin rendijas.
- Añade **`/komaedit loft [curvas…] [material] [banderas]`** (alias `lona`): superficie entre 2 y 6 curvas (recorridos guardados, `actual` o los puntos marcados repartidos con `-n`) para toldos, velas, lonas, puentes colgantes y paredes curvas. Interpolación lineal, Catmull–Rom o catenaria con `-comba`, grosor, `-cerrar`, `-w` de smoothblocks y degradado de paleta de la primera curva a la última. Se voxeliza al revés y es estanca por construcción.
- Los dos calculan en un worker, van en una sola edición de `//undo` y usan la estimación (`-e`), la confirmación de Build grandes y la vista previa (`-v`) del motor común. Ayuda: `/komaedit help roof`. Permisos nuevos: `komaedit.build.roof` y `komaedit.build.loft` (paquete intermedio).
- Añade pruebas JUnit de los tejados (orientación de escaleras y escaleras colgadas, esquinas en limatesas y limahoyas, losas por altura, simetría, plantas en L, T y U sin huecos con el desván cerrado, buhardillas, hastiales, pretil, caballete, aire respetado, detección de muros y determinismo) y de los lofts (estanqueidad en los tres modos, con grosor y con `-w`, comba, orientación de curvas, reparto de puntos y determinismo), y renders de comprobación con `KOMAEDIT_ROOF_RENDER`, guardados en `docs/renders/tejados/`.
- Añade el **modo simetría**, `/komaedit symmetry` (alias `simetria`, `sym`), como `//ezsymmetry` de ezEdits pero con diseño propio: espejos en X, Z e Y en cualquier combinación (`x`, `xz`, `xzy`…) o radial de 2 a 16 brazos alrededor de un eje vertical (con espejo en Y si se quiere). El centro cae en un bloque o entre bloques en cada eje y se fija en tu posición, en un punto (`center <x> <y> <z> [half [ejes]]`) o en el centro de la selección de WorldEdit. Subórdenes `on`, `off`, `toggle`, `mode`, `center`, `arms`, `worldedit` e `info` con botones, ayuda clicable (`/komaedit help symmetry`) y textos en `es_es` y `en_us`.
- Lo que pones y rompes a mano se repite al momento en las copias, con el estado girado o reflejado (escaleras con su esquina, troncos, puertas con su bisagra y sus dos mitades, camas, cofres dobles, raíles, vallas y muros conectados, carteles y estandartes con su `rotation` de 16 pasos, losas, botones y faroles al revés con el espejo en Y). Las copias nunca pisan bloques, se ajustan a sus vecinos, no se ponen si no se sostienen, solo se rompen si en su sitio está el mismo bloque y no salen del mundo, del borde, de chunks sin cargar, de la protección del spawn ni de zonas que un mod de protección prohíba (se le pregunta con el evento de rotura de Fabric).
- Con `/komaedit symmetry worldedit on` también se reflejan tus ediciones de WorldEdit y KomaEdit (`//set`, `//paste`, Build, pinceles…), dentro de la misma edición: un solo `//undo`, con la máscara global y el límite de bloques de WorldEdit, y como mucho `maxBlocksPerOperation` copias por edición.
- Mientras está activa, partículas que solo ve el jugador marcan los planos (rojo X, azul Z, verde Y), el eje y los brazos del radial.
- Permisos nuevos: `komaedit.build.symmetry.reflectional` y `.rotational` (paquete intermedio) y `.worldedit` (avanzado).
- Código: la geometría (`SymmetryCenter` en medios bloques, `SymmetryGeometry`, `StateTransform`, `SymmetryGuides`) es Java puro con pruebas JUnit de espejos, radiales, centros entre bloques, estados girados e idempotencia. La colocación a mano llega por un mixin en `BlockItem.place` (primer mixin común del mod, en `komaedit.mixins.json`) y las ediciones de WorldEdit, por el `EditSessionEvent` en la etapa `BEFORE_HISTORY`.

### Tejados y lofts

- Añade **`/komaedit roof <tipo> [material] [banderas]`** (alias `tejado`): tejado completo sobre la planta de la selección o, con `-d`, sobre la que dibujan los muros (también en L, T, U o con patio). Tipos: a dos aguas (`gable`), a cuatro aguas (`hip`), mansarda, a un agua (`shed`), holandés (`gablet`), cúpula, cono, aguja poligonal (`spire`), pagoda con las puntas del alero levantadas y plano con pretil (`flat`).
  - Pendiente como subida:avance (`1:1`, `1:2`, `2:1`) o en grados, alero, grosor, caballete de otro material (`-c`), buhardillas con ventana (`-b`), hastiales cerrados con el material del muro de debajo (o `-m`), escaleras y losas de otro material y cualquier paleta `##` en degradado por altura. `-r` para pisar bloques; sin ella el tejado solo va donde hay aire.
  - Escaleras mirando al caballete, escaleras colgadas (`half=top`) bajo el alero para que no salgan muescas, esquinas interiores y exteriores en limahoyas y limatesas (orientadas para que Minecraft les dé la forma justa) y losas arriba o abajo según la altura. Cúpula, cono y agujas, por anillos de escaleras sin rendijas.
- Añade **`/komaedit loft [curvas…] [material] [banderas]`** (alias `lona`): superficie entre 2 y 6 curvas (recorridos guardados, `actual` o los puntos marcados repartidos con `-n`) para toldos, velas, lonas, puentes colgantes y paredes curvas. Interpolación lineal, Catmull–Rom o catenaria con `-comba`, grosor, `-cerrar`, `-w` de smoothblocks y degradado de paleta de la primera curva a la última. Se voxeliza al revés y es estanca por construcción.
- Los dos calculan en un worker, van en una sola edición de `//undo` y usan la estimación (`-e`), la confirmación de Build grandes y la vista previa (`-v`) del motor común. Ayuda: `/komaedit help roof`. Permisos nuevos: `komaedit.build.roof` y `komaedit.build.loft` (paquete intermedio).
- Añade pruebas JUnit de los tejados (orientación de escaleras y escaleras colgadas, esquinas en limatesas y limahoyas, losas por altura, simetría, plantas en L, T y U sin huecos con el desván cerrado, buhardillas, hastiales, pretil, caballete, aire respetado, detección de muros y determinismo) y de los lofts (estanqueidad en los tres modos, con grosor y con `-w`, comba, orientación de curvas, reparto de puntos y determinismo), y renders de comprobación con `KOMAEDIT_ROOF_RENDER`, guardados en `docs/renders/tejados/`.

### Árboles y rocas

- **Árboles y rocas procedurales.** `/komaedit tree` (alias `arbol`) planta un árbol donde miras o en cada punto P (hasta 16, cada uno distinto) con doce especies: roble, abeto, abedul, jungla, acacia, cerezo, sauce llorón, roble oscuro, árbol muerto, palmera, baobab y uno fantástico curvo y retorcido. Tronco, ramas y raíces salen del espacio de tubo (radio que se estrecha, inclinación y curvatura con ruido); las frondosas se ramifican por colonización del espacio con grosores del modelo de tuberías, el abeto por verticilos, la acacia en guías con copas planas, la palmera con frondas en arco y el baobab en botella. Copas en bultos con ruido, más densas por fuera, raíces que siguen el terreno y se hunden, troncos con el `axis` de su rama y hojas siempre con `persistent=true` y su `distance`. Se ajustan altura, grosor (`-g`), ramas (`-b`), densidad (`-d`), ancho (`-w`), inclinación (`-i`), curvatura (`-c`), semilla (`-s`), materiales de tronco, hojas y raíces (`-t`, `-h`, `-r`, con bloques o paletas `##`) y máscara (`-m`).
- `/komaedit rock` (alias `roca`): rocas, peñascos y agujas con caras talladas, ruido distorsionado, grietas de Voronoi y estratos, hundidas en el terreno y con la base siguiendo la ladera; sombreadas con una paleta de oscuro a claro según la altura, la orientación y lo encajonado de cada bloque, y con musgo opcional por arriba (`-u`).
- Presets guardables por jugador y mundo (`tree save|list|delete`, `rock save|list|delete`) que se usan con `#nombre`, y pinceles `/komaedit pincel tree` y `pincel rock` con una variante nueva en cada clic (`-x`).
- Las dos órdenes calculan en un worker, se colocan en una sola entrada de //undo, respetan `//gmask` y `-m`, y llevan la vista previa universal (`-v`), la barra de progreso y `/komaedit cancel`. Permisos `komaedit.build.tree`, `.rock`, `.brush.tree` y `.brush.rock` en el paquete intermedio; ayuda en `/komaedit help nature`.
- Pruebas JUnit: nada flotando (madera unida al suelo y hojas a 6 pasos o menos de la madera, en llano, colina y ladera y con muchas semillas y ajustes), orientación de los troncos, `persistent=true`, determinismo por semilla, rocas de una pieza y hundidas, y ejemplos de la documentación. Renders de comprobación en `docs/renders/arboles/` (`KOMAEDIT_NATURE_RENDER`).

### Terraformado

- **Terraformado.** Herramientas de paisaje sobre el mapa de alturas, como las de goBrush, Axiom y Arceon, con una paleta de superficie por pendiente y altura (hierba en lo llano, piedra en las pendientes, nieve en las cumbres, arena en la orilla, grava en el lecho): preajustes `natural`, `pradera`, `bosque`, `desierto`, `mesa` (estratos de terracota), `nevado`, `volcanico`, `playa`, `piedra` y `conservar`, y cambios `clave:bloques@valor`. Todo en un worker, con la estimación del motor común, la confirmación de Build grandes, máscaras `-m` y un solo //undo.
- Añade el **pincel de relieve** `/komaedit pincel heightmap` (alias `relieve`, `sello`): estampa un sello en escala de grises que eleva, baja o aplana, escalado al radio, girado con la mirada, al azar o a unos grados y con intensidad; el gris neutro deja hundir (cráteres, dolinas). Trae 20 sellos de serie generados por código (montaña, pico, colina, loma, cordillera, macizo, volcán, cráter, dolina, valle, duna, dunas, mesa, terrazas, acantilado, barrancos, aguja, domo, atolón y circo) y lee cualquier PNG de `config/komaedit/heightmaps/`, donde escribe los de serie como plantilla.
- Añade `/komaedit terreno rampa [plano|cono]`: rampa del primer al último punto que rellena y recorta, con transición suave o taludes de terraplén, y que nunca deja escalones de más de un bloque (las demasiado empinadas se rechazan).
- Añade `/komaedit terreno rio|arroyo|canon|barranco` por la trayectoria: sección con fondo, orillas en curva y laderas que se funden con el terreno, fondo con su material y agua, lava o seco a su nivel. El fondo y el agua bajan siempre en el sentido del agua y se levantan ribazos para que no se escape.
- Añade `/komaedit terreno erosion hidraulica|termica|completa`: erosión física de la selección por gotas (cauces, sedimento y abanicos) y por talud (canchales), con iteraciones, fuerza, ángulo y semilla; conserva la masa y es determinista. El pincel `erosion` de `sculpt` sigue igual.
- Añade `/komaedit terreno pintar`, que repinta la superficie de la selección con la paleta sin cambiar alturas, y `/komaedit terreno sellos|paletas`.
- Añade pruebas JUnit del terraformado (masa de la erosión, río que no sube, rampa sin escalones, escala y giro de los sellos, determinismo, paleta, PNG y escritura de columnas) y renders de comprobación con `KOMAEDIT_RENDER_DIR`; los de antes y después están en `docs/renders/terreno/`.

### Color y sombreado

- Añade **`/komaedit color`** (alias `colour`) para elegir bloques por su color, como el Colour Picker y el Gradient Helper de Axiom. Todos los bloques tienen color en OKLab: la media de su textura en los vanilla y el color de mapa en los de mods.
  - `color similar [bloque|#hex] [n]` (alias `parecidos`): los n bloques de color más parecido, cada uno con su muestra de color en el chat y botones para llevarlo a la mano, buscar a partir de él o hacer un degradado. Sin argumento usa el bloque de la mano o el que miras.
  - `color gradient <A> <B> [pasos]` (alias `degradado`): degradado en OKLab que no repite bloques ni da marcha atrás en luminosidad; `[otra]` o `-v n` dan alternativas, `-p nombre` lo guarda como paleta y `[a la barra]` lo pone en la barra rápida.
  - `color palette <selection|hotbar|paleta> [nombre]`: los materiales de una selección de cualquier forma, de la barra rápida o de una paleta, de oscuro a claro.
  - `color hotbar <bloques|undo>`: lleva bloques a la barra rápida (solo en creativo) y la recupera.
  - Filtros `-c` cubo entero, `-s` sólido, `-o` opaco y `-u` misma textura en todas las caras. Por defecto no se proponen menas, terracota esmaltada, cincelados, coral vivo, máquinas, bloques de función, texturas con mucho dibujo, bloques que dan luz ni bloques con entidad de bloque; `-x` los deja entrar.
- Añade **`/komaedit shade`** (alias `sombrear`), como el Autoshade de Axiom: recolorea la superficie de la selección por la luz que recibe (Lambert con sombras proyectadas y oclusión ambiental), desde el sol según la hora del mundo, el jugador, la mirada, un foco, arriba, un rumbo o un vector. La paleta sale de la selección (los materiales de más del 2 % de la superficie, de oscuro a claro; los detalles sueltos se quedan), de una rampa del material principal (`rampa`, que conserva el material como el más visto) o de cualquier paleta. Tramado opcional (`-d`), máscara (`-m`) y fuerzas de oclusión y sombras. Escaleras, losas, muros y demás piezas conservan su forma y pasan a la pieza del material nuevo; si no la hay, se quedan.
- Añade la etapa **Color** al Procedural Studio (tecla `9`): degradado entre dos bloques elegidos en el catálogo, con sus muestras, **A la barra**, **Otra** y **Al chat**; los parecidos al primero; y sombrear la selección eligiendo luz, paleta y tramado.
- La tabla de colores de texturas (`assets/komaedit/smooth/colors.txt`) lleva una columna de banderas: `u` (la misma textura en las seis caras) y `p` (no es un material liso). Smoothblocks y `/komaedit color` leen la misma tabla y los colores no cambian.
- Permisos nuevos: `komaedit.color.similar`, `.gradient`, `.palette` y `.hotbar` (paquete básico; los da `komaedit.use`) y `komaedit.build.shade` (paquete intermedio).
- Añade pruebas JUnit (OKLab y CIELAB con valores de referencia, filtros, degradados que no repiten y suben en luminosidad, alternativas, rampas, luz según su dirección, sombras, oclusión, paleta de la selección y familias de piezas) y renders de comprobación con `KOMAEDIT_COLOR_RENDER` (y `KOMAEDIT_MC_JAR` para las texturas); los de degradados y del antes y después de una colina y un busto están en `docs/renders/color/`.

### Imagen en bloques

- Añade **`/komaedit image`** (alias `imagen` y `stainedglassimage`, como `//stainedglassimage` de ezEdits): convierte una imagen PNG, JPG o GIF en bloques, en vertical u horizontal sobre el plano que miras o ajustada a una selección plana, con ancho o alto en bloques (la otra medida respeta la proporción) y anclaje. Paletas de vidrio tintado (por defecto), paneles (unidos a lo largo de cada fila), lana, hormigón, terracota, todos los bloques enteros o cualquier paleta `##Nombre`; el color se compara en CIELAB con la media de la textura vanilla de cada bloque. Tramado Floyd–Steinberg (por defecto), ordenado (Bayer de 8×8 con mezcla de Knoll) o ninguno; brillo, contraste y transparencia (los huecos quedan en aire, se dejan como están o se rellenan con un bloque). Se calcula en un worker y se coloca por ticks como una sola edición de `//undo`.
- Las imágenes salen de `config/komaedit/images/` o, si el admin lo activa en el nuevo `config/komaedit/images.json`, de URL `https` de una lista de dominios, con límites de tamaño, de píxeles y de tiempo, sin seguir redirecciones a otros hosts, sin direcciones internas y descargadas fuera del hilo del servidor. Permisos nuevos: `komaedit.build.image` (paquete avanzado) y `komaedit.admin.image.url` (URL solo para admins, activado por defecto).
- Añade pruebas JUnit de la cuantización, el tramado, las proporciones, la colocación, la transparencia, el decodificador (cabeceras que declaran millones de píxeles) y los límites de la descarga contra un servidor local, y renders de comprobación con `KOMAEDIT_IMAGE_RENDER`, guardados en `docs/renders/imagen/`.

### Utilidades de obra

- Añade **utilidades de obra** de uso diario, todas con lectura repartida entre ticks, cálculo en un worker, escritura condicional, máscara `-m` y una sola entrada de `//undo` (ayuda: `/komaedit help utilidades`):
  - **`/komaedit text "<texto>" [material]`** (alias `texto`): texto en bloques con fuentes TrueType. Trae tres de serie con licencia SIL Open Font License 1.1 (`sans` = Lato Bold, `fina` = Lato Regular, `mono` = JetBrains Mono Bold; sus licencias van en el jar) y usa cualquier `.ttf`/`.otf` de `config/komaedit/fonts/`. Tamaño en bloques (`-s`, altura de una mayúscula), de pie o tumbado según la mirada (`-v`/`-h`), grosor (`-d`), borde con material propio (`-b`, `-o`), losas y escaleras (`-w`), paleta en degradado vertical u horizontal (`-g v|h`, `##Magma`…), varias líneas (`\n`), espaciado, interlineado y alineación. Acentos, ñ, `¿` y `¡`. `/komaedit text fonts` lista las fuentes.
  - **`/komaedit analyze`** (alias `analizar`, `materiales`): lista de materiales de la selección con su coste en survival (losas, escaleras y muros a su bloque base, con el cortapiedras o la mesa de trabajo según el material; puertas y camas una vez; capas, velas y pétalos por unidad; objetos de antorchas de pared, cables, cultivos y macetas), en pilas, huecos y cofres. Botón para copiarla al portapapeles y CSV en `config/komaedit/exports/`. Permiso propio `komaedit.analyze`.
  - **`/komaedit gravity`** (alias `gravedad`): deja caer los bloques por columnas conservando el orden y el número; `-a` solo lo que no se apoya. Atraviesan el agua sin bajar su nivel y quedan anegados o secos según dónde acaben; los cofres, carteles y demás bloques con datos no se mueven.
  - **`/komaedit snow [capas]`** (alias `nieve`): capas de nieve de 1 a 8 que siguen la pendiente (los escalones se vuelven rampas), se acumulan en los huecos y son más gruesas a la sombra (`-s`) o con la altura (`-h`); solo donde la nieve puede estar según la regla de Minecraft. `-p` tapa la hierba corta. La hierba de debajo pasa a nevada.
  - **`/komaedit drain [water|lava|all]`** (alias `drenar`): quita el agua o la lava de la selección y desanega los bloques; `-k` conserva algas y praderas marinas. **`/komaedit waterlog [nivel]`** (alias `inundar`): anega e inunda por debajo de un nivel (`62`, `~`, `~-2`); `-b` solo anega bloques.
  - **`/komaedit biome <bioma>`** (alias `bioma`) y el pincel **`/komaedit pincel biome <bioma> [radio]`**: pintan biomas en celdas de 4×4×4, con relleno vertical opcional (`-v`); el clic izquierdo del pincel toma el bioma del bloque. Se deshacen con `//undo` y los jugadores ven el cambio sin volver a entrar (WorldEdit reenvía los chunks).
- Nodos de permiso nuevos: `komaedit.analyze`, `komaedit.build.gravity`, `.snow`, `.drain` y `.waterlog` en el paquete básico; `komaedit.build.text`, `.biome` y `.brush.biome` en el intermedio.
- Añade pruebas JUnit (rasterizado de texto con tildes y ñ, colocación según la mirada, borde, degradado y piezas; recuento y coste en survival con pilas, cofres y CSV; gravedad que conserva el número de bloques y el nivel del agua; nieve solo donde puede estar y entre 1 y 8 capas; drenaje completo; celdas de bioma) y renders de comprobación con `KOMAEDIT_BUILDER_RENDER`, guardados en `docs/renders/utilidades/`.

### Paridad con ezEdits

- **Máscaras completas en `-m`.** `noisegen`, `flowfield`, `surface` y el pincel `petalpainter` aceptan cualquier máscara de WorldEdit (`#surface`, `>stone`, `%50`, `=y>64`, `##minecraft:logs`…) con las de ezEdits que registra KomaEdit (`#near`, `#fullblock`, `#eznoisemask`, `#palette`…), entre comillas si lleva espacios. Se parsean con el `MaskFactory` de WorldEdit en el hilo del servidor y se evalúan en el worker sobre la foto, nunca sobre el mundo. La lista de bloques que admitía cada orden sigue valiendo con el mismo significado.
- Las máscaras de las operaciones de región ven el mundo real mientras se parsean (`#aim` acierta el bloque mirado) y rechazan `#current` con un mensaje claro, porque la máscara global está atada al mundo y el worker no puede leerla.
- **Perfil `Panes`** de smoothblocks: las partes finas de la superficie pasan a paneles de vidrio o barrotes de hierro, unidos entre sí y a los bloques enteros de al lado como los dejaría Minecraft (las conexiones ya van en el plan). El vidrio se convierte en su panel, `iron_block` en `iron_bars` y el resto en el panel del color más parecido; `Panes(Pane:iron_bars)` fija uno. Funciona en todos los comandos con `-w`, y el holograma lo dibuja con su poste y sus brazos.
- **`//ezspline structure` completo:** radios por fotogramas (`4,12,4`, `0:4,0.3:12,1:4`) que escalan la sección a lo largo del recorrido, `-t` para retorcerla y `-r inicio[,fin]` para girarla, como en los tubos.
- `-b` de `array` lee su alcance de `arraySnapRadius` en `config/komaedit/config.json` (96 por defecto, de 1 a 256).
- Añade **`/komaedit quiet [on|off]`** (alias `silencio`), como `/ezedits quiet`: silencia los mensajes informativos de cada jugador y se guarda entre sesiones. Añade `/komaedit wiki`, que indica dónde está la ayuda.
- `tweak wax` encera y desencera también los carteles (normales y colgantes), como ezEdits; van en su propia edición de `//undo`.
- `surface`, `deform` y el suavizado admiten valores entre comillas en sus banderas.
- Añade pruebas JUnit de las máscaras (listas de antes frente a WorldEdit, `#current`, comillas), de los paneles (codificación, encaje, conexiones y materiales) y de la sección variable de `structure` (radios, giro y torsión), y renders de comprobación de paneles y de `structure`.

### Correcciones

- Corrige `scatter`, `place` con alineaciones que miran la normal, `array -b` y sus pinceles, que fallaban con «error inesperado» desde el texturizado: `RegionOperationService.capture` sin operación leía `needsLight()` de una operación nula (`NullPointerException`).
- Prueba de humo sin el juego (`CommandTreeSmokeTest`): monta el árbol entero de `/komaedit` con Brigadier y comprueba que ninguna orden se registra dos veces, que `/ke`, `/mx`, `/moxia` y `ruta` llevan a donde deben, que cada orden tiene su tema de ayuda y que la ayuda solo enseña órdenes que existen. `KomaEditConfigTest` carga la configuración de serie, una de la 1.4.0 sin los campos nuevos y una rota.
- La bandera de vista previa ya no se come el `-v` propio de `biome` (relleno vertical), de `text` (de pie) ni el `-v <variante>` de `color gradient`. Las órdenes que no colocan bloques (`color`, `analyze`, `symmetry`, `capability`, `quiet`, `wiki`, los presets de `tree` y `rock`, `text fonts`) y `gradient`, que no pasa por el plan de la vista previa, ya no aceptan `-v` en silencio.
- `/komaedit cancel` para también el pintado de biomas, y la bossbar lo enseña.
- Lo calculado sobre la foto de un mundo no se aplica en otro: las operaciones de región, el terraformado, los tejados, el texto, los biomas con máscara y la colocación se descartan con aviso si cambias de dimensión antes de que terminen.
- Al desconectarse se paran también la lectura de los pinceles y el cálculo en marcha.
- `text` ya no anuncia «en cola» cuando la edición se queda en vista previa, y todos los avisos de «N bloques en cola» (también los de figuras, `bend`, `gradient`, `ezspline`, generadores, colocación, vidriera, hiedra, texto, imagen, árboles y rocas, tejados y lofts) respetan `/komaedit quiet`, como ya decía su documentación.
- El pincel `heightmap` admite en `-m` cualquier máscara de WorldEdit, como el resto de pinceles.
- Ayuda: tema nuevo de pinceles (`/komaedit help brushes`), los atajos de figuras (`pillar`, `cloud`, `mandala`, `web`, `lightning`, `noodles`…) y los alias en español que faltaban; `/komaedit help erosion` lleva al tubo erosionado, que es la orden `/komaedit erosion`.
- Documentación: «Árboles y rocas» había quedado partida dentro de «Loft entre curvas», la tabla de paquetes de permisos tenía la fila intermedia dos veces y la paridad con ezEdits aún daba la simetría, la vidriera de imagen y `quiet` por pendientes. Índice al principio de `docs/MOD_DOCUMENTATION.md`.

## 1.4.0 (estable, 2026-10-19)

- Añade **`/komaedit ezspline`** (alias `ezsp`, `spline`) con la sintaxis de `//ezspline` de ezEdits: `2d`, `3d`, `basic`, `rope`, `noise`, `expression` y `structure`, las formas con sus parámetros largos y abreviados (`Chainlink(E:0.2,T:1,G:0,M:3,N:3,P:BOTH)` o `Ch(...)`) y las banderas comunes `-p -q -r -s -t -n -e -w -h`, en cualquier orden. También las formas antiguas como `//ezsp polygon clay 10 4`. Los ejemplos de la wiki funcionan tal cual, con los perfiles de `-w` (salvo `Panes`, que KomaEdit no tiene).
- Formas 2D nuevas o completadas: `SuperCircle(Exponent)` (también por debajo de 1), `CirclesCircle(Count,Filled)` de 1 a 12, `Strands(Count,Size)`, `Pipe(Inner)`, `Polygon(Sides,Depth)`, `Rectangle(X1,Y1,X2,Y2)` por esquinas, `Star(Sides,Depth)` y `Flower(Count,Depth)`.
- Formas 3D propias en espacio de tubo, sin huecos: `Beads`, `Cubes(Gap)`, `Chainlink` con extrusión, grosor, hueco, exponentes y `Place`, `Fishnet(Spacing,Depth,Width)`, `Honeycomb(CellSize,WireWidth,Depth)`, `Oscillate(Depth,Interval)`, `Rings`, `Scales` (columnas, desplazamientos, exponentes, ángulo y profundidad) y `Noodles` (fideos que se enredan sin cortarse, con cantidad, densidad, frecuencia, enredo, ancho y semilla). `Braids(Thickness)` usa la trenza.
- Spline de ruido con cualquier ruido, profundidad y expresión de corte `-i` (con `n` el ruido y `d` la profundidad); spline de expresión con `-z` y `-o`; spline de estructura que dobla cualquier estructura de colocación, a su tamaño o escalada a un radio, repetida o estirada con `-z`.
- Añade la calidad **`exact`** a todas las figuras de tubo (`-q exact`): coloca los bloques que la figura llena al menos a la mitad, medido con 64 muestras. Antes `exact` era un alias de `high`.
- Los radios por fotogramas admiten hasta 8 valores (antes 6) y un radio con decimales (`6.9`) ya no se redondea.
- Añade pruebas JUnit con los ejemplos de la wiki, formas sin huecos (alma de los hilos, piezas enteras, sin cavidades, idénticas a un barrido de fuerza bruta) y deterministas, y renders de comprobación con `KOMAEDIT_SPLINE_RENDER`.
- **Smoothblocks con los perfiles de ezEdits.** `-w` acepta `Slabs`, `SlabsAndStairs`, `SlabsAndStairs2D`, `Layers` (capas de nieve) y `SSW` (losas, escaleras y muros), con la cobertura `C:` de 0 a 1 y materiales fijos por variante: `-w SlabsAndStairs(C:0.7,Slab:oak,Stair:spruce)`. Funciona igual en las figuras de tubo, `deform`, `surface`, `smooth`, `inflate`, `deflate`, `smoothblocks`, `place`, `array` y `scatter` (también en sus pinceles). Siguen valiendo `slabs`, `stairs`, `stairs:0.7` y `-c`.
- `SlabsAndStairs` elige ahora las esquinas de las escaleras en 3D, mirando a las vecinas y a la regla de Minecraft; el comportamiento anterior, escaleras rectas una a una, es `SlabsAndStairs2D`.
- Material por defecto: la pieza del mismo nombre o, si el bloque no la tiene, la del color más parecido según la media de las texturas vanilla (ΔE de CIELAB), en lugar del color de mapa. La tabla de familias cubre más casos (pizarra reforzada, verruga del Nether, basalto liso, cobre cincelado y encerado…); la madera usa su valla como muro.
- Las capas de nieve solo se colocan con apoyo, y los muros solo donde encajan mejor que el bloque.
- El holograma dibuja capas y muros, y el Studio recorre los perfiles nuevos en la fila **Piezas**.
- **Envejecer, rehecho por elementos.** Los muros reciben un perfil de altura arruinada por columna: bajan en el centro de los lienzos, en los extremos sueltos y junto a puertas y ventanas, y aguantan en esquinas, pilares y muros gruesos; el borde roto respeta el talud del material, queda dentado y nunca deja agujeros con muro entero encima. Los tejados y forjados se hunden a manchas desde el centro de la luz (según su distancia de apoyo real) y la madera, la lana y el vidrio se pierden mucho antes que la piedra; del vidrio quedan restos de panel. Sustituye al desgaste por exposición, que pelaba aristas y almenas primero y dejaba muros como un queso.
- Envejecer: lo que se queda sin unión con el suelo cae siempre, también con `-d 0` (antes podía quedar flotando). El escombro de los muros cae a su pie, por dentro y por fuera, y se amontona en los rincones; la madera caída se pudre con la intensidad.
- Envejecer: musgo, grietas, desgaste, podredumbre, corteza y óxido salen en manchas con gradientes con sentido (musgo desde el suelo, al norte, a la sombra y en churretes bajo ventanas y cornisas; grietas junto a lo roto; óxido según la intemperie). El descortezado ya no llega al 50-90 % a intensidad máxima. La vida sigue al daño, apenas hay alfombra de musgo bajo techo y la hiedra también sube desde el suelo por las caras húmedas.
- Añade pruebas JUnit del envejecimiento (esquinas frente a centros, nada flotando, sin huecos bajo muro entero, madera antes que piedra, autocorrelación de las variantes, escombro al pie de los muros, hiedra desde el suelo, determinismo por semilla) y renders de comprobación con `KOMAEDIT_WEATHER_RENDER`; los de antes y después están en `docs/renders/envejecer/`.
- **Rediseño del Procedural Studio.** Todo vive en un único panel opaco a la derecha (barra de herramientas, etapas con icono y nombre, contenido desplazable y un pie fijo con figura, material, estimación, estado y Construir); el mundo queda libre, el chat se ve y el marcador del servidor ya no se transparenta. Fuera la barra inferior, la cabecera sobre el mundo, el lema, la tarjeta de nodos duplicada, el segundo botón «Añadir puntos» y la tarjeta de navegación fija.
- Jerarquía nueva: título de etapa en negrita, secciones en color de acento con una línea, etiquetas en gris y valores en acento; Construir es la única acción con relleno. Sin mayúsculas forzadas, filas de 20 píxeles en lugar de 25–30 e interruptores con pulsador para las opciones de sí o no.
- La etapa Trayectoria enseña la lista de nodos (un clic elige el nodo para moverlo) y el estado abierto o cerrado; el nombre de la receta y Guardar pasan a la etapa Recetas.
- Todo el Studio, el HUD de captura y los estados del holograma salen en el idioma del cliente: nombres de figuras, modos, fórmulas, climas, etiquetas que cambian con la figura y todos los mensajes, en `es_es.json` y `en_us.json`. El buscador de figuras también reconoce el nombre traducido.
- Corrige los `%` sin escapar de varias ayudas, que Minecraft mostraba mal.
- Código: `StudioLayout`, `Column` y `Rect` (lógica pura con pruebas a varias resoluciones y escalas de GUI) reparten la pantalla, y `StudioUi` dibuja cada control y registra en el mismo paso qué hace al pulsarlo, con la rueda o con clic derecho: desaparecen los métodos de clic que repetían las coordenadas del dibujo. Se elimina `LiveBuildScreen`, que no se usaba. Una prueba impide volver a escribir frases a fuego en las clases del Studio.
- Añade `docs/EZEDITS_PARITY.md`: la wiki de ezEdits página a página frente a KomaEdit (orden, clase y estado: completo, parcial, falta o en curso).
- Añade los **pinceles de colocación** `scatter` (alias `dispersar`, `sc`) y `array` (alias `hilera`, `ar`), y el pincel `place` pasa al motor de `/komaedit place`: todas las estructuras, alineaciones (también `ViewDiff`, con un segundo clic) y banderas. `scatter` reparte por defecto en una caja de 40³ centrada en el clic; `array` coloca a lo largo de un trazo marcado con el clic izquierdo. Con `-p` el pincel `place` sigue usando la colocación con holograma de antes.
- Añade a los ruidos el tipo `Shard` (con nitidez `h`), las distancias celulares `m1`, `m4`, `m99` (Minkowski) y `r` (redondeada), los retornos `rounded` y `noiseLookup` (`cN`, `cF`) y las distorsiones de dominio `Flow` y `Turbulence`, con implementación propia.
- Añade la máscara y el patrón `#hotbar` (los bloques de la barra rápida).
- Añade `/komaedit sel catenary <puntos> [comba] [dirección]` (alias `catenaria`): una selección convexa colgando como una cadena entre el principio y el final de la selección, con la comba relativa al vano como `//selcatenary`.
- Añade las **paletas de serie del servidor** en `config/komaedit/palettes.json`, que todos usan con `##nombre` y que salen en `/komaedit palette list default`.
- Añade **permisos finos** por orden y modo (`komaedit.build.deform.noise`, `komaedit.palette.save`, `komaedit.select.catenary`…) y los paquetes `komaedit.permpack.basic`, `intermediate`, `advanced` y `admin`, como la página de permisos de ezEdits. Los permisos amplios de siempre siguen funcionando igual; `/komaedit permisos` muestra cuáles tienes.
- Añade `/komaedit info` y `/komaedit reload` (permiso `komaedit.admin.reload`), que recarga `config.json` y las paletas del servidor sin reiniciar.
- Añade los alias `/komaedit pincel none` y `/komaedit survival` (como `tweak`).
- `-b` de `array` busca la superficie hasta 96 bloques, como ezEdits (antes 48).
- Los avisos de permiso salen en español («Te falta el permiso …»).

## 1.3.0 (estable, 2026-10-18)

- Añade la **colocación de estructuras** de ezEdits: `/komaedit place` (alias `colocar`), `/komaedit array` (alias `hilera`) y `/komaedit scatter` (alias `dispersar`), con la forma `<estructura> [<primaria>] [<secundaria>] [banderas]` y la cadena dimensiones → escala aleatoria → orientación → simetrías → giros de 90° → alineación. Se calcula en un worker, se coloca de abajo arriba en una sola edición deshacible con //undo y, donde se lee el mundo, sin pisar lo que cambie mientras tanto.
- Añade las alineaciones `Constant`, `Random`, `Noise`, `Aim`, `Upward`, `PlayerRelative`, `SurfaceNormal`, `Expression` (con `rx`, `ry`, `rz` y espacios `WORLD`, `LOCAL` y `NORMALIZED`), `Tangential`, `Orthogonal` y las mezclas con pesos (`10%C,2%R`), con direcciones escritas como `east-z+(0,0.5,0)` o `2*up+aim`, el ajuste `-j` (`MULTIPLES_90` … `DIAGONALS_5_1`) y la perturbación `-x`.
- Añade las banderas comunes `-s`, `-o`, `-k`/`-c`, `-f`, `-r`, `-a`, `-w slabs|stairs[:cobertura]` e `-i`, las de dispersión `-h` (`Active`, `Box`, `Ellipsoid`, `Cylinder`, `Saved`), `-d`/`-e`, `-m`, `-n`, `-u`, `-l` y `-t`, y las de array `-g`, `-y`, `-q`, `-p`, `-n` y `-b`.
- Añade las estructuras `Clipboard` y `Schematic` (origen `INHERENT`/`CENTER`, `PasteMethod` `FAST`/`SMOOTHED` con `FillBias`, `Rotation`, schematics por expresión regular con `%p`), `Shape` con 17 formas propias (cono, cristal, cubo, rizo, cilindro, elipsoide, pelo, corazón, judía, hoja, limón, cebolla, polígono, pirámide, superesfera, tetraedro y toro) o una fórmula, `Expression`, `TexturedShape` e `Icosphere` (roca con aleatoriedad, subdivisiones y plataforma), con las opciones comunes `RO`, `WO` y `OJ` y, en las procedurales, `Origin:BOTTOM` para apoyarlas en el suelo.
- La dispersión busca superficies y normales en una foto del mundo, filtra por dirección y por máscara de WorldEdit (comprobada fuera del hilo del servidor), aplica la densidad y reparte los puntos por repulsión con semilla.
- `RegionOperationService.capture` lee una región cualquiera y entrega la foto, para operaciones que montan su propio plan.
- El pincel de colocación acepta también `Schematic`, `Shape`, `Expression`, `TexturedShape` e `Icosphere` (registradas en `StructureSources`), y la dispersión usa las selecciones guardadas (`-h Saved(Name:…)`) y las paletas guardadas (`#nombre`).
- Añade pruebas JUnit de las formas y la icosfera, la alineación, el ajuste de direcciones, la dispersión con semilla, los arrays, el voxelizado (copia exacta, giros, escalas, SMOOTHED, aire, solapes, losas y escaleras), las banderas y los ejemplos de la documentación, y renders de comprobación con `KOMAEDIT_PLACEMENT_RENDER`.
- Añade `/komaedit deform` (alias `deformar`) con los modos de `//ezdeform` de ezEdits: `hexagonalize` (columnas de tapa plana, red de ángulo variable, hueco y giro), `noise` (desplazamiento por ruido, `-z`, `-h`, `-v`), `rotate` (giro según la mirada, `-o`), `voronoialize` (trozos convexos con hueco), `voronoialize2` (facetas planas repartidas por la superficie, `-r` y `-n`) y `voxelize` (cuboides por mayoría con escalas por eje, distorsión, `-i`, `-j`, `-h` y `-v`).
- Añade `cylindrify` y `spherify` (Mercator o LAEA con `-l`): proyectan la selección sobre un cilindro o una esfera nuevos, encima de ella o alrededor del jugador, con `-r`, `-d`, `-x`, `-i`, `-j`, `-a`, `-f`, `-o`, `-s` y `-t`. La caja de salida se lee y se escribe de forma condicional y se avisa de su volumen antes de empezar.
- Añade `/komaedit surface` (alias `superficie`) con `fuzzify`, `rockify`, `voronoify` y `noisify` sobre una distancia exacta a la superficie, con suavizado, `-c` (solo tallar), `-e` (solo crecer), `-m` (lista de bloques y etiquetas) y `-t` (conserva la topología con la prueba de punto simple).
- Añade `/komaedit smooth` (radios por eje, iteraciones y sesgo), `inflate`, `deflate` (elipsoides exactos) y `smoothblocks <perfil> [radio] [sesgo]`, con alias en español.
- Todas estas operaciones admiten `-w <perfil>` con los nombres de ezEdits (`Slabs`, `SlabsAndStairs`, cobertura con `(C:0.7)`), reutilizando las losas y escaleras de las figuras de tubo.
- El motor de operaciones sobre la selección puede leer y escribir una caja extra fuera de la selección.
- Añade los **pinceles de ezEdits** sobre el sistema de brochas: `/komaedit pincel` (alias `ezbrush`) liga a la herramienta de la mano `paletteshift`, `gradient`, `gradientstroke`, `petalpainter` o `place`. Cada clic se captura repartido por ticks, se calcula en un worker y se aplica como una sola edición de //undo; con `-p` queda en vista previa y se aplica con `/komaedit pincel aplicar`.
- **Desplazar paleta** (`paletteshift`): cada bloque de la paleta pasa al que tiene N posiciones más allá (clic derecho hacia delante, izquierdo hacia atrás), con las losas y escaleras de cada material y `-r` para dar la vuelta.
- **Degradado** (`gradient`) entre dos puntos, por planos o por distancia al inicio (`-d euclidean|manhattan|chebyshev`), y **Trazo de degradado** (`gradientstroke`) a lo largo de una polilínea o del eje al borde (`-d`), con interpolaciones `NONE`, `LINEAR`, `TAPERED`, `BEZIER` y `SIN`, sangrado, ruido (`-n`, `-z`), aire (`-a`), losas y escaleras del material (`-w`) y puntos GLOBAL o PER_ITEM con la tecla F.
- **Pintor de pétalos** (`petalpainter`): follaje en capas sobre la máscara (`-m`, por defecto `#fullblock`) con densidad, ruido y piezas de 1 a 4; repasar espesa y el clic izquierdo lo quita.
- **Pincel de colocación** (`place`): pega el portapapeles en cada clic con alineación primaria + secundaria (`Constant`, `Aim`, `Upward`, `SurfaceNormal`, `PlayerRelative`, `Random`) ajustada a giros de 90°, `Origin`, `Rotation`, `-a` y `-x`. Las estructuras salen de un registro (`StructureSources`) preparado para las del motor de colocación.
- Añade la **supervarita**: `/komaedit superwand` (alias `supervarita`) con los modos `trace`, `position`, `relative` y `grab` escribe en la selección de WorldEdit (cuboide, esfera, cilindro, polígono o convexo); clic izquierdo quita el último punto, Mayús + izquierdo cambia de modo, F invierte el orden y Mayús + F desplaza los puntos.
- Con un pincel o la supervarita en la mano, el cliente ya no rompe bloques con el clic izquierdo ni cambia de mano con la F: las acciones viajan al servidor como un paquete propio.
- Registra el holograma de vista previa de las brochas (`preview_hologram`), que el servidor enviaba sin que el cliente lo recibiera.
- Añade pruebas JUnit del desplazamiento de paleta, los degradados y sus interpolaciones, el trazo, la distribución de pétalos, la máscara, la alineación, las opciones de los pinceles y los puntos y modos de la supervarita.
- Añade el **texturizado** `/komaedit texture` (alias `textura`) con los doce modos de `//eztexture` de ezEdits y sus argumentos y banderas: `ambient` (oclusión ambiental por rayos), `axisgradient`, `blend`, `blocklight`, `cells` (Voronoi con repulsión), `curvature`, `flow` (líneas pegadas a la superficie que siguen un ruido, con inercia, gravedad y relleno), `noise`, `pointlight` y `sunlight` (ángulo a la luz, atenuación y sombras suavizadas), `shift` y `advanced`.
- `advanced` combina texturas con la notación de ezEdits: `Add`, `Subtract`, `Multiply`, `Divide`, `WeightedAverage`, `Darken`, `Lighten`, `Difference`, `Screen`, `Adjust`, `Invert` y `Blend`, anidables. Los ruidos y paletas aceptan los de serie y los guardados del jugador, y `@@nombre(…)` cambia parámetros de un ruido con nombre (`@@ridged(Freq:0.12)`).
- `-w` conserva escaleras, losas, muros, vallas, botones, placas y trampillas con el material más cercano de la paleta que tenga esa pieza; `-d` añade tramado entre bloques vecinos de la paleta.
- Añade `/komaedit vines` (`enredaderas`), `moss` (`musgo`), `slabmerge` (`unirlosas`) y `statecycle` (`ciclarestado`), los comandos de región de ezEdits; las enredaderas de vanilla se cuelgan con sus caras, tallo y punta.
- Añade la **vidriera degradada** `/komaedit glassgradient` (`vidriera`): busca en haz las capas de cristal tintado que más se acercan a cada color (OKLab, colores medidos en las texturas de 1.21.1), con fondo fijo (`-c`) o el mejor bloque opaco detrás (`-b`), y la coloca delante del jugador.
- Las operaciones de región aceptan cualquier máscara de WorldEdit que mire bloques: se evalúa en el worker sobre la foto con un `Extent` de solo lectura, sin tocar el mundo.
- La captura de región puede guardar la luz de bloque y del cielo cuando la operación la pide, y la luz que emite cada estado.
- Registra en WorldEdit las máscaras de ezEdits para cualquier orden (`//set`, `//replace`, `//gmask`, pinceles…): `#aim`, `#attached`, `#blocklight`, `#clipblocks`, `#current`, `#eznoisemask`, `#fullblock`, `#fuzzypalette`, `#infested`, `#lightsource`, `#near`, `#palette`, `#radialgradientmask`, `#schemblocks`, `#truelight` y `#vectorgradientmask`, con sus alias.
- Registra los patrones `#aim`, `#palette`, `#eznoisepattern` (y los atajos `#ridged`, `#smoothcells`, `#voronoiedge`), `#radialgradientpattern`, `#vectorgradientpattern` (`#vectorgradient`) y `#selection`.
- Añade las paletas guardadas por jugador y mundo: `/komaedit palette` (alias `paleta`) con `list`, `save`, `delete`, `fetch`, `place`, `swap`, `print`, `encode` y `decode`, y `#nombre` en cualquier paleta, también en los degradados.
- Añade las paletas de serie `##Beige`, `##Brown`, `##DustyBrown`, `##EnchantedDark`, `##EnchantedWarm`, `##EnchantedBright`, `##LegacyWool`, `##Light`, `##Moss`, `##Ice`, `##Rocks`, `##Leaf`, `##LeavesAll`, `##Sand` y `##ShiningGold`, con listas propias.
- Añade los ruidos guardados: `/komaedit noise` (alias `ruido`) con `list`, `save`, `delete` y `print`, y nueve ruidos de serie por nombre (`ridged`, `smoothcells`, `voronoiedge`, `clouds`, `marble`, `veins`, `pebbles`, `dunes`, `static`) donde se acepte un ruido.
- Añade `/komaedit sel` (alias `seleccion`): `list`, `save`, `load [-h]`, `delete`, `next`, `here`, `invert`, `delpos2`, `encapsulate` y `encapsulatenear`, como las órdenes de selección de ezEdits.
- **Studio más cómodo y rápido.** Buscador de figuras sin tildes por nombre, id, alias y descripción (`Ctrl+F` o `/`), familias (Tubo, Eslabones, Pieles, Orgánicas), favoritas con ★ y las cuatro recientes; favoritas y recientes se guardan por jugador en `config/komaedit/studio.json`.
- Los controles numéricos aceptan rueda (sobre botones y valor), `Mayús` para pasos grandes, arrastre horizontal como deslizador, escribir el valor con un clic y clic derecho para volver al de serie, con una barra que enseña el valor dentro de su rango. Las filas ‹ › también responden a la rueda y al clic derecho.
- Ayuda al pasar el ratón: qué hace cada control, su rango, paso y valor de serie; descripción completa de cada figura.
- Deshacer y rehacer de ajustes dentro del Studio (`Z`, `Y`, botones ↶ ↷), con 100 pasos y los cambios seguidos del mismo control fundidos en uno; `Ctrl+Z` sigue deshaciendo en el mundo.
- Presets por figura (Compacto, De serie, Amplio, Robusto) y variante al azar con semilla (`R`).
- Recuento estimado de bloques antes de Construir y confirmación con segunda pulsación por encima de 250 000 bloques; aviso en rojo por encima del límite de serie del servidor.
- Atajos de teclado (`1`–`8`, `Tab`, `B`, `H`, `Ctrl+S`, `Ctrl+Supr`, `RePág`/`AvPág`) con chuleta en `F1` o `?`, y botón para ocultar el holograma.
- Corrige que escribir una `k` en el nombre de la receta o en el buscador de bloques cerrara el Studio, y que el personaje se moviera al escribir el nombre.
- La barra lateral, la barra superior y el pie se adaptan a pantallas bajas y escalas de GUI grandes, y las filas desplazadas bajo la cabecera o el pie ya no responden a clics.

- Añade la edición de puntos de trayectoria por comando: `path insert`, `remove`, `set`, `shift`, `reverse`, `close on|off`/`open`, `mirror` (con `append` para completar una curva simétrica), `rotate`, `snap`, `smooth`, `simplify` y `subdivide`, y `path points` con botones para insertar, quitar o mover cada punto. Ej.: `/komaedit path insert 3`, `/komaedit path mirror x append`.
- Añade deshacer y rehacer de la edición de puntos (`path undo`, `path redo`), con 64 pasos por jugador; arrastrar el mismo nodo cuenta como un paso. `path undo` ya no quita siempre el último punto: deshace el último cambio; el comportamiento anterior pasa a `path pop`.
- Añade generadores de trayectoria: `path polygon`, `path spiral`, `path helix`, `path arc` y `path catenary` (cadena colgante entre el primer y el último punto, como `//selcatenary` de ezEdits, con comba y dirección `down|up|left|right`). Ej.: `/komaedit path catenary 8`.
- Añade recorridos guardados con nombre por mundo y jugador: `path save|load|list|delete`, con escritura atómica en `<mundo>/komaedit/players/<uuid>/paths/` (formato nuevo, documentado).
- Añade `/komaedit estimate` (alias `estimar`): bloques, chunks, caja, memoria y tiempo aproximado sin construir. Ej.: `/komaedit estimate coil stone 8`.
- Los Build de más de `confirmBuildAboveBlocks` bloques (250 000 por defecto, clave nueva y opcional de `config.json`) esperan a `/komaedit confirm` con botones en el chat, también desde el Studio.
- Rehace `/komaedit help [tema]` (alias `ayuda`) por temas, con comandos clicables que se escriben solos en el chat.
- Los errores de figura, perfil, extremo, paleta, bandera, parámetro, tema de ayuda o recorrido desconocidos proponen «¿Quisiste decir…?», y el autocompletado de figuras, perfiles y paletas muestra su nombre.
- Añade el alias `ruta` de `path` y la tecla **Insert** del editor en vivo para insertar un nodo a mitad.
- Añade pruebas JUnit de la edición de puntos, los generadores (catenaria incluida), el historial, «¿quisiste decir…?», las estimaciones, la ayuda y el formato de recorridos guardados.

- Añade `/komaedit shape` (alias `forma`) con las formas de `//ezshapes` de ezEdits: `cone` (base elíptica, giro, `-d` punta abajo), `polydome` (domo facetado con `-v` para pintar las aristas), `polygon` (prisma regular en cualquiera de las 26 direcciones o hacia la mirada), `square` (`-f` caras, `-w` paredes), `tetrahedron` y `torus` (secciones `circle`, `diamond`, `rounded_square` y `square`). Banderas `-h` (hueca, cáscara de un bloque sin huecos por las diagonales), `-o` (orientar a la mirada) y `-s` (mover la selección a la forma).
- Añade `/komaedit noisegen` (alias `ruidogen`) con los modos `heightmap`, `terrain` y `advanced`: paleta por alturas, ruido con la notación de ezEdits, altura, fuerza por alturas, umbrales con fórmulas, zoom (`-z`), semilla (`-s`, se dice en el chat para repetirla), desplazamiento (`-o`), estirado vertical (`-l`), máscara (`-m`, genera encima de lo que ya hay), coordenadas centradas (`-c`) o normalizadas (`-n`), mapa de alturas en advanced (`-h`), modo suave con nieve en capas y lagos planos (`-t`) y ruido 3D en el mapa de alturas (`-y`).
- Añade `/komaedit flowfield` (alias `flujo`): campos de flujo en la selección con paleta por número de pasadas, líneas absolutas o en porcentaje, iteraciones, velocidad, escala de paleta, inercia, gravedad, temblor, borde, transformación de coordenadas con fórmulas (`-x/-y/-z`), progresión de fuerza, rotacional (`-c`), relleno (`-f`), modo 3D (`-t`) y mapa de alturas sobre el terreno (`-h surface|above`) con máscara de salida (`-m`).
- Añade `/komaedit flowline` (alias `lineaflujo`): líneas de flujo desde los ojos hacia la mirada con gravedad, inercia, varias líneas con azar (`-l`, `-r`), pegado a las superficies (`-s`) y selección convexa de WorldEdit a lo largo de la línea (`-c`).
- Los generadores calculan en un worker; lo que necesita leer el mundo (máscaras y superficies) usa la foto de las operaciones sobre región y escribe solo donde el bloque no ha cambiado. Todo queda en una sola edición deshacible con //undo. Las paletas y los ruidos guardados (`#nombre`) también valen en los generadores.
- Añade la **Hiedra viva**: `/komaedit ivy` (alias `hiedra`) hace crecer una enredadera desde los puntos P o desde el bloque que miras sobre lo que ya hay construido. Las puntas se pegan a las caras enteras, trepan muros, cruzan tejados, se ramifican, cuelgan con gravedad de dinteles y aleros y florecen; cada bloque lleva sus caras y propiedades de vanilla (`vine`, `glow_lichen`, `moss_carpet`, hojas persistentes, `cave_vines` con bayas, `spore_blossom`).
- Añade cuatro estilos (`hiedra`, `florido`, `selvatico`, `cueva`) y las banderas `-l` (largo), `-b` (ramas), `-g` (cuelgue), `-n` (tallos) y `-seed`; con la misma semilla sale la misma hiedra. Captura repartida por ticks, cálculo en un worker, una sola edición deshacible con //undo y sin pisar bloques puestos mientras crecía.
- Registra el avance por ticks de la captura del entorno, que no llegaba a ejecutarse.
- Añade paletas con la notación de ezEdits en los degradados: `##Nombre`, `-` (invertir), `(a:b)` (tramo), `*n` (repetir) y `[…]` (agrupar), compatibles con la lista `a;b;c`.
- Añade ruido configurable con la notación de ezEdits (`Perlin(f:0.04)`, `Ce(cD:e,cR:sub)`…) sobre FastNoiseLite (MIT): fractales, distorsión de dominio, mapeo de valores, ruido blanco, Gabor y retornos celulares derivados.
- Añade el motor de operaciones sobre la selección: lectura repartida entre ticks, cálculo en un worker y escritura condicional por lotes, deshacible con //undo.
- Añade `/komaedit tweak` (alias `retocar`): `deinfest`, `persist`, `waterlog` y `wax` sobre la selección.
- Añade **Envejecer** (`/komaedit weather`, alias `envejecer`): convierte la construcción seleccionada con WorldEdit en una ruina creíble. El desgaste sigue la exposición a la intemperie (caras y vecinos al aire, ponderados por la distancia al cielo abierto: lo que está bajo techo apenas se gasta), lo que se queda sin apoyo cae según el vano que aguanta cada material y forma montones de escombro con losas y escaleras, y crecen musgo, hierba, helechos, enredaderas, raíces y telarañas donde tiene sentido.
- Añade una tabla de variantes envejecidas que conserva las propiedades del bloque: musgo, grietas, pérdida del pulido, óxido del cobre por pasos (el encerado no cambia), madera descortezada y tablones podridos.
- Añade cuatro climas (`templado`, `desierto` con arena y terracota, `nevado` con nieve y hielo, `hundido` con agua, algas y kelp), intensidad, derrumbe y vida de 0 a 100, semilla repetible y charcos de agua estancada (`-agua`).
- Añade la categoría **Envejecer** al Studio.
- Añade la figura **Expresión** (`expression`): una fórmula del jugador en espacio de tubo (`x`, `y` de -1 a 1 en la sección, `z` a lo largo en radios, más `t`, `r`, `a` y `n`) decide qué bloques se colocan (salida > 0) y, con **Patrón figura**, su material (valor en `(0, 1]`).
- Añade un compilador de fórmulas propio, sin bucles ni estado compartido: operadores `+ - * / % ^`, comparaciones, `&& || !`, ternario, 26 funciones (con `noise` determinista), definiciones `nombre = valor;`, nombres sensibles a mayúsculas, límites de 256 caracteres, 16 definiciones, 40 niveles y 400 operaciones, y errores en español con la posición. Evalúa 6–12 veces más rápido que el motor de WorldEdit 7.3.8 con las mismas fórmulas.
- Acota el alcance de la fórmula por análisis (`r <= 1 && …`) para no recorrer las esquinas de la sección: `r <= 1` cuesta lo mismo que el perfil círculo.
- Añade cinco fórmulas de serie (ventanas, raíles, espiral, celosía y costillas), una fila **Fórmula** y un campo editable en el Studio, y `preset:` en las expresiones de figura.
- Añade `/komaedit expr` y `/komaedit expresion <radios> [banderas] [patrón] <fórmula…>`, con nombre de serie y `n` pegado (`ventanas8`).
- Guarda la fórmula propia como texto en recetas, instancias y paquetes (formato de receta 4) y la envía por red; los formatos 1–3 se leen sin migración.
- Añade el **motor exacto** opcional (`engine:exact`, fila **Motor** del Studio) para Chainlink, Rings, Beads, Oscillate, Red, Honeycomb, Knots y Coil: cada figura se evalúa como función implícita en espacio de tubo, sin huecos, con las proporciones del motor clásico y heredando extremos, normales, radios por fotogramas, torsión y la curva de modificadores. El motor clásico sigue siendo el predeterminado y no cambia ninguna figura existente.
- Las figuras con motor exacto también admiten **losas y escaleras** (`smooth`, `coverage`, filas **Piezas** y **Cobertura**).
- **Patrón figura** usa el valor implícito de las figuras con motor exacto (eslabones, cuentas, familias de hilos y puntales por franjas de paleta).
- Añade la figura **Red** (`fishnet`): dos familias de hilos helicoidales a ±45° con celdas cuadradas a cualquier escala.
- El comando general acepta expresiones de figura entre comillas, por ejemplo `/komaedit build "coil(engine:exact,end:round)" stone`.
- Añade pruebas JUnit del motor exacto: almas de hilo sin huecos en rectas, diagonales y curvas, cinta sin agujeros, cuentas cerradas, determinismo, volumen frente al clásico y opción por defecto sin cambios.

## 1.2.0 (estable, 2026-10-17)

- Añade **losas y escaleras en la superficie** de las figuras de tubo (`sweep`, `braid`, `noisetube`): cada bloque del borde se mide por octantes con la función implícita de la figura y se sustituye por la losa o escalera orientada que mejor encaja, o se rellena un hueco casi lleno.
- Añade las banderas `-w slabs|stairs` y `-c <cobertura>` a los comandos de tubo, las opciones de receta `smooth` y `coverage`, y las filas **Piezas** y **Cobertura** al Studio.
- Calcula las esquinas de las escaleras con la misma regla que Minecraft para que el mundo construido coincida con el holograma.
- Elige la pieza del mismo material que el patrón (por nombre, con tabla para los casos sin convención y, si no existe, por color de mapa), también con patrones aleatorios y degradados.
- Dibuja las losas y escaleras en el holograma con su forma real, por medios bloques.
- Corrige que una sola receta o instancia ilegible (p. ej. de la 4.7, con una figura retirada) desactivase KomaEdit en todo el mundo con «The KomaEdit project is not initialized for this player»: ahora se omite con un aviso en `latest.log` y el proyecto sigue abierto.
- Añade el doblado de estructuras: `/komaedit bend` (alias `doblar`) curva el portapapeles de WorldEdit a lo largo de la trayectoria, repitiendo copias enteras o estirando una sola, sin huecos por fuera de las curvas y con escaleras, troncos y vallas girados para seguirla.
- Añade los modos de Kitbash **Doblar** y **Estirar**, que meten el módulo doblado en la instancia de la receta.
- En modo `upright` el módulo se asocia a la vertical de cada punto, así que en las cuestas los muros y postes quedan a plomo.

## 1.1.0 (estable, 2026-10-17)

Primera publicación estable desde `1.0.0`; recoge todo lo integrado en `staging` sobre `4.8.0-alpha.1`.

- Añade el motor de **espacio de tubo**: voxelizado inverso por ladrillos de 8³, árbol de esferas para localizar el eje y figuras implícitas estancas por construcción.
- Añade **Perfil 2D** (`sweep`) con diez perfiles (círculo, cuadrado, rombo, redondeado, polígono, estrella, flor, cuerda, elipse y rectángulo), relleno macizo o hueco y pared cerrada por morfología.
- Añade **Trenza** (`braid`) y **Tubo erosionado** (`noisetube`), este último sin fragmentos flotantes.
- Añade trayectoria Kochanek–Bartels con corrección por cuerda, marcos de mínima rotación con cierre de lazos y normales `consistent`, `horizontal` y `upright`.
- Añade progresión de radio por fotogramas (`2,0.3:12,2`), extremos `flat`, `soft`, `spike`, `round` y `cube`, torsión por diámetro y giro inicial/final.
- Aplica escala, espaciado y torsión de los modificadores dentro del espacio de tubo, sin deformación posterior ni puentes.
- Añade `/komaedit sweep`, `/komaedit perfil`, `/komaedit braid`, `/komaedit trenza`, `/komaedit noisetube` y `/komaedit erosion` con banderas `-e -n -t -r -p -q -s -d -a -x -k -f -hollow -fill`.
- Añade filas de Perfil, Relleno, Extremos y Normales al Studio para las figuras de tubo.
- Permite nombres simbólicos en expresiones de figura (`profile:star`, `end:round`, `hollow:true`).
- Amplía de 16 a 32 los parámetros avanzados por receta.
- Persiste recetas, instancias y bitácoras dentro de cada mundo, separadas por UUID, en lugar de eliminarlas al desconectarse.
- Migra de forma no destructiva los datos heredados de `config/komaedit/` al primer acceso al mundo.
- Añade escrituras atómicas, recuperación de temporales, respaldos `.bak` y checksum SHA-256 para la geometría de instancias.
- Añade `/komaedit project status` y `/komaedit project backup`, con retención configurable de backups ZIP.
- Permite reabrir una instancia desde el Studio recuperando también su trayectoria editable.
- Registra el progreso de jobs de larga duración y marca operaciones interrumpidas después de un cierre inesperado.
- Añade permisos granulares para trayectoria, figuras, recetas, instancias, selección, pintura, clipboard, historial y backups.
- Añade límites configurables por operación y para jobs concurrentes en `config/komaedit/config.json`.
- Internacionaliza en español e inglés la navegación, estados y acciones principales de Procedural Studio.
- Añade pruebas JUnit para almacenamiento atómico, recuperación, posiciones empaquetadas y curvas de interpolación.
- Permite recuperar manualmente la publicación de una prerelease de `staging` cuando GitHub no emite el evento automático, sin habilitar publicaciones manuales de `main`.
- Añade la figura procedural **Rayos**, con núcleos quebrados deterministas, anclajes exactos y ramificación configurable de `2` a `8`.
- Añade bifurcaciones secundarias en densidades altas y una corona exterior especial para trayectorias cerradas, manteniendo el centro completamente hueco.
- Añade `/komaedit lightning`, `/komaedit rayos`, `/komaedit lightningcircle` y `/komaedit circulorayos`, con materiales eléctricos predeterminados y compatibilidad con patrones de fuego.
- Añade la figura procedural **Telaraña**, con nudos gruesos en P1 y P2 unidos por un puente fino, ahusado y ligeramente curvado.
- Convierte tres o más puntos en anclajes radiales ordenados, con radios rectos y vueltas cóncavas adaptadas a su distribución.
- Añade controles de apertura, separación, grosor y espiral, holograma exacto, degradados y `/komaedit web`.
- Elimina la categoría, generadores, comandos, materiales secundarios y hologramas de Assets naturales.
- Mueve Pilar monumental y Pilares arqueados exclusivamente a la categoría Estructuras, sin duplicarlos en Figuras.
- Conserva sin cambios las figuras procedurales existentes y su geometría.
- Separa el versionado de desarrollo (`mod_version`) del versionado estable (`release_version`).
- Añade automáticamente el SHA corto a la versión interna y al JAR de cada build de desarrollo.
- Publica cada merge a `staging` como prerelease `komaedit-staging-<versión>-<sha>` en GitHub Releases.
- Publica `main` únicamente como `komaedit-<release_version>`, sin nombres de canal, alpha ni SHA.
- Impide reutilizar una versión estable de `main` para un commit diferente.

## 4.7.0-alpha.1

- Añade la categoría lateral responsive **Assets** al Procedural Studio.
- Añade **Árbol épico**, generado desde un solo P1 con raíces, contrafuertes, tronco ahusado, ramas Bézier, ramificaciones, copa orgánica y lianas.
- Implementa crecimiento inteligente para árboles: analiza 16 sectores cercanos y orienta tronco, ramas y copa hacia el espacio libre.
- Ejecuta la misma adaptación ambiental en cliente y servidor; el holograma usa una caché ligera y el Build vuelve a validar el entorno.
- Añade **Roca monumental** con superelipsoides erosionados, grietas, estratos, musgo y piedras satélite.
- Añade **Tronco ancestral** con longitud ajustable, curvatura, taper, extremos huecos, raíces, ramas rotas y crecimientos.
- Añade **Raíces antiguas** con tocón retorcido, raíces radiales, arcos naturales, vegetación y elementos colgantes.
- Permite construir todos los assets con un único punto P1; P2 es opcional y puede orientar los assets alargados.
- Amplía el formato de receta a v3 con dos materiales independientes: principal y acento.
- Integra ambos materiales con catálogo completo de bloques, red, guardado, paquetes, instancias, actualización y protección de cambios manuales.
- Clasifica cada bloque por zona geométrica; tronco/hojas y piedra/musgo nunca se mezclan aleatoriamente.
- Añade controles y límites contextuales para tamaño, altura, longitud, detalle, relieve y orientación.
- Añade `/komaedit asset tree|boulder|log|roots <altura/largo> <tamaño> <detalle> [principal] [acento]`.
- Hace compacto el rail lateral automáticamente en ventanas de poca altura para conservar visibles todas las categorías.
- Conserva sin cambios las escamas, figuras, estructuras, degradados y torii existentes.

## 4.6.0-alpha.3

- Sustituye la curva central del torii por una interpolación recta entre las alturas de ambos pilares.
- Elimina la ondulación y la elevación artificial del centro cuando P1 y P2 están en terrenos desnivelados.
- Conserva únicamente la curvatura tradicional de los aleros en los extremos de la corona.
- Añade la categoría lateral **Estructuras** con accesos dedicados a Pilar monumental, Puente arqueado y Torii monumental.
- Separa las estructuras de la cuadrícula general de figuras para agilizar su selección.
- Corrige el cálculo del área desplazable del inspector para que controles inferiores como **Altura** no queden ocultos bajo el panel **Receta**.
- Conserva sin cambios la geometría de escamas y las demás figuras.

## 4.6.0-alpha.2

- Conserva la misma altura local en ambos pilares del torii aunque P1 y P2 estén en niveles distintos.
- Sustituye la coronación horizontal común por vigas adaptativas que conectan las dos alturas mediante una curva suave.
- Añade una elevación central proporcional al desnivel para que el techo se arquee de forma natural.
- Mantiene tangentes suaves junto a cada pilar y evita cambios bruscos de dirección.
- Aplica la adaptación al travesaño inferior, viga intermedia y todas las capas de la corona superior.
- Reposiciona ménsulas y placa central según las alturas deformadas.
- Conserva sin cambios el comportamiento del torii sobre terreno nivelado y todas las demás figuras.

## 4.6.0-alpha.1

- Añade **Torii monumental**, un portal japonés gigante construido entre las bases P1 y P2.
- Genera columnas inclinadas, basas escalonadas, collarines, doble sistema de travesaños, corona multicapa, aleros curvos, ménsulas y placa central.
- Mantiene las vigas niveladas cuando P1 y P2 se encuentran a alturas distintas.
- Amplía la altura máxima de recetas monumentales desde 128 hasta 256 bloques.
- Añade controles contextuales **Grosor**, **Detalle**, **Relieve**, **Curvatura** y **Altura**.
- Hace que la altura del torii avance en pasos de cuatro bloques dentro del Studio.
- Añade `/komaedit torii <altura> <grosor> <detalle 2–8> [patrón]`.
- Evita reintentos infinitos del holograma cuando P1/P2 o los parámetros producen un error geométrico determinista.
- Integra el torii con holograma exacto, materiales WorldEdit, degradados locales, recetas y modificadores.
- Conserva sin cambios escamas, mandalas, nubes, pilares, arcos y las demás figuras.

## 4.5.0-alpha.1

- Añade **Mandala radial**, una figura 3D orientada por P1→P2 con núcleo, anillos ondulados, pétalos sólidos, filigrana, radios y corona exterior.
- Añade controles contextuales **Tamaño**, **Simetría**, **Relieve** y **Giro** para mandalas.
- Añade `/komaedit mandala <tamaño> <simetría 2–8> [patrón]`.
- Activa un gizmo XYZ mundial para seleccionar nodos y moverlos de forma restringida sobre X, Y o Z.
- Escala las flechas del gizmo con la distancia de cámara y aplica movimiento local optimista para eliminar retrasos visuales.
- Evita que el holograma quede bloqueado después de una excepción mediante reintentos automáticos con espera progresiva.
- Conserva el último holograma válido mientras se calcula o recupera el siguiente.
- Amplía la distancia del holograma desde 512 hasta 4096 bloques.
- Detecta resultados geométricos vacíos y los trata como un fallo recuperable.
- Conserva sin cambios escamas, pilares, arcos, nubes y las demás figuras.

## 4.4.0-alpha.4

- Alarga los bancos nubosos antes de aplicar cada separación.
- Organicidad baja genera aproximadamente 4–6 masas por banco y Organicidad alta puede producir unas 6–10.
- Conserva el solapamiento, la erosión, la variación determinista y la separación ajustable de `alpha.3`.
- Mantiene sin cambios escamas, pilares, arcos y las demás figuras.

## 4.4.0-alpha.3

- Distribuye las nubes en bancos naturales de 2–5 masas solapadas en lugar de generar una única cadena continua.
- Añade el control independiente **Separación**, medido aproximadamente en bloques libres entre bancos.
- Varía cada hueco alrededor de ±20% y altera el tamaño de cada banco mediante una secuencia determinista para evitar repeticiones mecánicas.
- Mantiene **Organicidad** como control separado para conservar el detalle y los lóbulos de cada nube.
- Actualiza en tiempo real el holograma cuando cambia la separación desde Procedural Studio.
- Amplía `/komaedit cloud` y `/komaedit nube` con la sintaxis opcional `<separación> [patrón]`.
- Conserva sin cambios la geometría de escamas, pilares, arcos y las demás figuras.

## 4.4.0-alpha.2

- Añade **Nube orgánica**, una figura volumétrica continua orientada por el recorrido de puntos.
- Construye masas principales sólidas, lóbulos laterales, coronas superiores y estelas afinadas sin recurrir a formas 2D.
- Añade erosión superficial mediante ruido tridimensional determinista de escala amplia y detalle fino.
- Adapta los controles del Studio a **Tamaño**, **Organicidad**, **Densidad** y **Giro** al seleccionar la nube.
- Integra la figura con recetas, deformadores, patrones WorldEdit, degradados locales y holograma exacto.
- Añade `/komaedit cloud <tamaño> <organicidad 2–8> [patrón]` y el alias `/komaedit nube`.
- Conserva sin cambios los generadores de pilares, arcos, escamas y el resto de figuras existentes.

## 4.4.0-alpha.1

- Añade **Pilar monumental**, una figura sólida orientada por P1→P2 con base escalonada, fuste con éntasis, nervaduras, anillos ornamentales, contrafuertes y capitel.
- Añade **Pilares arqueados**, que levanta dos pilares desde P1 y P2 y los conecta con un arco profundo, dovelas, clave central, vigas superiores y refuerzos diagonales.
- Integra ambas figuras en Procedural Studio, recetas, holograma exacto, deformadores, materiales sólidos y degradados por figura.
- Adapta los controles de Figura a **Ancho**, **Detalle**, **Relieve**, **Giro** y **Altura** según el generador seleccionado.
- Amplía dinámicamente el desplazamiento del panel Figura para que los nuevos controles sigan accesibles en resoluciones pequeñas.
- Añade los comandos rápidos `/komaedit pillar` y `/komaedit pillararches` con patrones WorldEdit opcionales.
- Mantiene intactas la geometría, el muestreo y el sombreado de `scales` y `spiked_scales`.

## 4.3.0-alpha.3

- Elimina el retorno accidental al degradado global en bloques interiores o reconstruidos de **Scales**.
- Asigna las zonas superpuestas a la escama exterior dominante para impedir parches claros y cambios de propietario dentro de una misma pieza.
- Calcula el contorno mediante distancia física en bloques, evitando que el borde ocupe grandes sectores en las puntas estrechas.
- Reduce y endurece la transición del labio y los laterales para conservar un cuerpo oscuro con un borde fino y definido.

## 4.3.0-alpha.2

- Sustituye las bandas longitudinales de **Scales** por coordenadas locales independientes para cada escama.
- Reconstruye la fila, columna, raíz, cuerpo, laterales y labio de la escama sin modificar su geometría.
- Mantiene el cuerpo en la zona oscura de la paleta y concentra los materiales cálidos o luminosos en laterales y borde frontal.
- Compensa escala continua, torsión y espaciado variable para que el material permanezca adherido a cada escama deformada.
- Actualiza **Frente/reverso**, **Relieve** y **Filas alternas** para trabajar con las piezas reales de Scales y no con anillos completos.

## 4.3.0-alpha.1

- Añade métricas locales **Patrón figura**, **Frente/reverso**, **Relieve** y **Filas alternas**.
- Calcula el periodo real de cada figura para reiniciar el degradado en cada motivo, en vez de usar únicamente coordenadas globales.
- En escamas, combina la fase raíz-frente de cada fila con la altura del relieve para separar base, cuerpo y labio.
- Añade distribuciones específicas para paneles, anillos, cadenas, espirales, celdas, costillas, coronas y demás figuras.
- Reduce el coste de Exposición, Cavidades, Bordes y Curvatura mediante un índice hash de posiciones.
- Evita crear el índice geométrico cuando la métrica seleccionada no lo necesita.
- Aumenta la precisión del marco usado para deformaciones continuas mediante muestras cada `0.75` bloques.
- Amplía dinámicamente la reconstrucción entre vóxeles cuando la escala supera `100%`, conservando mejor escamas y detalles.
- Calcula dinámicamente la altura desplazable del panel Material según paletas y métricas disponibles.
- Mantiene el holograma activo al cerrar `K` y continúa actualizándolo al añadir puntos mediante `P`.
- Desplaza las caras del holograma ligeramente fuera del bloque para que siga visible después de construir.
- Conserva sin cambios `ShapeGenerator` y `SampledPath`; las figuras neutrales mantienen sus coordenadas originales.

## 4.2.0-alpha.2

- Fija el holograma al mundo componiendo la matriz de cámara completa antes de dibujar cada sección.
- Evita que el holograma se desplace o rote con la vista del jugador.
- Conserva los puntos después de Build; ahora solo se eliminan mediante **Limpiar** o `/komaedit path clear`.
- Renombra visualmente Ritmo como **Fusión procedural** para describir mejor su función.
- Mantiene completa la figura principal y superpone una figura secundaria cada N tramos.
- Deforma por separado la figura principal y la secundaria antes de fusionarlas.
- Evita conexiones cruzadas entre ambas geometrías cuando se usa giro, torsión, escala o espaciado variable.
- Mantiene intactos los algoritmos y coordenadas de todas las figuras base.

## 4.2.0-alpha.1

- Añade un holograma 3D de bloques que reproduce la geometría futura con el mismo motor usado por Build.
- Actualiza el holograma automáticamente al cambiar puntos, figura, escala, separación, grosor, giro o deformadores.
- Sustituye partículas por mallas persistentes agrupadas en secciones de 16×16×16 bloques.
- Renderiza únicamente caras expuestas, aplica distancia y frustum culling y limita las subidas a GPU por frame.
- Calcula la geometría en un worker de baja prioridad con debounce, generaciones cancelables y descarte de resultados obsoletos.
- Añade cancelación cooperativa a las operaciones geométricas largas sin cambiar las coordenadas generadas.
- Libera mallas y memoria al construir, cerrar el Studio o desconectarse del mundo.
- Evita regenerar el holograma mientras Build consume y reinicia la trayectoria.
- Conserva la colocación asíncrona, compacta y por lotes de las versiones anteriores.
- Surface y Kitbash muestran la figura base y se identifican como ajustes completados por el servidor al construir.

## 4.1.0-alpha.3

- Corrige la reutilización accidental de puntos entre builds consecutivos.
- Cada Build captura y consume su trayectoria antes de comenzar el siguiente brush.
- Evita que una figura nueva conecte su primer punto con el último recorrido de la figura anterior.
- Limpia también el estado abierto/cerrado del path y actualiza inmediatamente el holograma.
- Renombra `Modificar` como `Deformar` y aclara que es una función opcional que no edita los puntos del recorrido.
- Mantiene intactas las fórmulas originales de todas las figuras y escamas.

## 4.1.0-alpha.2

- Impide que una figura nueva herede opciones, ritmo, acento, taper o torsión de la figura anterior.
- Restablece automáticamente los modificadores cuando se cambia de figura.
- Añade el botón `Restablecer modificadores` y una explicación visible dentro del panel Modificar.
- Sustituye la generación por segmentos independientes por una deformación continua de una sola geometría.
- Evita reinicios de fase, nudos gigantes y acumulaciones en uniones de cadenas, anillos y patrones repetidos.
- Convierte el ritmo procedural en una mezcla por ventanas sobre geometrías completas, con transición en los bordes.
- Limpia recetas, instancias y borradores al entrar o salir del mundo.
- Mantiene los paquetes `.krecipe` exportados como la única persistencia intencional.
- Conserva sin cambios el generador original de escamas y todas las figuras base.

## 4.1.0-alpha.1

- Añade curvas independientes de escala y espaciado, easing y torsión acumulada por receta.
- Añade ritmo procedural para alternar una figura de acento a intervalos configurables.
- Añade conformado del path a suelo, techo o superficie cercana con alcance y offset.
- Añade sockets Kitbash basados en el clipboard de WorldEdit, orientados con la trayectoria.
- Añade métricas de material por exposición, cavidad, bordes, curvatura y ruido orgánico.
- Añade QA geométrico opcional para cerrar microhuecos y eliminar fragmentos aislados.
- Añade instancias persistentes que pueden actualizarse o eliminarse desde Procedural Studio.
- Protege los bloques editados manualmente al actualizar o retirar una instancia.
- Captura los estados colocados progresivamente durante el trabajo por lotes para evitar pausas finales.
- Añade exportación e importación de recetas mediante paquetes `.krecipe`.
- Migra el formato de receta a versión 2 manteniendo lectura de recetas versión 1.
- Mantiene intactos `ShapeGenerator`, las escamas originales y el resto de figuras existentes.

## 4.0.0-alpha.3

- Integra las coordenadas del path en una tarjeta compacta específica del Procedural Studio.
- Evita solapamientos con la barra superior, la paleta lateral y el inspector redimensionable.
- Prioriza los nodos recientes y resume los anteriores cuando la trayectoria es larga.

## 4.0.0-alpha.2

- Elimina por completo el shader de desenfoque del Procedural Studio.
- Mantiene el mundo y todos los controles nítidos mientras el panel está abierto.

## 4.0.0-alpha.1

- Añade el modelo versionado `ProceduralRecipe`.
- Añade guardado atómico y catálogo de recetas por jugador.
- Añade protocolo cliente/servidor para construir, guardar, eliminar y sincronizar recetas.
- Añade material sólido o degradado aplicado directamente al plan geométrico.
- Sustituye el acceso de `K` por Procedural Studio, una interfaz flotante, redimensionable y responsive.
- Añade biblioteca completa y buscable de bloques.
- Conserva sin cambios todas las geometrías existentes, incluido el comportamiento especial de escamas.
- Mantiene cálculo asíncrono, colocación por lotes e historial WorldEdit.
