package com.example.puenteapp;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.HashMap;
import java.util.Map;

/**
 * Única clase que habla con Cloud Firestore.
 * - "incidencias": CRUD de reportes de fallas, uno por documento, con el userId del autor.
 * - "estados": último estado del puente que envió la maqueta (un documento por usuario).
 */
public class FirestoreRepositorio {

    private static final String INCIDENCIAS = "incidencias";
    private static final String ESTADOS = "estados";

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    // ---------- Incidencias ----------
    public String generarNuevoId() {
        return db.collection(INCIDENCIAS).document().getId();
    }

    /** Crea (id nuevo) o actualiza (id existente). */
    public Task<Void> guardarIncidencia(Incidencia incidencia) {
        return db.collection(INCIDENCIAS).document(incidencia.getId()).set(incidencia);
    }

    public Task<QuerySnapshot> obtenerIncidencias(String userId) {
        return db.collection(INCIDENCIAS).whereEqualTo("userId", userId).get();
    }

    public Task<Void> eliminarIncidencia(String id) {
        return db.collection(INCIDENCIAS).document(id).delete();
    }

    // ---------- Estado en vivo del puente ----------
    public Task<Void> subirEstado(String userId, boolean puenteAbierto, boolean semaforoRojo,
                                  boolean barco, boolean emergencia, int distancia) {
        Map<String, Object> estado = new HashMap<>();
        estado.put("userId", userId);
        estado.put("puente", puenteAbierto ? "abierto" : "cerrado");
        estado.put("semaforo", semaforoRojo ? "rojo" : "verde");
        estado.put("barcoDetectado", barco);
        estado.put("emergencia", emergencia);
        estado.put("distanciaCm", distancia);
        estado.put("actualizado", FieldValue.serverTimestamp());
        return db.collection(ESTADOS).document(userId).set(estado);
    }
}
