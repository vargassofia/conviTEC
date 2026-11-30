package cr.ac.tec.convitec.entregas;

import cr.ac.tec.convitec.modelo.DetalleVenta;
import cr.ac.tec.convitec.modelo.Venta;
import cr.ac.tec.convitec.persistencia.AlmacenArchivos;
import cr.ac.tec.convitec.persistencia.PersistenciaSede;
import cr.ac.tec.convitec.persistencia.ResultadoCarga;
import cr.ac.tec.convitec.servicios.IRepositorioVentas;

import java.time.LocalDateTime;

/** Repositorio de ventas durable en la carpeta local de una sede. */
public final class RepositorioVentasArchivo implements IRepositorioVentas {
    private static final int VERSION = 1;
    private final AlmacenArchivos almacen;
    private Venta[] ventas;

    public RepositorioVentasArchivo(PersistenciaSede persistencia) {
        if (persistencia == null) {
            throw new IllegalArgumentException("La persistencia de sede no puede ser null");
        }
        almacen = persistencia.getAlmacen();
        ArchivoVentas vacio = new ArchivoVentas();
        ResultadoCarga<ArchivoVentas> carga = almacen.cargar("ventas.json", ArchivoVentas.class,
                vacio, RepositorioVentasArchivo::valido);
        if (!carga.esValido()) {
            ventas = new Venta[0];
            return;
        }
        RegistroVenta[] registros = carga.getValor().ventas;
        ventas = new Venta[registros.length];
        for (int i = 0; i < ventas.length; i++) {
            ventas[i] = registros[i].aVenta();
        }
    }

    @Override
    public synchronized void guardar(Venta venta) {
        if (venta == null) {
            throw new IllegalArgumentException("No se puede guardar una venta nula.");
        }
        if (buscarPorIdPedido(venta.getIdPedido()) != null) {
            throw new IllegalStateException("El pedido '" + venta.getIdPedido() + "' ya tiene una venta guardada.");
        }
        Venta[] nuevas = new Venta[ventas.length + 1];
        System.arraycopy(ventas, 0, nuevas, 0, ventas.length);
        nuevas[ventas.length] = venta;
        ArchivoVentas archivo = desdeVentas(nuevas);
        almacen.guardar("ventas.json", archivo);
        ventas = nuevas;
    }

    @Override
    public synchronized Venta[] listar() {
        return ventas.clone();
    }

    @Override
    public synchronized Venta buscarPorIdPedido(String idPedido) {
        if (idPedido == null) {
            return null;
        }
        String buscado = idPedido.trim();
        for (Venta venta : ventas) {
            if (venta.getIdPedido().equals(buscado)) {
                return venta;
            }
        }
        return null;
    }

    private static ArchivoVentas desdeVentas(Venta[] ventas) {
        ArchivoVentas archivo = new ArchivoVentas();
        archivo.version = VERSION;
        archivo.ventas = new RegistroVenta[ventas.length];
        for (int i = 0; i < ventas.length; i++) {
            archivo.ventas[i] = new RegistroVenta(ventas[i]);
        }
        return archivo;
    }

    private static boolean valido(ArchivoVentas archivo) {
        if (archivo.version != VERSION || archivo.ventas == null) {
            return false;
        }
        try {
            for (int i = 0; i < archivo.ventas.length; i++) {
                if (archivo.ventas[i] == null) {
                    return false;
                }
                Venta venta = archivo.ventas[i].aVenta();
                for (int j = 0; j < i; j++) {
                    if (archivo.ventas[j].pedido.equals(venta.getIdPedido())
                            || archivo.ventas[j].id.equals(venta.getIdVenta())) {
                        return false;
                    }
                }
            }
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static final class ArchivoVentas {
        int version;
        RegistroVenta[] ventas;
    }

    private static final class RegistroVenta {
        String id;
        String pedido;
        String sede;
        String destino;
        String fechaHora;
        String horaSalida;
        RegistroDetalleVenta[] detalles;
        int tiempoTraslado;

        RegistroVenta() { }
        RegistroVenta(Venta venta) {
            id = venta.getIdVenta();
            pedido = venta.getIdPedido();
            sede = venta.getSede();
            destino = venta.getDestino();
            fechaHora = venta.getFechaHora().toString();
            horaSalida = venta.getHoraSalida();
            tiempoTraslado = venta.getTiempoTraslado();
            DetalleVenta[] origen = venta.getDetalles();
            detalles = new RegistroDetalleVenta[origen.length];
            for (int i = 0; i < origen.length; i++) {
                detalles[i] = new RegistroDetalleVenta(origen[i]);
            }
        }

        Venta aVenta() {
            if (detalles == null || fechaHora == null) {
                throw new IllegalArgumentException("Venta sin fecha o detalles");
            }
            DetalleVenta[] reconstruidos = new DetalleVenta[detalles.length];
            for (int i = 0; i < detalles.length; i++) {
                RegistroDetalleVenta detalle = detalles[i];
                if (detalle == null) {
                    throw new IllegalArgumentException("Detalle de venta null");
                }
                reconstruidos[i] = new DetalleVenta(detalle.codigo, detalle.nombre,
                        detalle.cantidad, detalle.precio);
            }
            return new Venta(id, pedido, sede, destino, LocalDateTime.parse(fechaHora),
                    horaSalida, reconstruidos, tiempoTraslado);
        }
    }

    private static final class RegistroDetalleVenta {
        String codigo;
        String nombre;
        int cantidad;
        double precio;

        RegistroDetalleVenta() { }
        RegistroDetalleVenta(DetalleVenta detalle) {
            codigo = detalle.getCodigoProducto();
            nombre = detalle.getNombreProducto();
            cantidad = detalle.getCantidad();
            precio = detalle.getPrecioUnitario();
        }
    }
}
