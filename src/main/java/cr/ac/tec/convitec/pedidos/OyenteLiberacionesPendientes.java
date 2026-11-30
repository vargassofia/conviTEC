package cr.ac.tec.convitec.pedidos;

/** Persiste intenciones de liberación antes de realizar operaciones remotas. */
public interface OyenteLiberacionesPendientes {
    void registrar(String idOperacion, String idPedido, String sedeDestino, String codigoProducto);

    void limpiarPedido(String idPedido);
}
