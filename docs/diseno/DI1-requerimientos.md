# DI1 - Necesidades y requerimientos

## 1. Descripción del problema
ConviTEC es un sistema web creado para una cadena de tiendas de conveniencia con cuatro sedes en Costa Rica: Liberia, Alajuela, San José y Limón. Resuelve el problema de atender pedidos cuando una tienda no tiene un producto específico: el sistema permite consultar el inventario de las demás sedes y apartar el producto en la que sí lo tiene, comunicándose con ella mediante mensajes.

Además, el sistema planifica las entregas de los pedidos: el vehículo de cada sede sale dos veces al día y visita los destinos en el orden que tome menos tiempo. Al entregar, se registran las ventas, lo que permite consultar el historial de ventas, el producto más vendido y los pedidos de menor rendimiento.

## 2. Usuarios
- **Dependientes de la sede** (cajeros o personal de la tienda): registran pedidos, consultan el inventario y el catálogo global, planifican las entregas y revisan las ventas de su sede.
- **Administrador del sistema**: es quien inicia el programa de cada sede y crea la primera cuenta de acceso con el código que muestra el programa. Después, el personal de la sede administra sus propias cuentas.
- **Clientes**: no usan el sistema directamente, pero reciben los pedidos en el punto de entrega que eligieron.

##  3. Necesidades

| ID | Necesidad |
|---|---|
| N-01 | Cada sede necesita saber qué productos hay en las demás sedes y en qué cantidad. |
| N-02 | Una sede necesita vender productos que solo tiene otra sede, sin que el cliente tenga que ir hasta allá. |
| N-03 | El inventario de cada sede debe ser correcto: no se puede vender dos veces la misma unidad ni prometer productos que ya no existen. |
| N-04 | Los pedidos deben entregarse en el menor tiempo posible, aprovechando las dos salidas diarias del vehículo. |
| N-05 | El dependiente necesita saber en el momento si un pedido se puede atender y, si no, por qué. |
| N-06 | La sede necesita conocer sus ventas, sus ingresos y sus productos más vendidos para tomar decisiones. |
| N-07 | La información no se puede perder si la computadora se apaga o el programa se cierra. |
| N-08 | Cada sede necesita trabajar de forma independiente y ver solo sus propios registros. |
| N-09 | El sistema debe poder usarlo personal con poca experiencia en tecnología. |

## 4. Requerimientos funcionales

