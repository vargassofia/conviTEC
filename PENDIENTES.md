# Pendientes de ConviTEC

Estado del proyecto y lo que falta, por persona. Las notas técnicas detalladas están en `notas.md` y el despliegue en `README.md`.

Para encontrar en el código todos los puntos donde se conecta el trabajo de cada una:

```bash
grep -rn "TODO PERSONA" src
```

- Solo los de una persona: `grep -rn "TODO PERSONA 1" src` o `grep -rn "TODO PERSONA 2" src`.
- En Windows (PowerShell): `Get-ChildItem -Recurse src -Filter *.java | Select-String "TODO PERSONA"`.
- O en VS Code / IntelliJ: buscar `TODO PERSONA` en todo el proyecto.

## Estado general

| Área | Paquete | Responsable | Estado |
|---|---|---|---|
| Grafo con matriz de adyacencia + carga de `rutas.json` | `grafo` | Persona 3 | ✅ Terminado |
| Dijkstra (camino más corto, alcanzabilidad) | `grafo` | Persona 3 | ✅ Terminado |
| Planificador de entregas (paso a paso y completo), salidas 11:00/15:00 | `rutas` | Persona 3 | ✅ Terminado |
| Venta y DetalleVenta | `modelo` | Persona 3 | ✅ Terminado |
| Registro de entregas como ventas | `entregas` | Persona 3 | ✅ `ServicioEntregas` implementado y probado; falta conectarlo al gestor real en `Sede` |
| Estadísticas (historial, producto estrella, peores pedidos) + MergeSort propio | `estadisticas` | Persona 3 | ✅ Terminado |
| Mensajería RabbitMQ (reservar, confirmar, liberar, actualización de stock) | `mensajeria` | Persona 3 | ✅ Terminado |
| Configuración por sede (`.properties`, `CONVITEC_RABBIT_CLAVE`) | `config` | Persona 3 | ✅ Terminado |
| Arranque de la sede, consola de prueba, jar ejecutable | `app` | Persona 3 | ✅ Terminado |
| Contratos entre módulos | `servicios` | Persona 3 | ✅ Terminado |
| Inventario local, catálogo global y fachada | `catalogo` | Persona 2 | ✅ Integrado en el arranque normal y en `stock`, `agregar` y `catalogo`; `conDemostracion` se conserva como ruta legada |
| Producto, Existencia y modelos de pedido | `modelo` | Persona 2 | ✅ Implementado y probado |
| Servicio de pedidos (reservas, rutas, historial y pendientes enlazados) | `pedidos` | Persona 2 | ✅ Disponible y restaurado en `Sede`; falta conectarlo a entregas y a la API/UI |
| Árbol AVL propio | `catalogo`, `estructuras` | Persona 2 | ✅ Implementado y probado |
| MinHeap genérico y soporte de Dijkstra | `grafo` | Persona 2 | ✅ Implementado y probado |
| Persistencia en archivos para inventario, pedidos y ventas | `persistencia`, `entregas` | Persona 2 | ✅ Catálogo, stock local/reservas, pedidos/consecutivo y ventas con JSON atómico por sede |
| API REST e interfaz web | `web`, `app` | Persona 1 | 🟡 Servidor, mapa y rutas implementados; faltan funciones de negocio conectadas a servicios reales |
| Integración de módulos y pruebas de extremo a extremo | — | Grupo | ⏳ Pendiente |
| Prueba real en 2 computadoras, documento de diseño, UML | — | Grupo | ⏳ Pendiente |

Pruebas actuales: **270** (`mvn clean test`, última ejecución: 0 fallos, 0 errores y 0 omitidas). Las pruebas de integración de RabbitMQ se omiten si el broker no está corriendo.

---

## Persona 2 — inventario, catálogo, pedidos y persistencia

### ✅ Implementado

