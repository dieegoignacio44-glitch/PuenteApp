package com.example.puenteapp;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.util.ArrayList;
import java.util.List;

/**
 * CRUD del historial en SQLite. Sus métodos acceden al disco,
 * por eso las Activities los llaman en un hilo en segundo plano (ExecutorService).
 */
public class EventoRepositorio {

    private final EventosDbHelper helper;

    public EventoRepositorio(Context context) {
        helper = new EventosDbHelper(context.getApplicationContext());
    }

    // CREATE
    public long insertar(Evento evento) {
        SQLiteDatabase db = helper.getWritableDatabase();
        return db.insertOrThrow(EventosDbHelper.TABLA, null, aValores(evento));
    }

    // READ (tipo = null trae todos)
    public List<Evento> obtener(String tipo) {
        List<Evento> lista = new ArrayList<>();
        SQLiteDatabase db = helper.getReadableDatabase();
        String where = (tipo == null) ? null : EventosDbHelper.COL_TIPO + " = ?";
        String[] args = (tipo == null) ? null : new String[]{tipo};
        String orden = EventosDbHelper.COL_FECHA + " DESC";
        try (Cursor c = db.query(EventosDbHelper.TABLA, null, where, args, null, null, orden, "300")) {
            while (c.moveToNext()) {
                lista.add(new Evento(
                        c.getLong(c.getColumnIndexOrThrow(EventosDbHelper.COL_ID)),
                        c.getString(c.getColumnIndexOrThrow(EventosDbHelper.COL_TIPO)),
                        c.getString(c.getColumnIndexOrThrow(EventosDbHelper.COL_DESCRIPCION)),
                        c.getString(c.getColumnIndexOrThrow(EventosDbHelper.COL_ORIGEN)),
                        c.getLong(c.getColumnIndexOrThrow(EventosDbHelper.COL_FECHA)),
                        c.getInt(c.getColumnIndexOrThrow(EventosDbHelper.COL_REVISADO)) == 1));
            }
        }
        return lista;
    }

    // UPDATE
    public int actualizar(Evento evento) {
        SQLiteDatabase db = helper.getWritableDatabase();
        return db.update(EventosDbHelper.TABLA, aValores(evento),
                EventosDbHelper.COL_ID + " = ?", new String[]{String.valueOf(evento.getId())});
    }

    // DELETE
    public int eliminar(long id) {
        SQLiteDatabase db = helper.getWritableDatabase();
        return db.delete(EventosDbHelper.TABLA,
                EventosDbHelper.COL_ID + " = ?", new String[]{String.valueOf(id)});
    }

    public void cerrar() {
        helper.close();
    }

    private ContentValues aValores(Evento e) {
        ContentValues v = new ContentValues();
        v.put(EventosDbHelper.COL_TIPO, e.getTipo());
        v.put(EventosDbHelper.COL_DESCRIPCION, e.getDescripcion());
        v.put(EventosDbHelper.COL_ORIGEN, e.getOrigen());
        v.put(EventosDbHelper.COL_FECHA, e.getFecha());
        v.put(EventosDbHelper.COL_REVISADO, e.isRevisado() ? 1 : 0);
        return v;
    }
}
