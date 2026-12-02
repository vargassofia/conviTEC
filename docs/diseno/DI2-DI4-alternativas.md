# DI2–DI4 — Alternativas para la estructura jerárquica del catálogo

## Aspecto a resolver

Cada sede necesita mantener un catálogo ordenado por código de producto y responder con rapidez a consultas y cambios de inventario. Debe permitir buscar por código; incorporar o registrar productos; actualizar y eliminar una clave existente; listar en orden ascendente; y localizar el producto antes de reservar, confirmar o liberar unidades. El catálogo y el inventario se cargan desde archivos locales al arrancar. La comunicación de cambios entre sedes se hace mediante mensajes, no leyendo el almacenamiento de otra sede.

El diseño debe respetar las restricciones de no usar colecciones de Java (`RNF-06`), usar una estructura jerárquica de consulta rápida y justificarla (`RNF-07`), implementar por cuenta propia las operaciones algorítmicas requeridas (`RNF-09`), tratar casos especiales (`RNF-11`), persistir en archivos sin base de datos (`RNF-15` a `RNF-17`), mantener código ordenado y validar entradas (`RNF-18`), y permitir que cada integrante explique y justifique su aporte (`RNF-21`). Las operaciones de gestión se identifican aquí como `RF-INV-1` consultar catálogo, `RF-INV-2` incorporar unidades, `RF-INV-3` descontar unidades y `RF-INV-4` sincronizar existencias.

> **Cita del enunciado, punto 2:** “Para un aspecto del proyecto deben proponer como mínimo dos soluciones. Estas soluciones deben ser diferenciables, es decir, no pueden tener la misma estructura, pero con un cambio mínimo. Pueden considerar la salud y la seguridad pública, el costo total de la vida, el carbono neto cero, así como aspectos relacionados con recursos, culturales, sociales y ambientales según sea necesario. Sugerencia: por cada solución presentar un diagrama básico.”
>
> **Cita del enunciado, puntos 3 y 4:** “3. Realizar una comparativa de las propuestas de solución. Utilizar como criterio los requerimientos funcionales y no funcionales, así como cualquier otro criterio que consideren. 4. Selección de la solución seleccionada.”
>
> **Requerimiento 7:** “Para el catálogo de productos local de cada sede debe utilizarse una estructura jerárquica que permita consultas rápidas. Y justificar la elección.”

**Nota sobre los identificadores:** `RNF-06` a `RNF-21` y `RF-INV-1` a `RF-INV-4` son IDs provisionales para esta sección; deben alinearse con el DI1 de la Persona 1 antes de la entrega final.

### Supuestos de análisis

- Cada sede es un proceso Java independiente. Mantiene sus propias estructuras en memoria y sus propios archivos.
- El tamaño esperado es de decenas de productos en demostraciones y, como máximo previsto, cientos; esto es contexto del proyecto, no una medición de rendimiento.
- La comparación de claves usa orden lexicográfico de códigos normalizados en mayúsculas (`String` y `Comparable`).
- Para hablar de un árbol B de orden `m`, se define `m` como el máximo número de hijos por nodo: un nodo no raíz admite como máximo `m-1` claves; un nodo interno no raíz tiene al menos `ceil(m/2)` hijos y `ceil(m/2)-1` claves. La raíz tiene reglas especiales: si no es hoja, al menos dos hijos; una raíz hoja puede contener de cero a `m-1` claves. Se analiza `m=4` en el ejemplo.
- Las complejidades del árbol B suponen un `m` fijo y pequeño y nodos residentes en memoria. No hay implementación B ni mediciones para ConviTEC.

## Alternativa A: árbol AVL

### Estructura y balance

Un AVL es un árbol binario de búsqueda que conserva, en cada nodo, una diferencia de altura entre sus subárboles de no más de uno. La implementación real es `catalogo.AVLTree<K extends Comparable<K>, V>`; `estructuras.ArbolAVL` es un subtipo vacío en español que hereda esa implementación. Las claves de los índices son `String`.

