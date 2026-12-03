package com.example.puenteapp;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.RatingBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;

/**
 * Crear, editar, compartir, enviar por correo y eliminar una incidencia (Cloud Firestore).
 * Si llega "inc_id" en el Intent, está en modo editar.
 */
public class IncidenciaFormActivity extends AppCompatActivity {

    private static final String[] COMPONENTES = {
            "Servomotor", "Sensor ultrasónico", "Semáforo", "Botón", "Arduino / cableado", "Estructura 3D", "Otro"
    };

    private TextView tvTitulo;
    private EditText etTitulo, etDescripcion;
    private Spinner spComponente;
    private RatingBar rbGravedad;
    private CheckBox cbResuelta;
    private Button btnGuardar, btnCorreo, btnCompartir, btnEliminar, btnVolver;
    private ProgressBar pbGuardando;

    private FirestoreRepositorio repositorio;
    private String idEditar = null;
    private long fechaOriginal = 0;
    private boolean cargando = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_incidencia_form);

        repositorio = new FirestoreRepositorio();

        tvTitulo = findViewById(R.id.tvTituloIncForm);
        etTitulo = findViewById(R.id.etIncTitulo);
        etDescripcion = findViewById(R.id.etIncDescripcion);
        spComponente = findViewById(R.id.spComponente);
        rbGravedad = findViewById(R.id.rbGravedad);
        cbResuelta = findViewById(R.id.cbResuelta);
        btnGuardar = findViewById(R.id.btnIncGuardar);
        btnCorreo = findViewById(R.id.btnIncCorreo);
        btnCompartir = findViewById(R.id.btnIncCompartir);
        btnEliminar = findViewById(R.id.btnIncEliminar);
        btnVolver = findViewById(R.id.btnIncVolver);
        pbGuardando = findViewById(R.id.pbIncGuardando);

        ArrayAdapter<String> adapterComp =
                new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, COMPONENTES);
        adapterComp.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spComponente.setAdapter(adapterComp);

        // Recibir datos (modo editar)
        Intent datos = getIntent();
        if (datos != null && datos.hasExtra("inc_id")) {
            idEditar = datos.getStringExtra("inc_id");
            fechaOriginal = datos.getLongExtra("inc_fecha", System.currentTimeMillis());
            tvTitulo.setText("Editar incidencia");
            btnGuardar.setText("Actualizar incidencia");
            btnEliminar.setVisibility(View.VISIBLE);

            etTitulo.setText(datos.getStringExtra("inc_titulo"));
            etDescripcion.setText(datos.getStringExtra("inc_descripcion"));
            seleccionarComponente(datos.getStringExtra("inc_componente"));
            rbGravedad.setRating((float) datos.getDoubleExtra("inc_gravedad", 0));
            cbResuelta.setChecked(datos.getBooleanExtra("inc_resuelta", false));
        }

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (!cargando) finish();
            }
        });

        btnGuardar.setOnClickListener(v -> validarYGuardar());
        btnEliminar.setOnClickListener(v -> confirmarEliminar());
        btnCorreo.setOnClickListener(v -> enviarPorCorreo());
        btnCompartir.setOnClickListener(v -> compartir());
        btnVolver.setOnClickListener(v -> finish());
    }

    private void seleccionarComponente(String componente) {
        if (componente == null) return;
        for (int i = 0; i < COMPONENTES.length; i++) {
            if (COMPONENTES[i].equals(componente)) {
                spComponente.setSelection(i);
                return;
            }
        }
    }

    private void setCargando(boolean valor) {
        cargando = valor;
        pbGuardando.setVisibility(valor ? View.VISIBLE : View.GONE);
        btnGuardar.setEnabled(!valor);
        btnEliminar.setEnabled(!valor);
        btnVolver.setEnabled(!valor);
    }

    private void validarYGuardar() {
        FirebaseUser usuario = FirebaseAuth.getInstance().getCurrentUser();
        if (usuario == null) {
            finish();
            return;
        }

        String titulo = etTitulo.getText().toString().trim();
        String descripcion = etDescripcion.getText().toString().trim();
        String componente = String.valueOf(spComponente.getSelectedItem());
        double gravedad = rbGravedad.getRating();
        boolean resuelta = cbResuelta.isChecked();

        // Campos obligatorios, largo y rango
        if (TextUtils.isEmpty(titulo)) {
            etTitulo.setError("El título es obligatorio");
            etTitulo.requestFocus();
            return;
        }
        if (titulo.length() < 4 || titulo.length() > 60) {
            etTitulo.setError("El título debe tener entre 4 y 60 caracteres");
            etTitulo.requestFocus();
            return;
        }
        if (descripcion.length() < 10) {
            etDescripcion.setError("Describe la falla con al menos 10 caracteres");
            etDescripcion.requestFocus();
            return;
        }
        if (gravedad < 1) {
            Toast.makeText(this, "Indica la gravedad (1 a 5 estrellas)", Toast.LENGTH_SHORT).show();
            return;
        }

        // Error de conexión
        if (!RedUtil.hayConexion(this)) {
            Toast.makeText(this, "Sin conexión a internet. Conéctate para guardar en la nube.",
                    Toast.LENGTH_LONG).show();
            return;
        }

        // Duplicados: no permitir dos incidencias pendientes con el mismo título
        setCargando(true);
        repositorio.obtenerIncidencias(usuario.getUid())
                .addOnSuccessListener(snapshot -> {
                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        String otroTitulo = doc.getString("titulo");
                        Boolean otraResuelta = doc.getBoolean("resuelta");
                        boolean mismoTitulo = otroTitulo != null && otroTitulo.trim().equalsIgnoreCase(titulo);
                        boolean pendiente = otraResuelta == null || !otraResuelta;
                        if (mismoTitulo && pendiente && !doc.getId().equals(idEditar)) {
                            setCargando(false);
                            etTitulo.setError("Ya existe una incidencia pendiente con ese título");
                            etTitulo.requestFocus();
                            return;
                        }
                    }
                    guardar(usuario, titulo, descripcion, componente, gravedad, resuelta);
                })
                .addOnFailureListener(e -> {
                    setCargando(false);
                    Toast.makeText(this, "Error al validar: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void guardar(FirebaseUser usuario, String titulo, String descripcion, String componente,
                         double gravedad, boolean resuelta) {
        String id = (idEditar != null) ? idEditar : repositorio.generarNuevoId();
        long fecha = (idEditar != null) ? fechaOriginal : System.currentTimeMillis();
        Incidencia inc = new Incidencia(id, titulo, descripcion, componente, gravedad, resuelta,
                fecha, usuario.getUid());

        repositorio.guardarIncidencia(inc)
                .addOnSuccessListener(unused -> {
                    setCargando(false);
                    Toast.makeText(this, idEditar != null ? "Incidencia actualizada" : "Incidencia registrada",
                            Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e -> {
                    setCargando(false);
                    Toast.makeText(this, "Error al guardar: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    /** Confirmación antes de eliminar. */
    private void confirmarEliminar() {
        if (idEditar == null) return;
        new AlertDialog.Builder(this)
                .setTitle("Eliminar incidencia")
                .setMessage("¿Seguro que quieres eliminar \"" + etTitulo.getText().toString().trim()
                        + "\"? Esta acción no se puede deshacer.")
                .setPositiveButton("Eliminar", (d, w) -> eliminar())
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void eliminar() {
        if (!RedUtil.hayConexion(this)) {
            Toast.makeText(this, "Sin conexión a internet. No se puede eliminar ahora.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        setCargando(true);
        repositorio.eliminarIncidencia(idEditar)
                .addOnSuccessListener(unused -> {
                    setCargando(false);
                    Toast.makeText(this, "Incidencia eliminada", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e -> {
                    setCargando(false);
                    Toast.makeText(this, "Error al eliminar: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private String textoReporte() {
        return "Reporte de incidencia — Puente levadizo\n\n"
                + "Título: " + etTitulo.getText().toString().trim() + "\n"
                + "Componente: " + spComponente.getSelectedItem() + "\n"
                + "Gravedad: " + (int) rbGravedad.getRating() + " de 5\n"
                + "Estado: " + (cbResuelta.isChecked() ? "Resuelta" : "Pendiente") + "\n\n"
                + etDescripcion.getText().toString().trim();
    }

    /** Intent implícito: enviar el reporte por correo. */
    private void enviarPorCorreo() {
        Intent correo = new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"));
        correo.putExtra(Intent.EXTRA_SUBJECT, "Incidencia puente levadizo: " + etTitulo.getText().toString().trim());
        correo.putExtra(Intent.EXTRA_TEXT, textoReporte());
        abrir(correo);
    }

    /** Intent implícito: compartir con cualquier app (WhatsApp, etc.). */
    private void compartir() {
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_TEXT, textoReporte());
        abrir(Intent.createChooser(intent, "Compartir incidencia con"));
    }

    private void abrir(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "No hay una app instalada para esta acción", Toast.LENGTH_SHORT).show();
        }
    }
}
