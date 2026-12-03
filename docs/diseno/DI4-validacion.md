# DI4 — Validación del diseño

## 1. Método de validación
Cada requerimiento del DI1 se comprobó con uno o más de estos tipos de verificación:

| Tipo | Qué significa | Ejemplo |
|---|---|---|
| **Prueba automatizada** | Una prueba JUnit comprueba el comportamiento, incluidos casos normales y excepcionales. | `ApiNegocioTest.pedidoConStockLocalSeAcepta` |
| **Demostración** | Se realizó la operación en la página web y se observó el resultado. | Registrar un pedido y ver "Pedido aceptado". |
| **Inspección** | Se revisó el código, la configuración o los archivos generados. | `grafo/Grafo.java` usa `int[][] matriz`. |
| **Prueba en red** | Se probó con dos computadoras reales conectadas por red. | Agregar unidades en una sede y verlas en la otra computadora. |

Entorno de validación:

| Elemento | Detalle |
|---|---|
| Sistema operativo | Windows 11 en las dos computadoras |
| Java | JDK 25 (el proyecto compila para Java 21) |
| Mensajería | RabbitMQ 4.4.1, instalado en una de las computadoras |
| Construcción y pruebas | Maven, JUnit 5 |
| Navegadores | Microsoft Edge en computadora y el navegador de un celular *(ajustar si se usaron otros)* |
| Red | Dos computadoras conectadas al mismo punto de acceso (hotspot) |

## 2. Resultados de las pruebas automatizadas
Comando ejecutado en la carpeta del proyecto, con RabbitMQ encendido:

```
mvn test
```

| Fecha | Pruebas ejecutadas | Fallas | Errores | Saltadas | Tiempo |
|---|---|---|---|---|---|
| 02/12/2026 | 324 | 0 | 0 | 0 | 20 s |

Qué comprueba cada grupo de pruebas:

| Área | Clases de prueba | Pruebas | Qué comprueban |
|---|---|---|---|
| Estructuras de datos | `ArbolAVLTest`, `AVLTreeTest` | 12 | Inserción, búsqueda, eliminación, las cuatro rotaciones y el balance del AVL |
| Grafo y rutas | `GrafoTest`, `CargadorGrafoTest`, `DijkstraTest`, `PlanificadorEntregasTest`, `SalidasDiariasTest`, `ServicioRutasTest` | 54 | Matriz de adyacencia, carga del JSON, caminos más cortos, destinos inalcanzables, recorrido de entregas, salidas diarias |
| Ordenamiento y estadísticas | `OrdenamientoTest`, `ServicioEstadisticasTest` | 23 | MergeSort estable, producto estrella, ranking, peores pedidos, historial |
| Modelo | `ProductoTest`, `ExistenciaTest`, `VentaTest` | 30 | Validaciones de productos, existencias y ventas |
| Inventario y catálogo | `InventarioLocalTest`, `CatalogoGlobalTest`, `ServicioInventarioTest` | 19 | Reservas, confirmaciones, liberaciones, catálogo global, concurrencia |
| Pedidos | `ServicioPedidosTest` | 11 | Reservas locales y remotas, rechazos, recuperación de pedidos a medias |
| Entregas y ventas | `ServicioEntregasTest`, `RepositorioVentasArchivoTest`, `RepositorioVentasMemoriaTest` | 12 | Registro de ventas al entregar, sin duplicados |
| Mensajería | `MensajeTest`, `ProcesadorMensajesTest`, `RespuestasPendientesTest`, `MensajeriaRabbitIntegracionTest`, `IntegracionSedesRabbitTest` | 35 | Mensajes, tiempos de espera y cuatro sedes comunicándose por un RabbitMQ real |
| Persistencia | `PersistenciaSedeTest`, `AlmacenArchivosTest` | 11 | Guardado atómico, recuperación, archivos dañados, carpetas aisladas por sede |
| Arranque y configuración | `SedeArranqueTest`, `ArgumentosSedeTest`, `ConfigSedeTest`, `ConsolaSedeTest`, `ComandoConsolaTest`, `InventarioDemoTest` | 51 | Arranque de las cuatro sedes, restauración, configuración y consola |
| Interfaz web y API | `ServidorWebTest`, `ApiNegocioTest`, `ApiMapaEntregasTest`, `ApiAccesoTest`, `CargadorUbicacionesTest` | 52 | Endpoints REST, validaciones, entregas, inicio de sesión y protección de la API |
| Acceso | `ServicioAccesoTest` | 14 | Cuentas, contraseñas cifradas, código de acceso, sesiones y bloqueo por intentos |
| **Total** | **39 clases** | **324** | |