Después de una inserción o eliminación, `rebalancear` recalcula la altura y el factor de balance al regresar por la recursión. Corrige los cuatro casos: rotación simple derecha (LL), simple izquierda (RR), doble izquierda-derecha (LR) y doble derecha-izquierda (RL). Al eliminar un nodo con dos hijos, reemplaza su clave y valor por el sucesor mínimo del subárbol derecho y rebalancea el camino afectado.

El AVL limita la altura a `O(log n)`. Como cota aproximada útil para explicar la altura, `h <= 1.44 log2(n+2)`; la altura del código cuenta nodos, con altura cero para árbol vacío. Por ejemplo, para `n=1000`, la fórmula da aproximadamente `14.36` niveles: es una cota teórica aproximada, no una medición del tiempo de ejecución. La prueba `ArbolAVLTest` comprueba una condición de esta forma para 1000 claves congruenciales.

### Diagrama básico (7 claves ilustrativas)

El siguiente resultado corresponde a insertar, en este orden, `D01, B01, S01, A01, C01, T01, X01`. El árbol queda balanceado; el ejemplo muestra una forma válida, no depende de la forma única para cualquier orden de entrada.

```mermaid
flowchart TD
    D[D01]
    B[B01]
    T[T01]
    A[A01]
    C[C01]
    S[S01]
    X[X01]
    D --> B
    D --> T
    B --> A
    B --> C
    T --> S
    T --> X
```

### Complejidad

Para `n` productos, se supone comparación de códigos de costo constante; si se cuenta el largo del código, cada comparación agrega ese factor.

| Operación | Tiempo | Memoria adicional | Motivo |
|---|---:|---:|---|
| Buscar/contener | `O(log n)` peor caso | `O(1)` | Desciende un único camino de altura AVL. |
| Insertar | `O(log n)` peor caso | `O(log n)` pila | La inserción es recursiva y puede rebalancear cada ancestro del camino. |
| Actualizar | `O(log n)` peor caso | `O(1)` | Primero busca la clave; modifica el valor si existe. |
| Eliminar | `O(log n)` peor caso | `O(log n)` pila | Busca, reemplaza con sucesor si tiene dos hijos y rebalancea hacia la raíz. |
| Recorrer/listar en orden | `O(n)` | `O(log n)` pila de recorrido; `O(n)` para el arreglo de salida | Visita cada nodo una vez; `valoresEnOrden`/`clavesEnOrden` construyen un `Object[]`. |
| Almacenamiento del índice | — | `O(n)` | Un nodo por clave, con clave, valor, altura y enlaces izquierdo/derecho. |
| Comprobar invariantes (`esValido`) | `O(n)` | `O(log n)` pila | Verifica límites de orden, altura guardada y balance de todos los nodos. |

La pila indicada es memoria auxiliar del método, no una colección de `java.util`. Las salidas del catálogo requieren arreglos de resultado además de la memoria persistente de los nodos.

### Cumplimiento, ventajas y riesgos

