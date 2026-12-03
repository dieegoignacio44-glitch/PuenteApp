package com.example.puenteapp;

/** Un evento del historial del puente. Se guarda en SQLite (en el celular). */
public class Evento {
    public static final String ORIGEN_MAQUETA = "Maqueta";
    public static final String ORIGEN_MANUAL = "Manual";

    private long id;
    private String tipo;          // Apertura, Cierre, Barco, Emergencia, Mantención, Observación, Falla
    private String descripcion;
    private String origen;        // Maqueta o Manual
    private long fecha;           // milisegundos
    private boolean revisado;

    public Evento(long id, String tipo, String descripcion, String origen, long fecha, boolean revisado) {
        this.id = id;
        this.tipo = tipo;
        this.descripcion = descripcion;
        this.origen = origen;
        this.fecha = fecha;
        this.revisado = revisado;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getTipo() { return tipo; }
    public void setTipo(String tipo) { this.tipo = tipo; }

    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }

    public String getOrigen() { return origen; }
    public void setOrigen(String origen) { this.origen = origen; }

    public long getFecha() { return fecha; }
    public void setFecha(long fecha) { this.fecha = fecha; }

    public boolean isRevisado() { return revisado; }
    public void setRevisado(boolean revisado) { this.revisado = revisado; }
}