## 3. Validación de requerimientos funcionales

| ID | Requerimiento (resumen) | Verificación | Evidencia | Resultado |
|---|---|---|---|---|
| RF-01 | Catálogo global con disponibilidad por sede | Prueba automatizada, demostración, prueba en red | `ApiNegocioTest.catalogoGlobalCombinaEstaSedeConLoConocidoDeLasOtras`, `CatalogoGlobalTest.catalogoOrdenadoIncluyeProductosSinExistenciaLocalYDisponibilidad`. Página: *Inventario → Catálogo global*. | ✅ Cumple |
| RF-02 | Inventario local con precio y cantidad | Prueba automatizada, demostración | `ApiNegocioTest.inventarioMuestraTodoElCatalogoAunqueNoHayaUnidades`, `InventarioLocalTest.consultaYListadoLocalOrdenadoConPrecio`. Página: *Inventario*. | ✅ Cumple |
| RF-03 | Agregar unidades al inventario local | Prueba automatizada, demostración | `ApiNegocioTest.agregarUnidadesActualizaElInventarioYAvisaALasOtrasSedes`, `ApiNegocioTest.agregarUnidadesRechazaDatosInvalidos`, `InventarioLocalTest.agregarAProductoNuevoDelCatalogoYExistente`. | ✅ Cumple |
| RF-04 | Descontar existencias al confirmar un pedido | Prueba automatizada | `InventarioLocalTest.confirmarDescuentaUnaVezYDevuelveStockNuevo`, `ServicioPedidosTest.confirmaUnPedidoSurtidoSoloLocalmente`, `ApiNegocioTest.pedidoConStockLocalSeAcepta`. | ✅ Cumple |
| RF-05 | Avisar el nuevo stock a las demás sedes | Prueba automatizada, prueba en red | `IntegracionSedesRabbitTest.pedidoExitosoReservaEnDosSedesYPropagaElStockActualizado`, `MensajeriaRabbitIntegracionTest.reservaConStockYConfirmarActualizaElCatalogoDeLaOtraSede`, `ServicioInventarioTest.consultaYModificacionesPublicanElStockNuevo`. En red: unidades agregadas en una computadora se vieron en la otra. | ✅ Cumple |
| RF-06 | Registrar pedido con productos, cantidades y punto de entrega | Prueba automatizada, demostración | `ApiNegocioTest.pedidoConStockLocalSeAcepta`, `ServicioPedidosTest.validaLineasAgrupaDuplicadosYGeneraIdsConsecutivos`. Página: *Nuevo pedido* (3 pasos). | ✅ Cumple |
| RF-07 | Validar disponibilidad en la sede local y en otras, reservando | Prueba automatizada, prueba en red | `ApiNegocioTest.pedidoConProductosDeOtraSede`, `IntegracionSedesRabbitTest.pedidoExitosoReservaEnDosSedesYPropagaElStockActualizado`, `ServicioPedidosTest.confirmaLocalPrimeroPublicaStockYLuegoConfirmaSedeRemota`. | ✅ Cumple |
| RF-08 | Validar que exista ruta al destino | Prueba automatizada, demostración | `ApiNegocioTest.liberiaNoPuedeEntregarFueraDeSuZona`, `IntegracionSedesRabbitTest.rechazoPorDestinoInexistenteLiberaLaReservaYLaRutaALIBCartagoDependeDelGrafoReal`, `ServicioPedidosTest.rechazoDeRutaRevierteReservasYUnaExcepcionDeDestinoCancelaConMotivoClaro`. | ✅ Cumple |
| RF-09 | Cancelar el pedido completo y liberar todas las reservas | Prueba automatizada | `IntegracionSedesRabbitTest.rechazoPorStockLiberaReservasLocalesYRemotasYQuedaEnHistorial`, `ServicioPedidosTest.rechazoRemotoLiberaLaReservaRemotaYLaLocalSinConfirmar`, `IntegracionSedesRabbitTest.sedeApagadaProvocaTimeoutYAlReabrirNoQuedaReserva`. | ✅ Cumple |
| RF-10 | Mostrar aceptación o rechazo con el motivo | Prueba automatizada, demostración | `ApiNegocioTest.pedidoSinStockSeRechazaConMotivoYQuedaEnElHistorial`. Página: pantalla de resultado de *Nuevo pedido*. | ✅ Cumple |
| RF-11 | Guardar las sedes que aportaron productos | Prueba automatizada, demostración | `ApiNegocioTest.pedidoConProductosDeOtraSede` (el detalle indica la sede que surte). Página: *Pedidos → detalle → Sedes que participan*. | ✅ Cumple |
| RF-12 | Historial de todos los pedidos | Prueba automatizada, demostración | `ApiNegocioTest.historialDelMasRecienteAlMasAntiguoYFiltros`. Página: *Pedidos → Historial*, con filtro por estado. | ✅ Cumple |
| RF-13 | Pedidos pendientes con productos, cantidades y destinos | Prueba automatizada, demostración | `ApiNegocioTest.pedidoConStockLocalSeAcepta` (consulta de pendientes), `ApiMapaEntregasTest.sinPedidosLaSalidaNoTieneParadas`. Página: *Pedidos → Por entregar* y *Entregas*. | ✅ Cumple |
| RF-14 | Cargar la red desde un archivo JSON | Prueba automatizada | `CargadorGrafoTest.cargaElArchivoRealDeRutas`, `CargadorGrafoTest.jsonMalFormado`, `CargadorGrafoTest.idRepetido`, `CargadorGrafoTest.rutaSinTiempo`. | ✅ Cumple |
| RF-15 | Siguiente punto de entrega con Dijkstra (destino más cercano) | Prueba automatizada, demostración | `DijkstraTest` (14 pruebas), `PlanificadorEntregasTest.alajuelaCuatroDestinos`, `PlanificadorEntregasTest.limonSiquirresYLuegoTurrialbaPorGuapiles`. Página: *Entregas → Calcular siguiente punto de entrega*. | ✅ Cumple |
| RF-16 | Actualizar la ubicación y recalcular después de cada entrega | Prueba automatizada | `PlanificadorEntregasTest.pasoAPasoIgualAlCompleto`, `ApiMapaEntregasTest.cadaParadaEntregaYRegistraLasVentas`. | ✅ Cumple |
| RF-17 | Entregar juntos los pedidos del mismo destino | Prueba automatizada | `PlanificadorEntregasTest.sanJoseAgrupaPedidosDelMismoDestino`. | ✅ Cumple |
| RF-18 | Calcular y mostrar el tiempo total del recorrido | Prueba automatizada, demostración | `IntegracionSedesRabbitTest.recorridoPasoAPasoRegistraVentasConTiempoAcumuladoYEntregaPedidos`, `PlanificadorEntregasTest.recorridoParcialMuestraLoHechoHastaElMomento`. Página: *Entregas* (tiempo acumulado y vista previa del recorrido completo). | ✅ Cumple |
| RF-19 | Dos salidas diarias (11:00 a. m. y 3:00 p. m.) | Prueba automatizada | `SalidasDiariasTest` (4 pruebas), `ServidorWebTest.proximaSalidaSegunLaHora`. | ✅ Cumple |
| RF-20 | Mostrar la ruta de entrega en un mapa | Prueba automatizada, demostración | `ApiMapaEntregasTest.grafoTraeTodasLasUbicacionesConCoordenadasYLasRutas`, `CargadorUbicacionesTest.cadaUbicacionDelGrafoTieneCoordenadas`. Página: mapa de *Entregas*. | ✅ Cumple |
| RF-21 | Registrar la venta al entregar (productos, cantidades, precios, monto, fecha y sede) | Prueba automatizada | `ServicioEntregasTest.registrarRecorridoCompletoCreaLasVentas`, `ServicioEntregasTest.pedidoYaVendidoNoSeDuplica`, `VentaTest.subtotalesYMontoTotal`, `ApiMapaEntregasTest.cadaParadaEntregaYRegistraLasVentas`. | ✅ Cumple |
| RF-22 | Consultar el historial de ventas | Prueba automatizada, demostración | `ServicioEstadisticasTest.historialDeLaMasRecienteALaMasAntigua`, `ServicioEstadisticasTest.historialPorRangoDeFechas`. Página: *Estadísticas*. | ✅ Cumple |
| RF-23 | Producto estrella por ingresos | Prueba automatizada, demostración | `ServicioEstadisticasTest.productoEstrellaGanaPorMontoNoPorUnidades`, `ServicioEstadisticasTest.empateEnMontoGanaElDeMasUnidades`. Página: *Inicio* y *Estadísticas*. | ✅ Cumple |
| RF-24 | Pedidos con menor rendimiento (₡ ÷ minutos) | Prueba automatizada, demostración | `ServicioEstadisticasTest.peoresPedidos`, `VentaTest.rendimientoEsMontoEntreTiempo`, `VentaTest.tiempoCeroSeTrataComoUnMinuto`. Página: *Estadísticas*. | ✅ Cumple |
| RF-25 | Inicio de sesión para entrar a una sede | Prueba automatizada, demostración | `ApiAccesoTest.sinSesionLaApiNoResponde`, `ApiAccesoTest.primeraCuentaConCodigoEntrarYSalir`. | ✅ Cumple |
| RF-26 | Administrar cuentas solo de la propia sede | Prueba automatizada, demostración | `ApiAccesoTest.seccionCuentas`, `ServicioAccesoTest.crearCuentaPideLaContrasenaDeQuienLaCrea`, `ServicioAccesoTest.desactivarCierraSusSesionesYNoSePuedeDesactivarLaPropia`, `ServicioAccesoTest.cambiarContrasena`. Página: *Cuentas*. | ✅ Cumple |