| Requerimiento | Aplicación en la alternativa A |
|---|---|
| `RNF-06` | La estructura usa nodos propios, referencias, genéricos, `Comparable` y un arreglo auxiliar mínimo; no usa colecciones de `java.util`. |
| `RNF-07` | La búsqueda por clave es `O(log n)` en peor caso por la altura balanceada. El recorrido en orden produce códigos ascendentes. |
| `RNF-09` | Inserción, búsqueda, actualización, eliminación, recorrido y validación están implementados en `AVLTree`, no delegados a una colección o árbol de biblioteca. |
| `RNF-11` | Rechaza clave `null`; insertar clave duplicada devuelve `false` y no reemplaza el valor; actualizar o eliminar inexistentes devuelve `false`; buscar inexistente devuelve `null`; vacío tiene tamaño y altura cero y puede reutilizarse. El visitante `null` se rechaza. |
| `RNF-15` a `RNF-17` | El árbol no escribe archivos por sí mismo. La persistencia guarda el estado como JSON/arreglos en carpeta local, y al iniciar reconstruye los índices insertando las claves. No requiere base de datos. |
| `RNF-18` | Catálogo e inventario validan los objetos/códigos antes de insertar, normalizan los códigos y rechazan duplicados al cargar. El árbol valida que la clave no sea `null`; el dominio debe seguir validando valores y textos. |
| `RNF-21` | Las rotaciones y el invariante AVL se pueden explicar y probar con casos pequeños. Las pruebas actuales cubren inserciones ordenadas/inversas, cuatro rotaciones, claves duplicadas y nulas, eliminación de hoja/nodo/raíz, vacío, orden y 1000 claves. |
| `RF-INV-1` | `CatalogoGlobal` busca el producto por código y lista mediante recorrido ascendente. |
| `RF-INV-2` y `RF-INV-3` | `InventarioLocal` localiza la existencia por código; sus operaciones de reserva, confirmación, liberación, agregado y descuento hacen búsquedas en sus índices AVL. |
| `RF-INV-4` | `CatalogoGlobal` actualiza la copia local del stock conocido por sede tras recibir mensajes; el árbol almacena el índice, no transporta mensajes. |

**Alcance pendiente en la API de catálogo:** el AVL sí implementa `eliminar(clave)`, pero `CatalogoGlobal` no expone un método público para eliminar un producto. Si la eliminación del catálogo es un requisito funcional de la entrega, debe confirmarse y conectarse en la capa de negocio; no se atribuye esa operación a `CatalogoGlobal` en el diseño real.

**Ventajas:** rendimiento de peor caso garantizado para la búsqueda; orden ascendente disponible sin ordenar una copia; estructura acotada y conocida en el curso; implementación y pruebas existentes; el código no depende de una colección externa.

**Desventajas y riesgos:** cada nodo requiere enlaces y metadatos de altura; las inserciones/eliminaciones implican lógica de rotación que debe preservarse; la recursión usa pila `O(log n)`; las salidas tipadas del catálogo convierten los arreglos `Object[]` del árbol. La persistencia y el índice son piezas separadas, por lo que un cambio en el formato de archivo debe conservar la reconstrucción y validación.

## Alternativa B: árbol B (orden 4)

### Estructura y balance

Un árbol B es un árbol de búsqueda multiway: cada nodo contiene varias claves ordenadas y puede tener varios hijos. Todos los nodos hoja están a la misma profundidad. Al insertar en un nodo lleno, se divide y se promueve una clave al padre; la promoción puede continuar hasta la raíz y, si esta se divide, se crea una nueva raíz. Al borrar una clave cuya ocupación baja del mínimo, se redistribuyen claves con un hermano si es posible o se fusionan nodos y se baja una clave del padre; la fusión puede propagarse hacia la raíz.

Para orden `m=4`, cada nodo tiene hasta cuatro hijos y tres claves. Un nodo interno no raíz tiene de dos a cuatro hijos (una a tres claves); la raíz tiene de dos a cuatro hijos si es interna. Las hojas pueden tener de una a tres claves, salvo que la raíz sea hoja, en cuyo caso puede estar vacía. La altura es `O(log_m n)` por el mínimo de ocupación.

### Diagrama básico (mismas 7 claves)

Árbol B de orden 4; las cajas `A01`, `C01 D01` y `T01 X01` son nodos hoja con varias claves:

```mermaid
flowchart TD
    R["B01 | S01"]
    L["A01"]
    M["C01 | D01"]
    H["T01 | X01"]
    R --> L
    R --> M
    R --> H
```

### Complejidad

Para un orden `m` fijo, el número de niveles es `O(log_m n)`. Si se busca dentro de cada nodo recorriendo sus claves linealmente, el costo general es `O(m log_m n)` comparaciones y movimientos por operaciones de actualización. Con `m=3` o `4` fijo, esto es `O(log n)`. Una búsqueda binaria dentro del nodo reduciría comparaciones, pero no se presupone una implementación concreta.