| Componente | Estado y uso |
|---|---|
| `catalogo.InventarioLocal` / `catalogo.CatalogoGlobal` | Implementan `IInventarioLocal` y `ICatalogoGlobal`; sus métodos de estado son sincronizados. Confirmar/liberar reservas son idempotentes. |
| `catalogo.ServicioInventario` | Fachada para consultas, agregados y descuentos; publica los cambios locales y reporta errores de publicación con `ServicioInventarioException`. |
| `modelo.Producto`, `Existencia`, `Pedido`, `DetallePedido`, `EstadoPedido` | Implementados con validaciones, copias defensivas y estados de pedido. |
| `pedidos.ServicioPedidos` | Implementa `IGestorPedidos`; coordina reservas local/remotas, ruta, confirmación/liberación, historial y pendientes. La fábrica real de `Sede` restaura/persiste el historial y el contador. |
| `catalogo.AVLTree` / `estructuras.ArbolAVL` | Árbol AVL implementado; las existencias y el catálogo usan árboles AVL. |
| `grafo.MinHeap<T>` | Heap mínimo genérico con comparador propio, usado para el algoritmo de Dijkstra. |
| Pruebas | `InventarioLocalTest`, `CatalogoGlobalTest`, `ServicioInventarioTest`, `ServicioPedidosTest`, `MinHeapTest` y `DijkstraTest`; dobles manuales para mensajería y rutas. |

### ✅ Persistencia local implementada; integración todavía parcial

- `PersistenciaSede` usa solo `config.getCarpetaDatos()`; `catalogo.json`, `inventario.json` (incluye reservas), `pedidos.json` (incluye consecutivo), `ventas.json` y `liberaciones-pendientes.json` se escriben como JSON con temporal y reemplazo atómico. Las cargas validan versión y registros; archivos dañados se apartan con fecha/hora y el arranque continúa con estado vacío para ese archivo. Los temporales sobrantes se eliminan.
- `Sede.conInventarioReal` restaura los datos antes de conectar mensajería, publica el stock recuperado al iniciar, guarda mutaciones y estado final. Los productos/stock iniciales solo son fallback si faltan sus archivos, no si existían datos.
- El repositorio de ventas de la sede real es `RepositorioVentasArchivo`; `RepositorioVentasMemoria` se mantiene para demos/pruebas.
- `ServicioPedidos` guarda el pedido como `EN_PROCESO` y registra una intención durable antes de solicitar cada reserva remota. Al reiniciar cancela los pedidos incompletos y libera las reservas locales. En una cancelación, reenvía `LIBERAR_RESERVA` con identificador estable y conserva el registro hasta `RESPUESTA_LIBERACION` exitosa; RabbitMQ reintenta al iniciar y cada cinco segundos durante la ejecución. La liberación remota es idempotente.
- Falta conectar `ServicioEntregas` al gestor real. `Main` todavía pasa `PendientesDemo` al servidor web; no modificar la web/API dentro del alcance de Persona 2.
- La consola ya consulta y modifica el inventario real. Falta integrar los pedidos reales con la web: `Main` todavía entrega `PendientesDemo` a `ServidorWeb`, y las pantallas/endpoints no consumen el inventario real.
- Mantener restricciones del proyecto: arreglos y estructuras propias, sin colecciones ni ordenamientos de librería.

---

## Persona 1 — API REST e interfaz web

### ✅ Implementado parcialmente

Existe el servidor HTTP (`web.ServidorWeb`), páginas estáticas e interfaz de mapa, endpoints de sede, grafo, rutas y recorrido de entregas. `app.Main` inicia y detiene el servidor, pero todavía le pasa `PendientesDemo`; el inventario real se expone por `Sede` para la consola, no para la API/UI.

### ⏳ Pendiente

- Conectar endpoints y pantallas para catálogo e inventario local, registrar pedidos, consultar historial/estado y reportar aceptación o rechazo, usando el servicio real de inventario ya disponible y el servicio de pedidos cuando Persona 2 lo conecte a `Sede`.
- Reemplazar la fuente demo de pedidos pendientes en `Main`/`ServidorWeb` por la fuente real provista para el gestor de pedidos.
- Mantener y ampliar las pruebas HTTP en `src/test/java/.../web`; probar errores de validación y estados, no solo respuestas exitosas.