## 4. Validación de requerimientos no funcionales técnicos

| ID | Requerimiento (resumen) | Verificación | Evidencia | Resultado |
|---|---|---|---|---|
| RNF-01 | Java y programación orientada a objetos | Inspección | `pom.xml` (Java 21). Clases organizadas por responsabilidad y contratos en el paquete `servicios` (`IInventarioLocal`, `IMensajeria`, `IGestorPedidos`…). | ✅ Cumple |
| RNF-02 | Interfaz web y separación en capas | Inspección, prueba automatizada | Paquetes separados: `web` (interfaz y API), `pedidos`/`catalogo`/`rutas`/`entregas` (lógica), `estructuras`/`grafo` (estructuras de datos), `persistencia` (archivos). `ServidorWebTest` (14 pruebas). | ✅ Cumple |
| RNF-03 | Estructuras propias, sin colecciones de Java | Inspección | En `src/main` no se importan colecciones (`List`, `Map`, `Set`, etc.). Solo se usan arreglos nativos y utilidades de `java.util` que no almacenan elementos (por ejemplo `Base64`, `Locale` y `TimeoutException`). | ✅ Cumple |
| RNF-04 | Catálogo con estructura jerárquica de consulta rápida | Inspección, prueba automatizada | Árbol AVL propio (`catalogo/AVLTree`, `estructuras/ArbolAVL`). `ArbolAVLTest.insercionesAscendentesDescendentesYLasCuatroRotaciones`, `ArbolAVLTest.milClavesCongruencialesMantienenBalanceEnCadaOperacion`. | ✅ Cumple |
| RNF-05 | Grafo no dirigido, ponderado, con matriz de adyacencia | Inspección, prueba automatizada | `grafo/Grafo.java`: `private int[][] matriz`. `GrafoTest.aristaEsBidireccional`, `GrafoTest.diagonalEsCeroYSinRutaEsSinConexion`. | ✅ Cumple |
| RNF-06 | Búsqueda, recorrido y ordenamiento propios, sin `sort()` | Inspección, prueba automatizada | MergeSort propio en `estadisticas/Ordenamiento.java`. `OrdenamientoTest.esEstable`, `OrdenamientoTest.noModificaElOriginal`. No hay llamadas a `sort()` en el código del equipo (Java ni JavaScript). | ✅ Cumple |
| RNF-07 | Dijkstra propio, recalculado tras cada entrega | Inspección, prueba automatizada | `grafo/Dijkstra.java`, que recorre arreglos propios (`dist`, `previo` y `visitado`). `DijkstraTest.calcularDesdeSanJoseCoincideConCaminoMasCorto`, `PlanificadorEntregasTest.pasoAPasoIgualAlCompleto`. | ✅ Cumple |
| RNF-08 | Casos especiales: vacíos, inexistentes, duplicados, inalcanzables | Prueba automatizada | `GrafoTest.grafoNuevoEstaVacio`, `DijkstraTest.destinosInalcanzablesNoLanzanExcepcion`, `ArbolAVLTest.rechazaDuplicadosSinReemplazarYActualiza`, `OrdenamientoTest.vacioYUnElemento`, `PlanificadorEntregasTest.pendientesVaciosONulos`, `PlanificadorEntregasTest.destinoInexistenteVaANoAlcanzables`. | ✅ Cumple |
| RNF-09 | Cuatro sedes independientes, en al menos dos computadoras | Prueba automatizada, prueba en red | `SedeArranqueTest.lasCuatroSedesArrancanYCierran`. En red: las sedes se repartieron entre dos computadoras (ver sección 6). | ✅ Cumple |
| RNF-10 | Comunicación solo por mensajes (RabbitMQ) | Prueba automatizada, prueba en red | `IntegracionSedesRabbitTest` (8 pruebas con RabbitMQ real), `MensajeriaRabbitIntegracionTest` (6 pruebas). | ✅ Cumple |
| RNF-11 | Sin acceso directo a datos de otra sede | Inspección, prueba automatizada | Cada sede usa solo su carpeta `datos/COD/`, y el stock de las otras se conoce únicamente por mensajes. `IntegracionSedesRabbitTest.cadaSedePersisteSoloEnSuCarpetaYNoComparteExistencias`, `PersistenciaSedeTest.carpetasDeSedeQuedanAisladas`. | ✅ Cumple |
| RNF-12 | Información en archivos locales de cada sede | Inspección, prueba automatizada | Archivos JSON en `datos/COD/` (`catalogo.json`, `inventario.json`, `pedidos.json`, `ventas.json`, `acceso/cuentas.json`). `PersistenciaSedeTest.guardaYCargaCatalogoInventarioYReservasTrasCrearOtraInstancia`. | ✅ Cumple |
| RNF-13 | Recuperar la información al iniciar, con consistencia | Prueba automatizada | `SedeArranqueTest.fabricaRealRestauraElStockYLasReservasTrasCerrarYSedeNueva`, `IntegracionSedesRabbitTest.cerrarYReabrirRestauraEstadoVentasYContinuaIds`, `ServicioPedidosTest.recuperacionCancelaPedidoEnProcesoYLiberaReservaLocal`. | ✅ Cumple |
| RNF-14 | Sin gestores de bases de datos | Inspección | Las dependencias en `pom.xml` son solo `amqp-client` (RabbitMQ), `gson` (JSON), `slf4j` (mensajes del sistema) y `junit` (pruebas). Ninguna base de datos. | ✅ Cumple |
| RNF-15 | Manejo de entradas inválidas y errores | Prueba automatizada | `ApiNegocioTest.erroresDelFormularioNoCreanPedidos`, `ServidorWebTest.puertoOcupadoDaUnMensajeClaro`, `ProcesadorMensajesTest.mensajesMalosSeIgnoranSinExcepcion`, `IntegracionSedesRabbitTest.sedeApagadaProvocaTimeoutYAlReabrirNoQuedaReserva`, `AlmacenArchivosTest.contenidoVacioTruncadoYTipoIncorrectoSeAislanComoDanados`. | ✅ Cumple |
| RNF-16 | Pruebas de estructuras, algoritmos, comunicación y persistencia | Prueba automatizada | 324 pruebas, 0 fallas (sección 2), con casos normales y excepcionales en cada área. | ✅ Cumple |
| RNF-17 | Cada sede accede solo a sus registros, salvo el catálogo global | Inspección, prueba automatizada | Cada servidor web usa solo los servicios de su sede. `ApiAccesoTest.sinSesionLaApiNoResponde` (la sesión de una sede no sirve en otra). | ✅ Cumple |
| RNF-18 | `README.md` con instrucciones y diagrama UML de clases | Inspección | `README.md` con los requisitos, la compilación, la ejecución de una sede y el despliegue en dos computadoras. Diagrama UML de clases en `docs/diseno/UML-clases.md`, enlazado desde el README. | ✅ Cumple |