| Operación | Tiempo teórico (orden `m`) | Memoria adicional | Motivo |
|---|---:|---:|---|
| Buscar | `O(m log_m n)` con búsqueda lineal dentro de cada nodo | `O(1)` iterativa o `O(log_m n)` recursiva | Recorre un camino de altura B; cada nodo contiene hasta `m-1` claves. |
| Insertar | `O(m log_m n)` | `O(log_m n)` si se guarda el camino recursivamente; `O(1)` iterativa con padres | Puede dividir nodos y propagar promociones hasta la raíz. |
| Eliminar | `O(m log_m n)` | `O(log_m n)` recursiva o camino iterativo | Busca la clave y repara ocupación mediante redistribución o fusión. |
| Recorrer/listar en orden | `O(n)` | `O(log_m n)` pila de recorrido; `O(n)` para el arreglo de salida | Recorre todos los nodos y visita claves ordenadas. |
| Almacenamiento del índice | — | `O(n)` | Almacena las claves/valores y enlaces de los nodos; la cantidad exacta de nodos depende de la ocupación. |

`m` se considera pequeño y constante; por eso las cotas también se expresan como `O(log n)` para esta comparación. En almacenamiento externo paginado, un árbol B puede reducir lecturas de bloques a `O(log_m n)`, pero eso no se traduce automáticamente en una mejora para el sistema actual, que carga el JSON completo en memoria.

### Cumplimiento, ventajas y riesgos

| Requerimiento | Aplicación en la alternativa B |
|---|---|
| `RNF-06` | Puede implementarse con nodos, arreglos de claves/valores e hijos propios, sin colecciones de `java.util`; aún habría que programarlo. |
| `RNF-07` | La estructura jerárquica y el balance por profundidad uniforme permiten búsqueda `O(log_m n)`; recorrido de nodos en orden lista los códigos. |
| `RNF-09` | Se deben implementar desde cero búsqueda, división, promoción, redistribución, fusión, recorrido y validación. Es una alternativa de análisis; no forma parte del código implementado. |
| `RNF-11` | Debe especificar y probar árbol vacío/raíz hoja, clave inexistente, duplicados, nodos llenos, subocupación, divisiones y fusiones hasta la raíz. No se afirma que estos casos estén cubiertos por el proyecto actual. |
| `RNF-15` a `RNF-17` | También puede serializar los productos como arreglos/JSON y reconstruir el árbol al iniciar. Para aprovechar lecturas de disco por bloques habría que cambiar el formato y la estrategia actuales. |
| `RNF-18` | Puede validar claves y casos inválidos como el AVL, pero el formato de nodos y ocupación aumenta la cantidad de invariantes que mantener. |
| `RNF-21` | Es defendible explicando ocupación, promociones y fusiones; la explicación y la prueba son más extensas porque hay más casos de reparación. |
| `RF-INV-1` | Permite buscar por código y recorrer en orden; el recorrido produce las claves en orden ascendente. |
| `RF-INV-2` y `RF-INV-3` | Reserva, confirmación, liberación, agregado y descuento pueden localizar la clave en el árbol, igual que con AVL. |
| `RF-INV-4` | El árbol puede indexar el stock conocido recibido; la sincronización sigue siendo responsabilidad de RabbitMQ y de la lógica del catálogo. |

**Ventajas:** menos niveles que un AVL por tener varios hijos por nodo; agrupa varias claves en un mismo nodo; buen ajuste para lectura/escritura por bloques en disco y para conjuntos grandes.

**Desventajas y riesgos:** mayor costo de implementación para la escala actual; las inserciones y eliminaciones deben gestionar división, promoción, redistribución y fusión; el árbol B no elimina la necesidad de guardar/reconstruir el estado local; el uso de nodos pequeños en memoria no garantiza más rapidez que el AVL sin mediciones.

## Consideraciones de diseño

