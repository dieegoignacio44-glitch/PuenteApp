package com.example.puenteapp;

import android.database.SQLException;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Historial de eventos del puente guardado en SQLite (funciona sin internet).
 * Los eventos de la maqueta los registra PanelActivity; aquí también se pueden
 * agregar eventos manuales (mantención, observación, falla), editarlos,
 * marcarlos como revisados y eliminarlos.
 * Toda operación de base de datos corre en un hilo en segundo plano.
 */
public class HistorialActivity extends AppCompatActivity implements EventoAdapter.Listener {

    private static final String[] FILTROS = {
            "Todos", "Apertura", "Cierre", "Barco", "Emergencia", "Botón",
            "Mantención", "Observación", "Falla"
    };

    private EditText etDescripcion;
    private RadioGroup rgTipo;
    private CheckBox cbRevisadoForm;
    private Button btnGuardar, btnCancelar;
    private TextView tvTituloForm, tvResumen, tvVacio;
    private ProgressBar pbHistorial;
    private Spinner spFiltro;

    private final List<Evento> eventos = new ArrayList<>();
    private EventoAdapter adapter;

    private EventoRepositorio repositorio;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private Evento editando = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_historial);

        repositorio = new EventoRepositorio(this);

        tvTituloForm = findViewById(R.id.tvTituloFormEvento);
        etDescripcion = findViewById(R.id.etEventoDescripcion);
        rgTipo = findViewById(R.id.rgTipoEvento);
        cbRevisadoForm = findViewById(R.id.cbRevisadoForm);
        btnGuardar = findViewById(R.id.btnEventoGuardar);
        btnCancelar = findViewById(R.id.btnEventoCancelar);
        tvResumen = findViewById(R.id.tvHistorialResumen);
        tvVacio = findViewById(R.id.tvHistorialVacio);
        pbHistorial = findViewById(R.id.pbHistorial);
        spFiltro = findViewById(R.id.spFiltro);
        RecyclerView rvEventos = findViewById(R.id.rvEventos);

        adapter = new EventoAdapter(eventos, this);
        rvEventos.setLayoutManager(new LinearLayoutManager(this));
        rvEventos.setAdapter(adapter);

        ArrayAdapter<String> adapterFiltro =
                new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, FILTROS);
        adapterFiltro.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spFiltro.setAdapter(adapterFiltro);
        spFiltro.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                cargar();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        btnGuardar.setOnClickListener(v -> guardar());
        btnCancelar.setOnClickListener(v -> limpiarFormulario());
    }

    @Override
    protected void onResume() {
        super.onResume();
        cargar();   // vuelve a leer por si el panel registró eventos nuevos
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
        repositorio.cerrar();
    }

    // ---------- READ ----------
    private void cargar() {
        String seleccion = String.valueOf(spFiltro.getSelectedItem());
        String filtro = "Todos".equals(seleccion) ? null : seleccion;

        pbHistorial.setVisibility(View.VISIBLE);
        executor.execute(() -> {
            List<Evento> datos = repositorio.obtener(filtro);   // hilo en segundo plano
            runOnUiThread(() -> {                                // vuelve al hilo principal
                if (isFinishing() || isDestroyed()) return;
                pbHistorial.setVisibility(View.GONE);
                eventos.clear();
                eventos.addAll(datos);
                adapter.notifyDataSetChanged();
                actualizarResumen();
            });
        });
    }

    private void actualizarResumen() {
        int pendientes = 0;
        for (Evento e : eventos) {
            if (!e.isRevisado()) pendientes++;
        }
        tvResumen.setText(eventos.size() + " eventos  ·  " + pendientes + " sin revisar");
        tvVacio.setVisibility(eventos.isEmpty() ? View.VISIBLE : View.GONE);
    }

    // ---------- CREATE / UPDATE ----------
    private void guardar() {
        String descripcion = etDescripcion.getText().toString().trim();

        if (TextUtils.isEmpty(descripcion)) {
            etDescripcion.setError("Describe el evento");
            etDescripcion.requestFocus();
            return;
        }
        if (descripcion.length() < 3) {
            etDescripcion.setError("Mínimo 3 caracteres");
            etDescripcion.requestFocus();
            return;
        }

        String tipo;
        if (editando != null && Evento.ORIGEN_MAQUETA.equals(editando.getOrigen())) {
            tipo = editando.getTipo();   // los eventos de la maqueta conservan su tipo
        } else {
            int idRadio = rgTipo.getCheckedRadioButtonId();
            if (idRadio == -1) {
                Toast.makeText(this, "Elige el tipo de evento", Toast.LENGTH_SHORT).show();
                return;
            }
            tipo = ((RadioButton) findViewById(idRadio)).getText().toString();
        }

        boolean esNuevo = (editando == null);
        Evento evento = esNuevo
                ? new Evento(-1, tipo, descripcion, Evento.ORIGEN_MANUAL, System.currentTimeMillis(),
                cbRevisadoForm.isChecked())
                : new Evento(editando.getId(), tipo, descripcion, editando.getOrigen(),
                editando.getFecha(), cbRevisadoForm.isChecked());

        executor.execute(() -> {
            String error = null;
            try {
                if (esNuevo) {
                    repositorio.insertar(evento);
                } else {
                    repositorio.actualizar(evento);
                }
            } catch (SQLException e) {
                error = e.getMessage();
            }
            String errorFinal = error;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (errorFinal != null) {
                    Toast.makeText(this, "Error al guardar: " + errorFinal, Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(this, esNuevo ? "Evento registrado" : "Evento actualizado",
                            Toast.LENGTH_SHORT).show();
                    limpiarFormulario();
                    cargar();
                }
            });
        });
    }

    private void limpiarFormulario() {
        editando = null;
        tvTituloForm.setText("Registrar evento manual");
        etDescripcion.setText("");
        etDescripcion.setError(null);
        rgTipo.check(R.id.rbObservacion);
        rgTipo.setVisibility(View.VISIBLE);
        cbRevisadoForm.setChecked(false);
        btnGuardar.setText("Registrar");
        btnCancelar.setVisibility(View.GONE);
    }

    // ---------- Eventos de la lista ----------
    @Override
    public void onMarcarRevisado(Evento evento, boolean revisado) {
        evento.setRevisado(revisado);
        executor.execute(() -> {
            repositorio.actualizar(evento);
            runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed()) actualizarResumen();
            });
        });
    }

    @Override
    public void onEditar(Evento evento) {
        editando = evento;
        tvTituloForm.setText("Editar evento: " + evento.getTipo());
        etDescripcion.setText(evento.getDescripcion());
        cbRevisadoForm.setChecked(evento.isRevisado());

        // El tipo solo se puede cambiar en los eventos manuales
        boolean manual = Evento.ORIGEN_MANUAL.equals(evento.getOrigen());
        rgTipo.setVisibility(manual ? View.VISIBLE : View.GONE);
        if (manual) {
            if ("Mantención".equals(evento.getTipo())) rgTipo.check(R.id.rbMantencion);
            else if ("Falla".equals(evento.getTipo())) rgTipo.check(R.id.rbFalla);
            else rgTipo.check(R.id.rbObservacion);
        }

        btnGuardar.setText("Actualizar");
        btnCancelar.setVisibility(View.VISIBLE);
        etDescripcion.requestFocus();
    }

    // ---------- DELETE (con confirmación) ----------
    @Override
    public void onEliminar(Evento evento) {
        new AlertDialog.Builder(this)
                .setTitle("Eliminar evento")
                .setMessage("¿Seguro que quieres eliminar este evento del historial?\n\n"
                        + evento.getTipo() + ": " + evento.getDescripcion())
                .setPositiveButton("Eliminar", (dialog, which) -> executor.execute(() -> {
                    repositorio.eliminar(evento.getId());
                    runOnUiThread(() -> {
                        if (isFinishing() || isDestroyed()) return;
                        Toast.makeText(this, "Evento eliminado", Toast.LENGTH_SHORT).show();
                        if (editando != null && editando.getId() == evento.getId()) limpiarFormulario();
                        cargar();
                    });
                }))
                .setNegativeButton("Cancelar", null)
                .show();
    }
}