## 5. Validación de salud, seguridad, costo, carbono, recursos, sociales, culturales y ambientales

| ID | Aspecto | Verificación | Evidencia | Resultado |
|---|---|---|---|---|
| — | Salud pública | — | No aplica directamente: el sistema gestiona inventario y entregas de productos de conveniencia y no interviene en decisiones que afecten la salud de las personas (ver DI1). | No aplica |
| RNF-19 | Seguridad (acceso a la información) | Prueba automatizada, demostración | `ServicioAccesoTest.primeraCuentaConCodigoYQuedaGuardada` (el archivo de cuentas no contiene la contraseña), `ServicioAccesoTest.contrasenaIncorrectaYEsperaTrasVariosIntentos`, `ServicioAccesoTest.laSesionSeCierraTrasTreintaMinutosSinUso`, `ApiAccesoTest.sinSesionLaApiNoResponde`, `ApiAccesoTest.losPostSinElEncabezadoDeLaPaginaSeRechazan`. | ✅ Cumple |
| RNF-20 | Seguridad (consistencia de las operaciones) | Prueba automatizada | `ServicioPedidosTest.dosPedidosSimultaneosCompitiendoPorLaUltimaUnidadDejanUnaSolaReservaConfirmada`, `IntegracionSedesRabbitTest.unaDeDosSolicitudesConcurrentesGanaLaUltimaUnidadSinDejarReservas`, `InventarioLocalTest.concurrenciaNoPermiteReservarMasStockDelDisponible`. | ✅ Cumple |
| RNF-21 | Costo total de la vida | Inspección, prueba en red | Todas las herramientas son gratuitas o de código abierto: Java, Maven, RabbitMQ, Gson, Leaflet y mapas de OpenStreetMap. El sistema funcionó en dos computadoras de uso común, sin servidores ni licencias pagadas. | ✅ Cumple |
| RNF-22 | Carbono neto cero | Prueba automatizada, demostración | `PlanificadorEntregasTest.alajuelaCuatroDestinos` (elige el destino más cercano en cada paso), `PlanificadorEntregasTest.sanJoseAgrupaPedidosDelMismoDestino`, `SalidasDiariasTest` (entregas concentradas en dos salidas). La reducción de emisiones no se midió en kilómetros reales. | ✅ Cumple |
| RNF-23 | Recursos | Prueba en red, inspección | Las cuatro sedes funcionaron en dos computadoras comunes conectadas por un hotspot. Los datos de cada sede son archivos JSON pequeños, y las 324 pruebas corren en unos 20 segundos. | ✅ Cumple |
| RNF-24 | Sociales | Demostración | Interfaz con lenguaje sencillo, mensajes de error que explican qué hacer, confirmaciones antes de acciones importantes y tablas que se adaptan al celular (probado en un celular real). No se hicieron pruebas formales con usuarios finales. | ✅ Cumple |
| RNF-25 | Culturales | Demostración, prueba automatizada | Interfaz en español, montos en colones (₡) y fechas con formato de Costa Rica, nombres reales de los lugares. `ServidorWebTest.apiSedeConservaLasTildes`, `ApiMapaEntregasTest.rutaIgnoraTildesYMayusculas`. | ✅ Cumple |
| RNF-26 | Ambientales | Demostración | Pedidos, ventas e inventario se registran solo en formato digital, sin impresiones. El impacto del transporte se valida en RNF-22. | ✅ Cumple |

