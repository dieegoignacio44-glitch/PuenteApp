package com.example.puenteapp;

/**
 * Conexión con la maqueta del puente levadizo.
 * Hay dos implementaciones: ConexionUsb (Arduino real por cable OTG)
 * y ConexionSimulada (finge los mensajes del Arduino para probar sin la maqueta).
 *
 * Protocolo (texto, un mensaje por línea, 9600 baudios):
 *   Arduino → app:  PUENTE:ABIERTO|CERRADO, SEMAFORO:ROJO|VERDE, BARCO:1|0,
 *                   DIST:&lt;cm&gt;, EMERGENCIA:1|0, BOTON:1
 *   App → Arduino:  ABRIR, CERRAR, AUTO, EMERGENCIA, NORMAL
 */
public interface ConexionPuente {

    /** Los métodos del listener siempre se llaman en el hilo principal (UI). */
    interface Listener {
        void onMensaje(String linea);

        void onEstadoConexion(String descripcion, boolean conectado);
    }

    void conectar();

    void enviar(String comando);

    void desconectar();

    boolean estaConectado();
}