| ID | Requerimiento | Necesidad | Prioridad |
|---|---|---|---|
| RF-01 | El sistema debe mostrar el catálogo global de productos con la disponibilidad de cada uno en cada sede. | N-01 | Alta |
| RF-02 | El sistema debe mostrar el inventario local de la sede, con el precio y la cantidad disponible de cada producto. | N-03 | Alta |
| RF-03 | El sistema debe permitir agregar unidades de un producto al inventario local. | N-03 | Alta |
| RF-04 | El sistema debe descontar las existencias de las sedes involucradas cuando se confirma un pedido. | N-03 | Alta |
| RF-05 | Cada vez que cambie el inventario de una sede, el sistema debe avisar el nuevo stock a las demás sedes. | N-01 | Alta |
| RF-06 | El sistema debe permitir registrar un pedido con uno o varios productos, sus cantidades y un punto de entrega. | N-02 | Alta |
| RF-07 | Al registrar un pedido, el sistema debe validar la disponibilidad de cada producto en la sede local y en las otras sedes, reservando las unidades necesarias. | N-02, N-03 | Alta |
| RF-08 | El sistema debe validar que exista una ruta desde la sede hasta el punto de entrega. | N-05 | Alta |
| RF-09 | Si un pedido no se puede completar, el sistema debe cancelarlo completo y liberar todas las reservas hechas en cualquier sede. | N-03, N-05 | Alta |
| RF-10 | El sistema debe mostrar si el pedido fue aceptado o rechazado y, en caso de rechazo, el motivo. | N-05, N-09 | Alta |
| RF-11 | El sistema debe guardar en cada pedido qué sedes aportaron sus productos. | N-02 | Alta |
| RF-12 | El sistema debe permitir consultar el historial de todos los pedidos de la sede, sin importar su estado. | N-08 | Alta |
| RF-13 | El sistema debe mostrar los pedidos pendientes de entrega, con sus productos, cantidades y destinos. | N-04 | Alta |
| RF-14 | El sistema debe cargar la red de distribución desde un archivo JSON con el origen, el destino y el tiempo de cada ruta. | N-04 | Alta |
| RF-15 | El sistema debe calcular el siguiente punto de entrega con el algoritmo de Dijkstra, eligiendo el destino pendiente más cercano en tiempo desde la ubicación actual. | N-04 | Alta |
| RF-16 | Después de cada entrega, el sistema debe actualizar la ubicación del vehículo y volver a calcular el siguiente destino desde ahí. | N-04 | Alta |
| RF-17 | El sistema debe entregar en una misma visita todos los pedidos que tengan el mismo destino. | N-04 | Media |
| RF-18 | El sistema debe calcular y mostrar el tiempo total del recorrido. | N-04 | Alta |
| RF-19 | El sistema debe organizar las entregas en dos salidas diarias, a las 11:00 a. m. y a las 3:00 p. m. | N-04 | Alta |
| RF-20 | El sistema debe mostrar en un mapa la ruta de entrega del vehículo. | N-04, N-09 | Media |
| RF-21 | Al entregar un pedido, el sistema debe registrar la venta con los productos, las cantidades, el precio unitario, el monto total, la fecha y la sede. | N-06 | Alta |
| RF-22 | El sistema debe permitir consultar el historial de ventas de la sede. | N-06 | Alta |
| RF-23 | El sistema debe identificar el producto estrella: el que generó más ingresos (unidades vendidas × precio unitario). | N-06 | Alta |
| RF-24 | El sistema debe identificar los pedidos entregados con menor rendimiento (monto de venta ÷ tiempo de traslado). | N-06 | Alta |
| RF-25 | El sistema debe pedir inicio de sesión para entrar a una sede. *(Decisión del grupo.)* | N-08 | Media |
| RF-26 | El sistema debe permitir crear, activar o desactivar cuentas y cambiar contraseñas, solo para la sede en la que se está trabajando. *(Decisión del grupo.)* | N-08 | Media |

## 5. Requerimientos no funcionales

### 5.1 Técnicos

| ID | Requerimiento | Origen |
|---|---|---|
| RNF-01 | El sistema debe desarrollarse en Java, aplicando programación orientada a objetos. | Enunciado, RNF 2 |
| RNF-02 | Cada sede debe tener una interfaz web, con separación entre la interfaz, la lógica de negocio, las estructuras de datos y la persistencia. | Enunciado, RNF 3 y *Arquitectura* |
| RNF-03 | Todas las estructuras de datos que administran colecciones deben ser propias; no se permiten colecciones del lenguaje ni de bibliotecas externas (sí arreglos nativos). | Enunciado, RNF 6 |
| RNF-04 | El catálogo local de cada sede debe usar una estructura jerárquica que permita consultas rápidas. | Enunciado, RNF 7 |
| RNF-05 | La red de distribución debe representarse como un grafo no dirigido y ponderado, implementado con una matriz de adyacencia. | Enunciado, RNF 8 y *Grafo y distribución* |
| RNF-06 | Los algoritmos de búsqueda, recorrido y ordenamiento deben ser propios; no se permiten `sort()` ni equivalentes. | Enunciado, RNF 9 |
| RNF-07 | El algoritmo de Dijkstra debe ser propio y ejecutarse de nuevo después de cada entrega. | Enunciado, RNF 10 |
| RNF-08 | Las estructuras y los algoritmos deben manejar colecciones vacías, elementos inexistentes, valores duplicados y destinos inalcanzables. | Enunciado, RNF 11 |
| RNF-09 | Las cuatro sedes deben funcionar como instancias independientes, capaces de ejecutarse en al menos dos computadoras conectadas por red. | Enunciado, RNF 12 y *Arquitectura* |
| RNF-10 | Las sedes deben comunicarse únicamente mediante paso de mensajes (RabbitMQ). | Enunciado, RNF 13 |
| RNF-11 | Una sede no debe acceder directamente a las estructuras de datos ni a los archivos de otra sede. | Enunciado, RNF 14 |
| RNF-12 | Cada sede debe guardar su información en archivos locales propios. | Enunciado, RNF 15 |
| RNF-13 | Al iniciar, cada sede debe recuperar su información guardada y reconstruir sus estructuras sin perder la consistencia. | Enunciado, RNF 16 |
| RNF-14 | No se deben usar sistemas gestores de bases de datos. | Enunciado, RNF 17 |
| RNF-15 | El sistema debe manejar las entradas inválidas y los errores de ejecución o de comunicación sin detenerse. | Enunciado, RNF 18 |
| RNF-16 | Debe haber pruebas de las estructuras, los algoritmos, la comunicación y la persistencia, con casos normales y excepcionales. | Enunciado, RNF 19 |
| RNF-17 | Cada sede debe acceder solo a sus propios registros, con excepción del catálogo global. | Enunciado, *Interfaz web y funcionalidades* |
| RNF-18 | El repositorio debe incluir un `README.md` con instrucciones de configuración, compilación y ejecución, y un diagrama UML de clases. | Enunciado, RNF 20 |