## 6. Prueba en dos computadoras
Para validar que las sedes funcionan como instancias independientes y que se comunican únicamente por mensajes (RNF-09, RNF-10 y RNF-11), se ejecutó el sistema en dos computadoras conectadas a la misma red mediante un punto de acceso (hotspot). El intermediario RabbitMQ se instaló en la computadora 1. La computadora 2 se conectó a él usando la dirección IP de la computadora 1 y un usuario creado para ese fin (`convitec`), ya que el usuario predeterminado `guest` solo permite conexiones desde la misma máquina. Para permitir la conexión se abrió el puerto 5672 en el firewall de la computadora 1.

| Computadora | Rol | Sedes que ejecutó | Conexión a RabbitMQ |
|---|---|---|---|
| 1 | Aloja RabbitMQ | San José y Liberia | Local (`localhost`) |
| 2 | Cliente | Alajuela y Limón | Por red, a la IP de la computadora 1, con el usuario `convitec` |

**Procedimiento y resultados observados:**

| Paso | Qué se hizo | Resultado observado |
|---|---|---|
| 1 | Se iniciaron las sedes de la computadora 2 indicando, en su archivo de configuración, la IP de la computadora 1. | La consola de cada sede mostró que se conectó a RabbitMQ en la IP de la computadora 1 con el usuario `convitec`, y la interfaz web quedó disponible. |
| 2 | Se abrieron las dos sedes en cada computadora (cuatro sedes en total). | Las cuatro sedes funcionaron al mismo tiempo, cada una con su propio programa, sus propios archivos y su propia página web. |
| 3 | En una sede de una computadora se cambió la cantidad de un producto desde *Inventario → Agregar unidades*. | En la otra computadora, el *Catálogo global* mostró la nueva cantidad de esa sede sin necesidad de reiniciar nada, lo que confirma que el cambio viajó como mensaje a través de RabbitMQ. |