| Aspecto del enunciado | Árbol AVL | Árbol B (orden 4) |
|---|---|---|
| Salud y seguridad pública | **No aplica** directamente: el catálogo gestiona productos y existencias, sin contacto con personas ni almacenar datos personales sensibles. La integridad del inventario sí es seguridad de la información: ambas opciones deben rechazar duplicados y estados inválidos. | **No aplica** por el mismo motivo. Su mayor número de invariantes de ocupación exige validación cuidadosa para proteger la consistencia del inventario. |
| Costo total de la vida | El costo principal es implementar y probar rotaciones; en este proyecto ya está hecho. El mantenimiento y la defensa son relativamente acotados, con riesgo de errores concentrado en rebalanceo y límites del árbol. | Requiere más horas de implementación y mantenimiento por divisiones, promociones, redistribuciones y fusiones. La matriz de pruebas y la defensa oral son más extensas; hay más puntos donde errores pueden corromper ocupación o recorrido. No se asignan horas porque no hay mediciones del equipo. |
| Carbono neto cero / ambiente | En memoria y con cientos de claves, CPU y memoria del índice son pequeñas; el efecto ambiental se considera insignificante frente al uso general de la aplicación. | También sería insignificante a la escala prevista. Menos niveles no permite concluir un menor consumo energético sin mediciones comparables. |
| Recursos | Mantiene un nodo por clave con dos enlaces y altura; ocupa `O(n)`. El arranque lee el archivo y reconstruye índices con inserciones `O(n log n)` en el peor caso por índice. | Mantiene arreglos de claves e hijos por nodo; espacio total `O(n)`, con espacios internos parcialmente vacíos por el mínimo de ocupación. Reconstruir por inserciones es `O(n log_m n)` con `m` fijo. El formato JSON actual debe leerse y validarse igualmente. |
| Culturales y sociales | Los códigos se normalizan y el recorrido ascendente ayuda a mostrar resultados rápidos y ordenados a los dependientes. Los nombres, mensajes y precios del dominio se presentan en español y colones. | Puede producir la misma presentación ordenada y satisfacer las necesidades de los dependientes. No aporta una diferencia cultural; requeriría mantener las mismas convenciones de español y colones en las capas de presentación/dominio. |
| Mantenibilidad y legibilidad estudiantil | La estructura es conocida, acotada y ya cuenta con pruebas de rotaciones, duplicados, ausentes, vacíos y 1000 claves; resulta más directa de leer y explicar en una defensa individual. | La idea multiway es clara, pero las invariantes de ocupación y reparación elevan la complejidad de lectura, pruebas y revisión para un equipo estudiantil. |

## Comparativa ponderada

Escala: `1` = ajuste bajo y `5` = ajuste alto. Cada celda explica el puntaje; las notas de peso representan importancia relativa para este proyecto. Los pesos suman `100%`. Se favorecen consulta/uso correctos, cumplimiento obligatorio y facilidad de mantener y defender lo que efectivamente se va a entregar.

