package com.example.puenteapp;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

/** Lista de incidencias del usuario guardadas en Cloud Firestore. */
public class IncidenciasActivity extends AppCompatActivity {

    private TextView tvResumen, tvVacio;
    private ProgressBar pbIncidencias;

    private final List<Incidencia> incidencias = new ArrayList<>();
    private IncidenciaAdapter adapter;
    private FirestoreRepositorio repositorio;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_incidencias);

        repositorio = new FirestoreRepositorio();

        tvResumen = findViewById(R.id.tvIncResumen);
        tvVacio = findViewById(R.id.tvIncVacio);
        pbIncidencias = findViewById(R.id.pbIncidencias);
        RecyclerView rvIncidencias = findViewById(R.id.rvIncidencias);
        Button btnNueva = findViewById(R.id.btnNuevaIncidencia);

        adapter = new IncidenciaAdapter(incidencias, this::abrirEditar);
        rvIncidencias.setLayoutManager(new LinearLayoutManager(this));
        rvIncidencias.setAdapter(adapter);

        // Intent explícito: nueva incidencia
        btnNueva.setOnClickListener(v ->
                startActivity(new Intent(this, IncidenciaFormActivity.class)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        cargar();   // se actualiza al volver del formulario
    }

    private void cargar() {
        FirebaseUser usuario = FirebaseAuth.getInstance().getCurrentUser();
        if (usuario == null) {
            finish();
            return;
        }
        if (!RedUtil.hayConexion(this)) {
            Toast.makeText(this, "Sin conexión a internet: se muestran los últimos datos guardados.",
                    Toast.LENGTH_LONG).show();
        }

        pbIncidencias.setVisibility(View.VISIBLE);
        repositorio.obtenerIncidencias(usuario.getUid())
                .addOnSuccessListener(snapshot -> {
                    pbIncidencias.setVisibility(View.GONE);
                    incidencias.clear();
                    int pendientes = 0;
                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        Incidencia inc = doc.toObject(Incidencia.class);
                        if (inc != null) {
                            inc.setId(doc.getId());
                            incidencias.add(inc);
                            if (!inc.isResuelta()) pendientes++;
                        }
                    }
                    // Más recientes primero
                    incidencias.sort((a, b) -> Long.compare(b.getFecha(), a.getFecha()));
                    adapter.notifyDataSetChanged();
                    tvVacio.setVisibility(incidencias.isEmpty() ? View.VISIBLE : View.GONE);
                    tvResumen.setText(incidencias.size() + " incidencias  ·  " + pendientes + " pendientes");
                })
                .addOnFailureListener(e -> {
                    pbIncidencias.setVisibility(View.GONE);
                    Toast.makeText(this, "Error al cargar: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    /** Intent explícito con datos: abre el formulario en modo editar. */
    private void abrirEditar(Incidencia inc) {
        Intent intent = new Intent(this, IncidenciaFormActivity.class);
        intent.putExtra("inc_id", inc.getId());
        intent.putExtra("inc_titulo", inc.getTitulo());
        intent.putExtra("inc_descripcion", inc.getDescripcion());
        intent.putExtra("inc_componente", inc.getComponente());
        intent.putExtra("inc_gravedad", inc.getGravedad());
        intent.putExtra("inc_resuelta", inc.isResuelta());
        intent.putExtra("inc_fecha", inc.getFecha());
        startActivity(intent);
    }
}