**Conclusión de la prueba:** las sedes se ejecutaron en computadoras distintas y se mantuvieron sincronizadas sin acceder a los archivos de las otras: la única forma en que una computadora conoció el cambio de inventario de la otra fue por medio de los mensajes de RabbitMQ. Con esto se validan los requerimientos RNF-09, RNF-10 y RNF-11, y la sincronización del inventario entre sedes (RF-05) en un entorno de red real. Los flujos de reserva, confirmación y rechazo de pedidos entre sedes se validaron además con las pruebas automatizadas de `IntegracionSedesRabbitTest`, que usan un RabbitMQ real.

## 7. Limitaciones y mejoras futuras
Aunque el sistema cumple los requerimientos planteados, se identificaron algunas mejoras para una siguiente versión. La primera es una **guía de primer uso**: un recorrido que aparezca la primera vez que una persona entra a la página y le explique, paso a paso, para qué sirve cada sección. Esto facilitaría el uso del sistema al personal con poca experiencia en tecnología (RNF-24). La segunda es agregar **roles de usuario, con una sección exclusiva para administradores**. Actualmente cualquier persona con una cuenta activa puede crear, desactivar o cambiar la contraseña de otras cuentas de su sede; con un rol de administrador, solo las personas autorizadas podrían gestionar las cuentas, lo que reforzaría la seguridad del acceso (RNF-19). Por último, **las sesiones se pierden al reiniciar una sede**, porque se guardan solo en la memoria del programa: si la sede se cierra y se vuelve a abrir, todas las personas deben iniciar sesión de nuevo. Una mejora sería conservar las sesiones activas en los archivos locales de la sede, para que el reinicio no interrumpa el trabajo del personal.