| Criterio | Peso | AVL: puntaje y justificación | B: puntaje y justificación |
|---|---:|---|---|
| Consulta rápida (RNF-07) | 20% | **5** — `O(log n)` peor caso y recorrido ordenado ya disponibles. | **4** — `O(log_m n)` niveles, pero el árbol aún no está implementado ni medido en memoria. |
| Sin colecciones nativas (RNF-06) | 8% | **5** — Usa nodos propios, arreglos y `Comparable`. | **5** — Puede implementarse con nodos/arreglos propios, aunque queda trabajo de implementación. |
| Algoritmos propios (RNF-09) | 8% | **5** — Operaciones del índice están implementadas en el proyecto. | **3** — Sería propio si se programa, pero ahora no existe implementación para verificar. |
| Casos especiales (RNF-11) | 8% | **5** — Las pruebas actuales cubren duplicados, ausentes, clave nula, vacío y formas de eliminación. | **2** — Se deben diseñar e implementar pruebas para ocupación mínima/máxima, división, redistribución y fusión. |
| Persistencia en archivos (RNF-15 a RNF-17) | 10% | **4** — La carga/guardado JSON local y reconstrucción existen, aunque el árbol se reconstruye y no persiste su estructura directamente. | **3** — Es posible serializar los datos, pero hay que crear y probar su reconstrucción; no aprovecha por sí solo el JSON actual para E/S por bloques. |
| Complejidad de implementación | 14% | **5** — Código existente con inserción, actualización, búsqueda, eliminación y recorrido. | **2** — Requiere implementar y depurar más mecanismos de balance multiway. |
| Facilidad de pruebas | 10% | **5** — Pruebas existentes cubren las cuatro rotaciones y 1000 inserciones/eliminaciones. | **2** — La batería debe incluir niveles y combinaciones de divisiones/fusiones que aún no existen. |
| Facilidad de defensa oral | 8% | **5** — Altura, factor de balance y cuatro rotaciones son explicables con un ejemplo breve. | **3** — Defendible, pero hay que explicar orden, ocupación, promociones y fusiones con más casos. |
| Ajuste al tamaño esperado | 8% | **5** — Cientos de claves no requieren nodos multi-clave para sostener consultas rápidas. | **3** — Funciona y escala, pero sus ventajas de fan-out no son necesarias para el volumen esperado. |
| Mantenimiento y legibilidad | 6% | **4** — Implementación validada, con una capa `ArbolAVL` que hereda de `AVLTree` y duplicidad de capas que conviene conocer. | **2** — Mayor cantidad de estados y reglas aumenta el costo de revisión y mantenimiento. |

**Cálculo ponderado** (puntaje sobre 5): `Σ(peso × puntaje) / 100`.

- **AVL:** `(20×5 + 8×5 + 8×5 + 8×5 + 10×4 + 14×5 + 10×5 + 8×5 + 8×5 + 6×4) / 100 = 484/100 = 4.84`.
- **B:** `(20×4 + 8×5 + 8×3 + 8×2 + 10×3 + 14×2 + 10×2 + 8×3 + 8×3 + 6×2) / 100 = 298/100 = 2.98`.

La puntuación resume el ajuste para este alcance y madurez del código, no una medición de velocidad entre implementaciones.

### Sensibilidad de la decisión

- **Si el catálogo crece a miles de productos pero sigue en memoria:** ambos árboles mantienen búsqueda logarítmica. El AVL sigue siendo válido; se debería perfilar carga, búsquedas, mutaciones y memoria antes de migrar. El mayor fan-out del B podría reducir niveles, pero no basta para decidir sin una implementación comparable.
- **Si el almacenamiento pasa a ser un índice en disco con lecturas por páginas/bloques:** la ventaja de agrupar claves e hijos del árbol B gana importancia, pues su altura `O(log_m n)` puede reducir accesos a bloques. En ese escenario se debe reconsiderar B y comparar I/O reales; con el JSON completo cargado a memoria, esa ventaja no aplica.

## Selección

Se selecciona la **alternativa A, árbol AVL**. Su matriz da `4.84/5` para el alcance frente a `2.98/5` del árbol B; además, el tamaño esperado es de decenas a cientos, el índice vive en memoria, la persistencia actual reconstruye árboles desde archivos locales y la implementación AVL ya cuenta con pruebas. Esto evita introducir una segunda estructura sin una necesidad medida y facilita la revisión del código y la defensa individual.

La decisión cambiaría si mediciones con miles de productos mostraran una ventaja significativa del árbol B, o si el índice se consultara directamente desde almacenamiento paginado; en ambos casos habría que implementar y probar la alternativa antes de migrar. Un árbol binario de búsqueda sin balancear se descarta porque puede degenerar a altura `n` y operaciones `O(n)`. Un arreglo ordenado con búsqueda binaria ofrece búsquedas `O(log n)`, pero insertar/eliminar elementos exige desplazar `O(n)` posiciones; además, no satisface tan directamente la elección de una estructura jerárquica del requerimiento 7.

