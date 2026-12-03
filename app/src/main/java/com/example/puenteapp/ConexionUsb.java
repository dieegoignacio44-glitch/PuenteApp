package com.example.puenteapp;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import androidx.core.content.ContextCompat;

import com.hoho.android.usbserial.driver.UsbSerialDriver;
import com.hoho.android.usbserial.driver.UsbSerialPort;
import com.hoho.android.usbserial.driver.UsbSerialProber;
import com.hoho.android.usbserial.util.SerialInputOutputManager;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Conexión real con el Arduino UNO por cable USB (OTG), a 9600 baudios.
 * La lectura corre en un hilo propio de SerialInputOutputManager; cada línea completa
 * se entrega al listener en el hilo principal.
 */
public class ConexionUsb implements ConexionPuente, SerialInputOutputManager.Listener {

    private static final String ACCION_PERMISO = "com.example.puenteapp.PERMISO_USB";
    private static final int BAUDIOS = 9600;

    private final Context context;
    private final Listener listener;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final StringBuilder buffer = new StringBuilder();

    private UsbSerialPort puerto;
    private SerialInputOutputManager ioManager;
    private volatile boolean conectado = false;
    private boolean receptorRegistrado = false;

    private final BroadcastReceiver receptorPermiso = new BroadcastReceiver() {
        @Override
        public void onReceive(Context ctx, Intent intent) {
            if (!ACCION_PERMISO.equals(intent.getAction())) return;
            boolean concedido = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false);
            if (concedido) {
                conectar();
            } else {
                listener.onEstadoConexion("Permiso USB denegado", false);
            }
        }
    };

    public ConexionUsb(Context context, Listener listener) {
        this.context = context.getApplicationContext();
        this.listener = listener;
    }

    @Override
    public void conectar() {
        UsbManager usbManager = (UsbManager) context.getSystemService(Context.USB_SERVICE);
        if (usbManager == null) {
            listener.onEstadoConexion("Este celular no soporta USB OTG", false);
            return;
        }

        List<UsbSerialDriver> drivers = UsbSerialProber.getDefaultProber().findAllDrivers(usbManager);
        if (drivers.isEmpty()) {
            listener.onEstadoConexion("No se encontró el Arduino. Revisa el cable OTG.", false);
            return;
        }

        UsbSerialDriver driver = drivers.get(0);
        if (!usbManager.hasPermission(driver.getDevice())) {
            pedirPermiso(usbManager, driver.getDevice());
            return;
        }
        abrir(usbManager, driver);
    }

    private void pedirPermiso(UsbManager usbManager, UsbDevice dispositivo) {
        if (!receptorRegistrado) {
            ContextCompat.registerReceiver(context, receptorPermiso,
                    new IntentFilter(ACCION_PERMISO), ContextCompat.RECEIVER_NOT_EXPORTED);
            receptorRegistrado = true;
        }
        Intent intent = new Intent(ACCION_PERMISO);
        intent.setPackage(context.getPackageName());
        int flags = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ? PendingIntent.FLAG_MUTABLE : 0;
        PendingIntent pendiente = PendingIntent.getBroadcast(context, 0, intent, flags);
        usbManager.requestPermission(dispositivo, pendiente);
        listener.onEstadoConexion("Acepta el permiso USB en el celular", false);
    }

    private void abrir(UsbManager usbManager, UsbSerialDriver driver) {
        UsbDeviceConnection conexion = usbManager.openDevice(driver.getDevice());
        if (conexion == null) {
            listener.onEstadoConexion("No se pudo abrir el Arduino", false);
            return;
        }

        puerto = driver.getPorts().get(0);
        try {
            puerto.open(conexion);
            puerto.setParameters(BAUDIOS, 8, UsbSerialPort.STOPBITS_1, UsbSerialPort.PARITY_NONE);
            try {
                puerto.setDTR(true);
            } catch (Exception ignorado) {
                // Algunos adaptadores no lo soportan; no es necesario
            }
            ioManager = new SerialInputOutputManager(puerto, this);
            ioManager.start();
            conectado = true;
            listener.onEstadoConexion("Conectado al Arduino por USB", true);
        } catch (IOException | RuntimeException e) {
            desconectar();
            listener.onEstadoConexion("Error al abrir el puerto USB: " + e.getMessage(), false);
        }
    }

    @Override
    public void enviar(String comando) {
        if (!conectado || ioManager == null) return;
        ioManager.writeAsync((comando + "\n").getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public void desconectar() {
        conectado = false;
        if (ioManager != null) {
            ioManager.setListener(null);
            ioManager.stop();
            ioManager = null;
        }
        if (puerto != null) {
            try {
                puerto.close();
            } catch (IOException ignorado) {
                // ya estaba cerrado
            }
            puerto = null;
        }
        if (receptorRegistrado) {
            try {
                context.unregisterReceiver(receptorPermiso);
            } catch (IllegalArgumentException ignorado) {
                // ya no estaba registrado
            }
            receptorRegistrado = false;
        }
    }

    @Override
    public boolean estaConectado() {
        return conectado;
    }

    // ---------- Llamados desde el hilo de lectura USB ----------
    @Override
    public void onNewData(byte[] data) {
        buffer.append(new String(data, StandardCharsets.UTF_8));
        int fin;
        while ((fin = buffer.indexOf("\n")) >= 0) {
            String linea = buffer.substring(0, fin).trim();
            buffer.delete(0, fin + 1);
            if (!linea.isEmpty()) {
                ui.post(() -> listener.onMensaje(linea));
            }
        }
    }

    @Override
    public void onRunError(Exception e) {
        ui.post(() -> {
            desconectar();
            listener.onEstadoConexion("Se desconectó el Arduino", false);
        });
    }
}
