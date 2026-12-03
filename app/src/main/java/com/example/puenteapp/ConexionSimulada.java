package com.example.puenteapp;

import android.os.Handler;
import android.os.Looper;

/**
 * Simula el Arduino del puente en un Thread en segundo plano:
 * cada segundo se acerca un barco; cuando está a menos de 25 cm el puente se abre
 * y cuando pasa se cierra. Sirve para probar la app sin la maqueta.
 */
public class ConexionSimulada implements ConexionPuente {

    private static final int DISTANCIA_APERTURA = 25;   // cm

    private final Listener listener;
    private final Handler ui = new Handler(Looper.getMainLooper());

    private volatile boolean activo = false;
    private volatile String ordenPendiente = null;
    private Thread hilo;

    // Estado simulado de la maqueta (solo lo usa el hilo de simulación)
    private boolean abierto = false;
    private boolean barco = false;
    private boolean emergencia = false;
    private boolean manual = false;
    private int distancia = 100;

    public ConexionSimulada(Listener listener) {
        this.listener = listener;
    }

    @Override
    public void conectar() {
        if (activo) return;
        activo = true;
        hilo = new Thread(this::bucle, "SimulacionPuente");
        hilo.start();
        ui.post(() -> listener.onEstadoConexion("Modo simulación activo (sin maqueta)", true));
    }

    @Override
    public void enviar(String comando) {
        ordenPendiente = comando;
    }

    @Override
    public void desconectar() {
        activo = false;
        if (hilo != null) hilo.interrupt();
        hilo = null;
    }

    @Override
    public boolean estaConectado() {
        return activo;
    }

    /** Corre en segundo plano: nunca toca la interfaz directamente. */
    private void bucle() {
        emitir("PUENTE:CERRADO");
        emitir("SEMAFORO:VERDE");
        emitir("BARCO:0");
        emitir("EMERGENCIA:0");

        while (activo) {
            try {
                Thread.sleep(1000);
                atenderOrden();

                if (emergencia) continue;   // en emergencia la maqueta se queda quieta

                // Un barco se acerca 5 cm por segundo; al pasar, viene otro
                distancia -= 5;
                if (distancia < 0) distancia = 100;
                emitir("DIST:" + distancia);

                boolean hayBarco = distancia < DISTANCIA_APERTURA;
                if (hayBarco != barco) {
                    barco = hayBarco;
                    emitir("BARCO:" + (barco ? 1 : 0));
                }

                if (!manual) {
                    if (barco && !abierto) abrir();
                    if (!barco && abierto) cerrar();
                }
            } catch (InterruptedException e) {
                break;
            }
        }
    }

    private void atenderOrden() throws InterruptedException {
        String orden = ordenPendiente;
        ordenPendiente = null;
        if (orden == null) return;

        switch (orden) {
            case "ABRIR":
                manual = true;
                if (!abierto) abrir();
                break;
            case "CERRAR":
                manual = true;
                if (abierto) cerrar();
                break;
            case "AUTO":
                manual = false;
                break;
            case "EMERGENCIA":
                emergencia = true;
                emitir("SEMAFORO:ROJO");
                emitir("EMERGENCIA:1");
                break;
            case "NORMAL":
                emergencia = false;
                manual = false;
                emitir("EMERGENCIA:0");
                emitir(abierto ? "SEMAFORO:ROJO" : "SEMAFORO:VERDE");
                break;
            default:
                break;
        }
    }

    private void abrir() throws InterruptedException {
        emitir("SEMAFORO:ROJO");     // primero se detienen los autos
        Thread.sleep(500);
        emitir("PUENTE:ABIERTO");
        abierto = true;
    }

    private void cerrar() throws InterruptedException {
        emitir("PUENTE:CERRADO");
        Thread.sleep(500);
        emitir("SEMAFORO:VERDE");    // los autos pasan cuando el puente ya bajó
        abierto = false;
    }

    private void emitir(String linea) {
        ui.post(() -> {
            if (activo) listener.onMensaje(linea);
        });
    }
}