## Conexión con el diseño final

`CatalogoGlobal` mantiene un AVL de productos y otro de existencias conocidas por sede.
`InventarioLocal` mantiene un AVL de existencias y otro de reservas locales.
Los índices se construyen desde los archivos propios de cada sede y se actualizan en memoria.
La arquitectura coordina sedes mediante RabbitMQ y no comparte el almacenamiento local: [arquitectura](arquitectura.md).
El detalle de módulos y decisiones relacionadas se encuentra en [DI3 — Diseño de la solución](DI3-diseno-solucion.md).

## Preguntas posibles para la defensa

### 1. ¿Por qué AVL y no un árbol B?

Para cientos de claves en memoria, el AVL ya garantiza búsqueda `O(log n)` en peor caso.
El B aporta más ventajas con nodos por bloques o volúmenes mayores, que no son el escenario actual.
Además, el AVL está implementado, probado y es más sencillo de defender para este alcance.

### 2. ¿Cómo evita el AVL que una secuencia ordenada lo convierta en una lista?

Al modificar el árbol recalcula la altura y el factor de balance de cada ancestro.
Si el factor sale del intervalo `[-1, 1]`, aplica una rotación simple o doble según el caso.
Así la altura se mantiene `O(log n)` aunque las claves lleguen ordenadas.

### 3. ¿Cómo se conserva el orden del catálogo sin ordenar una colección?

El árbol es de búsqueda: las claves menores quedan en el subárbol izquierdo y las mayores en el derecho.
El recorrido inorden visita izquierda, nodo y derecha, por lo que devuelve códigos ascendentes.
La implementación construye arreglos propios `Object[]`, no usa ordenamientos de biblioteca.

### 4. ¿Qué ocurre si se inserta un duplicado o se elimina una clave inexistente?

`insertar` devuelve `false` y conserva el valor ya asociado a la clave.
`eliminar` también devuelve `false` si no encuentra la clave y no decrementa el tamaño.
El catálogo normaliza códigos y valida datos antes de modificar el índice.

### 5. ¿El AVL se guarda en el archivo? ¿Cómo se restaura?

No se serializan sus enlaces ni nodos; el estado del catálogo se persiste como datos JSON locales.
Al iniciar, `Sede` carga los productos y `CatalogoGlobal.cargarEstado` inserta las claves en árboles nuevos.
Cada sede utiliza su carpeta configurada y sincroniza existencias remotas mediante mensajes.

## Datos por verificar o completar antes de entregar

- Alinear los IDs provisionales (`RNF-06` a `RNF-21` y `RF-INV-1` a `RF-INV-4`) con los IDs exactos del DI1 de la Persona 1.
- Revisar el estado descrito en DI3 y otros documentos: algunos archivos actuales aún indican que catálogo, inventario, pedidos y persistencia están pendientes, aunque ya existen en el código.
- Confirmar si el catálogo debe permitir eliminar productos desde su servicio público; el árbol admite borrar claves, pero `CatalogoGlobal` hoy no expone esa operación.
- Confirmar con el equipo/docente el uso de “orden” del árbol B; aquí se define explícitamente como máximo de hijos.
- Confirmar que el tamaño “decenas, a lo sumo cientos” sigue siendo el volumen esperado en el alcance final.
- Verificar que la versión final del código conserva la implementación, pruebas y flujo de carga descritos (`AVLTree`, `CatalogoGlobal`, `InventarioLocal`, `PersistenciaSede` y `Sede.conInventarioReal`).
- Si se quiere incluir afirmaciones cuantitativas de rendimiento, ejecutar y documentar benchmarks comparables; este análisis solo aporta complejidades teóricas y la estimación de altura derivada de la cota.
- Revisar con el equipo si las horas de implementación/mantenimiento deben estimarse y añadirse; no se inventaron cifras.
