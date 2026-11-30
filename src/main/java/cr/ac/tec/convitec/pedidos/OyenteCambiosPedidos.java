package cr.ac.tec.convitec.pedidos;

import cr.ac.tec.convitec.modelo.Pedido;

/** Recibe el historial y consecutivo después de cambiar el estado de pedidos. */
@FunctionalInterface
public interface OyenteCambiosPedidos {
    void alCambiar(Pedido[] pedidos, int consecutivo);
}
