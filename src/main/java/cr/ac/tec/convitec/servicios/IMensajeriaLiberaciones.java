package cr.ac.tec.convitec.servicios;

/** Extensión opcional de mensajería para liberaciones remotas confirmadas y reintentables. */
public interface IMensajeriaLiberaciones {
    void enviarLiberacion(String sedeDestino, String idPedido, String codigoProducto, String idOperacion);

    void establecerOyenteConfirmacionLiberacion(OyenteConfirmacionLiberacion oyente);

    @FunctionalInterface
    interface OyenteConfirmacionLiberacion {
        void confirmada(String idOperacion);
    }
}
