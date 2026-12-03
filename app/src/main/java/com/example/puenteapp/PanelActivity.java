package com.example.puenteapp;

import android.animation.ObjectAnimator;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Panel de control del puente levadizo.
 * Recibe el estado de la maqueta (Arduino por USB o modo simulación), lo muestra en vivo,
 * lo guarda en el historial (SQLite) y en la nube (Firestore), y permite abrir, cerrar
 * y activar la parada de emergencia (botón o agitando el celular).
 */
public class PanelActivity extends AppCompatActivity
        implements ConexionPuente.Listener, ShakeDetector.OnShakeListener {

    private static final String TAG = "PanelActivity";
    private static final float ANGULO_ABIERTO = -60f;   // igual que el servo: 0° cerrado, 60° abierto

    // Vistas
    private TextView tvConexion, tvPuente, tvSemaforo, tvBarco, tvDistancia, tvModo, tvUsuario;
    private View luzRoja, luzVerde, bannerEmergencia;
    private ImageView ivTablero, ivBarco;
    private ProgressBar pbConectando;
    private CheckBox cbSimulacion;
    private Button btnConectarUsb, btnAbrir, btnCerrar, btnAuto, btnEmergencia;

    // Conexión con la maqueta
    private ConexionPuente conexion;

    // Estado actual de la maqueta
    private boolean puenteAbierto = false;
    private boolean semaforoRojo = false;
    private boolean barco = false;
    private boolean emergencia = false;
    private int distancia = -1;

    // Persistencia
    private EventoRepositorio eventos;
    private FirestoreRepositorio firestore;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private FirebaseAuth mAuth;

    // Sensor
    private SensorManager sensorManager;
    private Sensor acelerometro;
    private ShakeDetector shakeDetector;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_panel);

        mAuth = FirebaseAuth.getInstance();
        FirebaseUser usuario = mAuth.getCurrentUser();
        if (usuario == null) {
            irALogin();
            return;
        }

        eventos = new EventoRepositorio(this);
        firestore = new FirestoreRepositorio();

        tvUsuario = findViewById(R.id.tvUsuario);
        tvConexion = findViewById(R.id.tvConexion);
        tvPuente = findViewById(R.id.tvPuente);
        tvSemaforo = findViewById(R.id.tvSemaforo);
        tvBarco = findViewById(R.id.tvBarco);
        tvDistancia = findViewById(R.id.tvDistancia);
        tvModo = findViewById(R.id.tvModo);
        luzRoja = findViewById(R.id.luzRoja);
        luzVerde = findViewById(R.id.luzVerde);
        bannerEmergencia = findViewById(R.id.bannerEmergencia);
        ivTablero = findViewById(R.id.ivTablero);
        ivBarco = findViewById(R.id.ivBarco);
        pbConectando = findViewById(R.id.pbConectando);
        cbSimulacion = findViewById(R.id.cbSimulacion);
        btnConectarUsb = findViewById(R.id.btnConectarUsb);
        btnAbrir = findViewById(R.id.btnAbrir);
        btnCerrar = findViewById(R.id.btnCerrar);
        btnAuto = findViewById(R.id.btnAuto);
        btnEmergencia = findViewById(R.id.btnEmergencia);

        tvUsuario.setText("Operador: " + (usuario.getEmail() != null ? usuario.getEmail() : "—"));

        // El tablero gira desde su borde izquierdo, como el puente real
        ivTablero.post(() -> {
            ivTablero.setPivotX(0f);
            ivTablero.setPivotY(ivTablero.getHeight() / 2f);
        });

        // ---------- Conexión ----------
        btnConectarUsb.setOnClickListener(v -> conectarUsb());
        cbSimulacion.setOnCheckedChangeListener((boton, marcado) -> {
            if (marcado) {
                iniciarSimulacion();
            } else {
                desconectar("Desconectado");
            }
        });

        // ---------- Órdenes a la maqueta ----------
        btnAbrir.setOnClickListener(v -> enviarOrden("ABRIR", "Abriendo el puente..."));
        btnCerrar.setOnClickListener(v -> confirmarCierre());
        btnAuto.setOnClickListener(v -> enviarOrden("AUTO", "Modo automático: el sensor controla el puente"));
        btnEmergencia.setOnClickListener(v -> alternarEmergencia());

        // ---------- Navegación (Intents explícitos) ----------
        findViewById(R.id.btnHistorial).setOnClickListener(v ->
                startActivity(new Intent(this, HistorialActivity.class)));
        findViewById(R.id.btnIncidencias).setOnClickListener(v ->
                startActivity(new Intent(this, IncidenciasActivity.class)));
        findViewById(R.id.btnUbicacion).setOnClickListener(v ->
                startActivity(new Intent(this, UbicacionActivity.class)));
        findViewById(R.id.btnCompartirEstado).setOnClickListener(v -> compartirEstado());
        findViewById(R.id.btnLogout).setOnClickListener(v -> cerrarSesion());

        // ---------- Sensor ----------
        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        if (sensorManager != null) {
            acelerometro = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        }
        shakeDetector = new ShakeDetector(this);

        actualizarVista();
        mostrarConexion("Sin conectar. Conecta el Arduino o activa el modo simulación.", false);
    }

    // ---------- Ciclo de vida ----------
    @Override
    protected void onResume() {
        super.onResume();
        if (sensorManager != null && acelerometro != null) {
            sensorManager.registerListener(shakeDetector, acelerometro, SensorManager.SENSOR_DELAY_UI);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (sensorManager != null && shakeDetector != null) {
            sensorManager.unregisterListener(shakeDetector);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (conexion != null) conexion.desconectar();
        executor.shutdown();
        if (eventos != null) eventos.cerrar();
    }

    // ---------- Conexión ----------
    private void conectarUsb() {
        if (cbSimulacion.isChecked()) cbSimulacion.setChecked(false);
        if (conexion != null) conexion.desconectar();
        pbConectando.setVisibility(View.VISIBLE);
        mostrarConexion("Buscando el Arduino...", false);
        conexion = new ConexionUsb(this, this);
        conexion.conectar();
    }

    private void iniciarSimulacion() {
        if (conexion != null) conexion.desconectar();
        conexion = new ConexionSimulada(this);
        conexion.conectar();
    }

    private void desconectar(String mensaje) {
        if (conexion != null) conexion.desconectar();
        conexion = null;
        mostrarConexion(mensaje, false);
    }

    private boolean verificarConexion() {
        if (conexion == null || !conexion.estaConectado()) {
            Toast.makeText(this, "Conecta el Arduino por USB o activa el modo simulación",
                    Toast.LENGTH_LONG).show();
            return false;
        }
        return true;
    }

    private void enviarOrden(String comando, String aviso) {
        if (!verificarConexion()) return;
        if (emergencia && !"NORMAL".equals(comando)) {
            Toast.makeText(this, "Desactiva la emergencia primero", Toast.LENGTH_SHORT).show();
            return;
        }
        conexion.enviar(comando);
        Toast.makeText(this, aviso, Toast.LENGTH_SHORT).show();
    }

    /** Cerrar con un barco pasando es peligroso: se pide confirmación. */
    private void confirmarCierre() {
        if (!verificarConexion()) return;
        if (barco) {
            new AlertDialog.Builder(this)
                    .setTitle("Hay un barco en el canal")
                    .setMessage("El sensor detecta una embarcación. ¿Seguro que quieres cerrar el puente?")
                    .setPositiveButton("Cerrar igual", (d, w) -> enviarOrden("CERRAR", "Cerrando el puente..."))
                    .setNegativeButton("Cancelar", null)
                    .show();
        } else {
            enviarOrden("CERRAR", "Cerrando el puente...");
        }
    }

    private void alternarEmergencia() {
        if (!verificarConexion()) return;
        conexion.enviar(emergencia ? "NORMAL" : "EMERGENCIA");
    }

    @Override
    public void onShake() {
        // Sensor: agitar el celular activa la parada de emergencia
        if (conexion != null && conexion.estaConectado() && !emergencia) {
            conexion.enviar("EMERGENCIA");
            Toast.makeText(this, "¡Parada de emergencia activada!", Toast.LENGTH_SHORT).show();
        }
    }

    // ---------- Mensajes de la maqueta (hilo principal) ----------
    @Override
    public void onEstadoConexion(String descripcion, boolean conectado) {
        pbConectando.setVisibility(View.GONE);
        mostrarConexion(descripcion, conectado);
        if (!conectado && cbSimulacion.isChecked() && conexion instanceof ConexionSimulada) {
            cbSimulacion.setChecked(false);
        }
    }

    @Override
    public void onMensaje(String linea) {
        String[] partes = linea.split(":", 2);
        if (partes.length != 2) {
            Log.d(TAG, "Mensaje ignorado: " + linea);
            return;
        }
        String clave = partes[0].trim().toUpperCase();
        String valor = partes[1].trim().toUpperCase();
        boolean cambioImportante = false;

        switch (clave) {
            case "PUENTE": {
                boolean abierto = "ABIERTO".equals(valor);
                if (abierto != puenteAbierto) {
                    puenteAbierto = abierto;
                    animarPuente(abierto);
                    if (abierto) reproducirAlarma();
                    registrarEvento(abierto ? "Apertura" : "Cierre",
                            abierto ? "El puente se abrió (servo a 60°)" : "El puente se cerró (servo a 0°)");
                    cambioImportante = true;
                }
                break;
            }
            case "SEMAFORO": {
                boolean rojo = "ROJO".equals(valor);
                if (rojo != semaforoRojo) {
                    semaforoRojo = rojo;
                    cambioImportante = true;
                }
                break;
            }
            case "BARCO": {
                boolean hay = "1".equals(valor);
                if (hay && !barco) {
                    registrarEvento("Barco", distancia >= 0
                            ? "Embarcación detectada a " + distancia + " cm"
                            : "Embarcación detectada");
                }
                if (hay != barco) {
                    barco = hay;
                    cambioImportante = true;
                }
                break;
            }
            case "DIST":
                try {
                    distancia = Integer.parseInt(valor);
                } catch (NumberFormatException e) {
                    Log.d(TAG, "Distancia inválida: " + valor);
                }
                break;
            case "EMERGENCIA": {
                boolean activa = "1".equals(valor);
                if (activa != emergencia) {
                    emergencia = activa;
                    registrarEvento("Emergencia", activa
                            ? "Parada de emergencia activada"
                            : "Emergencia desactivada, vuelve el modo normal");
                    cambioImportante = true;
                }
                break;
            }
            case "BOTON":
                registrarEvento("Botón", "Se presionó el botón físico de la maqueta");
                break;
            default:
                Log.d(TAG, "Clave desconocida: " + linea);
                break;
        }

        actualizarVista();
        if (cambioImportante) subirEstadoNube();
    }

    // ---------- Vista ----------
    private void mostrarConexion(String texto, boolean conectado) {
        tvConexion.setText((conectado ? "● " : "○ ") + texto);
        btnConectarUsb.setText(conectado && conexion instanceof ConexionUsb ? "Reconectar USB" : "Conectar Arduino (USB)");
    }

    private void actualizarVista() {
        chip(tvPuente, puenteAbierto ? "ABIERTO · 60°" : "CERRADO · 0°",
                puenteAbierto ? R.color.naranja_oscuro : R.color.verde_semaforo);
        chip(tvSemaforo, semaforoRojo ? "ROJO · autos detenidos" : "VERDE · autos pasan",
                semaforoRojo ? R.color.rojo_semaforo : R.color.verde_semaforo);
        chip(tvBarco, barco ? "Sí, en el canal" : "No",
                barco ? R.color.azul_canal : R.color.gris_tablero);
        chip(tvDistancia, distancia >= 0 ? distancia + " cm" : "—", R.color.gris_tablero);
        chip(tvModo, emergencia ? "EMERGENCIA" : "Normal",
                emergencia ? R.color.rojo_alerta : R.color.gris_tablero);

        luzRoja.setAlpha(semaforoRojo ? 1f : 0.2f);
        luzVerde.setAlpha(semaforoRojo ? 0.2f : 1f);
        ivBarco.animate().alpha(barco ? 1f : 0f).setDuration(400).start();
        bannerEmergencia.setVisibility(emergencia ? View.VISIBLE : View.GONE);
        btnEmergencia.setText(emergencia ? "Desactivar" : "Emergencia");
    }

    /** Etiqueta de color para cada dato del estado. */
    private void chip(TextView vista, String texto, int colorRes) {
        vista.setText(texto);
        vista.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, colorRes)));
    }

    /** Multimedia: animación del tablero, igual que el servo (0° a 60°). */
    private void animarPuente(boolean abrir) {
        float desde = ivTablero.getRotation();
        float hasta = abrir ? ANGULO_ABIERTO : 0f;
        ObjectAnimator animacion = ObjectAnimator.ofFloat(ivTablero, "rotation", desde, hasta);
        animacion.setDuration(900);
        animacion.start();
    }

    /** Multimedia: alarma sonora cuando el puente se abre. */
    private void reproducirAlarma() {
        MediaPlayer mp = MediaPlayer.create(getApplicationContext(), R.raw.alarma);
        if (mp != null) {
            mp.setOnCompletionListener(MediaPlayer::release);
            mp.start();
        }
    }

    // ---------- Persistencia ----------
    /** Guarda el evento en SQLite en un hilo en segundo plano. */
    private void registrarEvento(String tipo, String descripcion) {
        Evento evento = new Evento(-1, tipo, descripcion, Evento.ORIGEN_MAQUETA,
                System.currentTimeMillis(), false);
        executor.execute(() -> {
            try {
                eventos.insertar(evento);
            } catch (Exception e) {
                Log.e(TAG, "No se pudo guardar el evento", e);
            }
        });
    }

    /** Sube el último estado a Firestore para verlo desde cualquier lugar. */
    private void subirEstadoNube() {
        FirebaseUser usuario = mAuth.getCurrentUser();
        if (usuario == null || !RedUtil.hayConexion(this)) return;
        firestore.subirEstado(usuario.getUid(), puenteAbierto, semaforoRojo, barco, emergencia, distancia)
                .addOnFailureListener(e -> Log.w(TAG, "No se pudo subir el estado", e));
    }

    // ---------- Intent implícito ----------
    private void compartirEstado() {
        String texto = "Estado del puente levadizo:\n"
                + "• Puente: " + (puenteAbierto ? "abierto" : "cerrado") + "\n"
                + "• Semáforo: " + (semaforoRojo ? "rojo" : "verde") + "\n"
                + "• Barco en el canal: " + (barco ? "sí" : "no") + "\n"
                + "• Modo: " + (emergencia ? "EMERGENCIA" : "normal");
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_TEXT, texto);
        try {
            startActivity(Intent.createChooser(intent, "Compartir estado con"));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "No hay una app para compartir", Toast.LENGTH_SHORT).show();
        }
    }

    private void cerrarSesion() {
        new AlertDialog.Builder(this)
                .setTitle("Cerrar sesión")
                .setMessage("Se desconectará la maqueta. ¿Quieres cerrar sesión?")
                .setPositiveButton("Cerrar sesión", (d, w) -> {
                    if (conexion != null) conexion.desconectar();
                    mAuth.signOut();
                    Toast.makeText(this, "Sesión cerrada correctamente", Toast.LENGTH_SHORT).show();
                    irALogin();
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void irALogin() {
        startActivity(new Intent(this, LoginActivity.class));
        finish();
    }
}