> Los requisitos de organización del grupo (grupos de estudiantes, ramas `main` y `development`, mínimo de commits; RNF 1, 4 y 5 del enunciado) no describen el comportamiento del sistema, por lo que no se incluyen como requerimientos del producto.

### 5.2 Salud, seguridad, costo, carbono, recursos, sociales, culturales y ambientales

| ID | Aspecto | Requerimiento o justificación de "no aplica" |
|---|---|---|
| — | Salud pública | **No aplica directamente.** El sistema gestiona el inventario y las entregas de productos de conveniencia; no interviene en decisiones que afecten la salud de las personas. |
| RNF-19 | Seguridad (acceso a la información) | Cada sede debe exigir inicio de sesión. Las contraseñas deben guardarse cifradas, la sesión debe cerrarse tras 30 minutos sin uso y los intentos fallidos repetidos deben bloquearse por un tiempo. Una cuenta solo puede entrar a la sede donde fue creada. |
| RNF-20 | Seguridad (consistencia de las operaciones) | Las unidades de un pedido deben reservarse antes de confirmarlo, para no vender productos que no existen ni la misma unidad dos veces, aunque varias sedes pidan al mismo tiempo. |
| RNF-21 | Costo total de la vida | El sistema debe usar únicamente herramientas gratuitas o de código abierto (Java, RabbitMQ, mapas de OpenStreetMap) y funcionar en computadoras de uso común, sin licencias ni servidores pagados. |
| RNF-22 | Carbono neto cero | El planificador debe escoger en cada paso el destino más cercano en tiempo y agrupar los pedidos con el mismo destino, y las entregas deben concentrarse en dos salidas diarias, para reducir los kilómetros recorridos y las emisiones del vehículo. |
| RNF-23 | Recursos | El sistema debe funcionar en una red local y en computadoras de uso general, guardando la información en archivos pequeños (JSON) sin necesidad de un servidor dedicado. |
| RNF-24 | Sociales | La interfaz debe ser sencilla para personas con poca experiencia en tecnología: texto claro, mensajes de error que expliquen qué hacer, letra legible y uso desde computadora o celular. |
| RNF-25 | Culturales | El sistema debe estar en español, mostrar los montos en colones (₡), usar el formato de fecha y hora de Costa Rica y los nombres reales de los lugares del país. |
| RNF-26 | Ambientales | Todos los registros (pedidos, ventas, inventario) deben ser digitales, sin necesidad de imprimir papel. El impacto ambiental principal, el transporte, se atiende en RNF-22. |