### Servicios existentes que puede integrar

Usar los siguientes servicios reales expuestos por `Sede` en vez de acceder a datos de otra sede; falta conectar el servicio de pedidos y las funciones de negocio a la web:

| Servicio | Métodos principales | Pantalla / función |
|---|---|---|
| `ServicioRutas` (`rutas`) | `existeRuta`, `caminoMasCorto` | Consulta de ruta y tiempo entre ubicaciones |
| `ServicioRutas` (`rutas`) | `iniciarRecorrido`, `hayEntregasPendientes`, `calcularSiguienteEntrega`, `obtenerRecorrido` | Botón **"Calcular siguiente punto de entrega"** (paso a paso) |
| `ServicioRutas` (`rutas`) | `planificarRecorridoCompleto` | Ver el recorrido completo de una salida (11:00 / 15:00) |
| `ServicioEntregas` (`entregas`) | `registrarParada`, `registrarRecorrido` | Registrar entregas como ventas; falta cablear el gestor real y el repositorio persistente |
| `ServicioInventario` (`catalogo`) | consultas, `agregarUnidades`, `descontar` | Inventario propio de la sede; publica cambios de stock |
| `ServicioPedidos` (`pedidos`) | `registrarPedido`, consultas, `construirSolicitudesEntrega` | Registrar y consultar pedidos; no llamar directamente a la mensajería para orquestar reservas |
| `ServicioEstadisticas` (`estadisticas`) | `historialVentas()`, `historialVentas(desde, hasta)` | Historial de ventas de la sede |
| `ServicioEstadisticas` (`estadisticas`) | `productoEstrella()` (null si no hay ventas), `rankingProductos()` | Producto estrella |
| `ServicioEstadisticas` (`estadisticas`) | `peoresPedidos(n)` | Peores pedidos (menor rendimiento ₡/min) |
| `IMensajeria` (`servicios`) | `solicitarReserva`, `confirmarReserva`, `liberarReserva` | Registro de pedidos con productos de otras sedes (a través del servicio de pedidos de la Persona 2) |
| `ConfigSede` (`config`) | `getCodigo`, `getNombre`, `getPuertoHttp` | Encabezado de la interfaz (qué sede es) y puerto del servidor |

Ejemplos de uso en `notas.md`: Notas 11 (rutas), 16 (entregas), 20 (estadísticas) y 29 (arranque).

---

## Pendientes en grupo

- [ ] **Prueba real en 2 computadoras** siguiendo el `README.md` (sección *Despliegue en 2 computadoras* y *Guion de la demostración*): broker en la Mac con `NODE_IP_ADDRESS` comentado, usuario `convitec`, hotspot.
- [ ] Correr `mvn clean test` **con RabbitMQ encendido** y confirmar 0 pruebas saltadas.
- [ ] **Integración final**: Persona 1 conecta API/UI a los servicios reales; el grupo conecta y prueba `ServicioEntregas` y valida el flujo completo. Retirar demos solo después de confirmar que ninguna prueba o arranque depende de ellas.
- [ ] **Persistencia**: probar escenarios de recuperación distribuida y cierres abruptos entre reservas y pedidos; inventario, reservas locales, pedidos/consecutivo y ventas ya tienen persistencia por carpeta.
- [ ] **Documento de diseño**: completar los entregables DI1, DI2 y DI4; revisar/actualizar DI3 para reflejar los módulos reales de Persona 2 y el estado de la API.
- [ ] **Diagrama UML**: actualizarlo para incluir catálogo, inventario, servicio de pedidos, persistencia y API.
- [ ] **Commits**: cada integrante con **al menos 5 commits significativos** en el repositorio.