## 8. Conclusión
Se validaron los 52 requerimientos definidos en el DI1: 26 funcionales y 26 no funcionales. **Los 52 se cumplen.** El aspecto de salud pública se analizó y se justificó como no aplicable al alcance del sistema.

| Grupo | Cumple | Cumple parcialmente | No cumple | No aplica |
|---|---|---|---|---|
| Requerimientos funcionales (RF-01 a RF-26) | 26 | 0 | 0 | — |
| No funcionales técnicos (RNF-01 a RNF-18) | 18 | 0 | 0 | — |
| Salud, seguridad, costo, carbono, recursos, sociales, culturales y ambientales (RNF-19 a RNF-26) | 8 | 0 | 0 | 1 (salud pública) |
| **Total** | **52** | **0** | **0** | **1** |

La validación se apoyó en evidencia verificable: 324 pruebas automatizadas que se ejecutaron sin fallas, incluidas pruebas de comunicación con un RabbitMQ real; la revisión del código y de los archivos que genera cada sede; la demostración de cada función en la interfaz web; y una prueba con dos computadoras conectadas por red, en la que un cambio de inventario hecho en una se reflejó en la otra únicamente por medio de mensajes.

Con base en estos resultados, el diseño final cumple el objetivo del proyecto: cuatro sedes independientes que administran su propio inventario y sus pedidos, comparten la disponibilidad de productos mediante mensajes, planifican las entregas con el algoritmo de Dijkstra sobre un grafo representado con una matriz de adyacencia, y registran sus ventas y estadísticas de forma persistente. Además, el diseño atiende los aspectos de seguridad, costo, consumo de recursos, impacto ambiental del transporte y facilidad de uso planteados en el DI1. Las limitaciones identificadas (sección 7) no impiden el cumplimiento de los requerimientos y quedan como mejoras para una siguiente versión del sistema.
