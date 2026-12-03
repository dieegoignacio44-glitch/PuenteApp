package com.example.puenteapp;

import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;

/**
 * Detecta cuando el usuario agita el celular usando el acelerómetro.
 * PanelActivity lo usa como parada de emergencia del puente.
 */
public class ShakeDetector implements SensorEventListener {

    public interface OnShakeListener {
        void onShake();
    }

    private static final float UMBRAL_G = 2.5f;   // fuerza necesaria (en "g")
    private static final long ESPERA_MS = 1500;    // evita repetir el aviso

    private final OnShakeListener listener;
    private long ultimoShake = 0;

    public ShakeDetector(OnShakeListener listener) {
        this.listener = listener;
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() != Sensor.TYPE_ACCELEROMETER) return;

        float gX = event.values[0] / SensorManager.GRAVITY_EARTH;
        float gY = event.values[1] / SensorManager.GRAVITY_EARTH;
        float gZ = event.values[2] / SensorManager.GRAVITY_EARTH;
        double fuerza = Math.sqrt(gX * gX + gY * gY + gZ * gZ);

        if (fuerza > UMBRAL_G) {
            long ahora = System.currentTimeMillis();
            if (ahora - ultimoShake > ESPERA_MS) {
                ultimoShake = ahora;
                listener.onShake();
            }
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
        // No se usa
    }
}
