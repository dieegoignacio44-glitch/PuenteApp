package com.example.puenteapp;

/**
 * Reporte de una falla de la maqueta. Se guarda en Cloud Firestore, colección "incidencias".
 * El constructor vacío es obligatorio para toObject().
 */
public class Incidencia {
    private String id;
    private String titulo;
    private String descripcion;
    private String componente;   // Servo, Sensor ultrasónico, Semáforo, Botón, Arduino, Otro
    private double gravedad;     // 1 a 5 (RatingBar)
    private boolean resuelta;
    private long fecha;
    private String userId;

    public Incidencia() {
    }

    public Incidencia(String id, String titulo, String descripcion, String componente,
                      double gravedad, boolean resuelta, long fecha, String userId) {
        this.id = id;
        this.titulo = titulo;
        this.descripcion = descripcion;
        this.componente = componente;
        this.gravedad = gravedad;
        this.resuelta = resuelta;
        this.fecha = fecha;
        this.userId = userId;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTitulo() { return titulo; }
    public void setTitulo(String titulo) { this.titulo = titulo; }

    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }

    public String getComponente() { return componente; }
    public void setComponente(String componente) { this.componente = componente; }

    public double getGravedad() { return gravedad; }
    public void setGravedad(double gravedad) { this.gravedad = gravedad; }

    public boolean isResuelta() { return resuelta; }
    public void setResuelta(boolean resuelta) { this.resuelta = resuelta; }

    public long getFecha() { return fecha; }
    public void setFecha(long fecha) { this.fecha = fecha; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
}
