package cr.ac.tec.convitec.web;

import cr.ac.tec.convitec.acceso.ServicioAcceso;
import cr.ac.tec.convitec.app.Sede;
import cr.ac.tec.convitec.catalogo.CatalogoGlobal;
import cr.ac.tec.convitec.catalogo.ServicioInventario;
import cr.ac.tec.convitec.config.ConfigSede;
import cr.ac.tec.convitec.entregas.ServicioEntregas;
import cr.ac.tec.convitec.mensajeria.RespuestaReserva;
import cr.ac.tec.convitec.pedidos.ResultadoPedido;
import cr.ac.tec.convitec.pedidos.ServicioPedidos;
import cr.ac.tec.convitec.pedidos.SolicitudLinea;
import cr.ac.tec.convitec.servicios.IMensajeria;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.http.HttpRequest;
import java.nio.file.Path;
import java.time.Clock;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Una sede completa para las pruebas de la web, armada con el MISMO arranque que el programa
 * (Sede.conInventarioReal): inventario, catálogo, pedidos, ventas y persistencia reales, con los
 * productos y el stock inicial de la sede, pero
 * - en una carpeta temporal (no toca datos/ del proyecto), y
 * - con una mensajería falsa (sin RabbitMQ).
 */
final class SedeWebDePrueba {

    final ConfigSede config;
    final MensajeriaFalsa mensajeria = new MensajeriaFalsa();
    final CatalogoGlobal catalogo;
    final ServicioInventario inventario;
    final ServicioPedidos pedidos;
    final ServiciosWeb servicios;
    /** Cuentas de la sede (PBKDF2 con pocas iteraciones para que las pruebas vayan rápido). */
    final ServicioAcceso acceso;
    private String cookie;

    private SedeWebDePrueba(String codigo, Path carpeta) {
        ConfigSede base = ConfigSede.cargarDesdeRecurso("sedes/sede-" + codigo + ".properties");
        config = new ConfigSede(base.getCodigo(), base.getNombre(), base.getPuertoHttp(), "localhost", 5672,
                "guest", "guest", 1000, carpeta.toString());
        Sede sede = sedeReal(config, mensajeria);
        catalogo = (CatalogoGlobal) sede.getCatalogo();
        pedidos = sede.getServicioPedidos();
        inventario = sede.getServicioInventario();
        // Igual que en app/Main
        servicios = new ServiciosWeb(config, sede.getGrafo(), sede.getServicioRutas(),
                new PedidosFuentePendientes(pedidos),
                new ServicioEntregas(config.getNombre(), pedidos, sede.getRepositorioVentas()), inventario, pedidos,
                sede.getEstadisticas());
        acceso = new ServicioAcceso(config.getCodigo(), carpeta, Clock.systemDefaultZone(), 1000);
    }

    /**
     * Sede.conInventarioReal(config, mensajeria) con la mensajería falsa.
     * Ese método es de paquete (app), así que se llama por reflexión. Si algún día se hace público,
     * basta con llamarlo directamente.
     */
    private static Sede sedeReal(ConfigSede config, IMensajeria mensajeria) {
        try {
            Method fabrica = Sede.class.getDeclaredMethod("conInventarioReal", ConfigSede.class, IMensajeria.class);
            fabrica.setAccessible(true);
            return (Sede) fabrica.invoke(null, config, mensajeria);
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException causa) {
                throw causa;
            }
            throw new IllegalStateException(e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Sede ya no tiene conInventarioReal(ConfigSede, IMensajeria).", e);
        }
    }

    static SedeWebDePrueba crear(String codigo, Path carpeta) {
        return new SedeWebDePrueba(codigo, carpeta);
    }

    /** Servidor web de esta sede, sin iniciar. */
    ServidorWeb servidor(int puerto, Clock reloj) {
        return new ServidorWeb(servicios, acceso, puerto, reloj);
    }

    /** Cookie de una sesión abierta ("convitec_SJO=..."); la primera vez crea la cuenta "prueba". */
    String cookieSesion() {
        if (cookie == null) {
            String token = acceso.usarCodigoAcceso(acceso.generarCodigoAcceso(), "Persona de prueba", "prueba",
                    "clave-de-prueba");
            cookie = Cookies.nombrePara(config.getCodigo()) + "=" + token;
        }
        return cookie;
    }

    /** Agrega a la petición la sesión y el encabezado que pone la página (js/api.js). */
    HttpRequest.Builder conSesion(HttpRequest.Builder peticion) {
        return peticion.header("Cookie", cookieSesion()).header(FiltroSesion.ENCABEZADO_APP, "1");
    }

    /** Registra un pedido de una línea que debe ser aceptado (con stock local). */
    String pedidoAceptado(String destino, String codigo, int cantidad) {
        ResultadoPedido r = pedidos.registrarPedido(destino, new SolicitudLinea[]{new SolicitudLinea(codigo, cantidad)});
        assertTrue(r.isAceptado(), "El pedido a " + destino + " debía aceptarse: " + r.getMotivo());
        return r.getPedido().getId();
    }

    /** Mensajería sin RabbitMQ: guarda lo que se le pide y responde lo que se configure. */
    static final class MensajeriaFalsa implements IMensajeria {
        boolean aceptarReservas = true;
        boolean fallarPublicacion = false;
        int publicaciones = 0;
        int reservasSolicitadas = 0;

        @Override
        public void iniciar() {
        }

        @Override
        public void cerrar() {
        }

        @Override
        public RespuestaReserva solicitarReserva(String sedeDestino, String idPedido, String codigoProducto,
                                                 int cantidad) {
            reservasSolicitadas++;
            return aceptarReservas ? RespuestaReserva.ok(sedeDestino)
                    : RespuestaReserva.rechazo(sedeDestino, "Limón: stock insuficiente de " + codigoProducto);
        }

        @Override
        public void confirmarReserva(String sedeDestino, String idPedido, String codigoProducto) {
        }

        @Override
        public void liberarReserva(String sedeDestino, String idPedido, String codigoProducto) {
        }

        @Override
        public void publicarActualizacionStock(String codigoProducto, int cantidadNueva) {
            if (fallarPublicacion) {
                throw new IllegalStateException("la mensajería no está iniciada");
            }
            publicaciones++;
        }
    }
}
