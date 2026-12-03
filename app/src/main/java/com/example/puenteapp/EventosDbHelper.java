package com.example.puenteapp;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

/** Base de datos local SQLite con el historial de eventos del puente. */
public class EventosDbHelper extends SQLiteOpenHelper {

    public static final String DB_NOMBRE = "puente_local.db";
    public static final int DB_VERSION = 1;

    public static final String TABLA = "eventos";
    public static final String COL_ID = "id";
    public static final String COL_TIPO = "tipo";
    public static final String COL_DESCRIPCION = "descripcion";
    public static final String COL_ORIGEN = "origen";
    public static final String COL_FECHA = "fecha";
    public static final String COL_REVISADO = "revisado";

    public EventosDbHelper(Context context) {
        super(context, DB_NOMBRE, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLA + " ("
                + COL_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_TIPO + " TEXT NOT NULL, "
                + COL_DESCRIPCION + " TEXT NOT NULL CHECK (length(" + COL_DESCRIPCION + ") >= 3), "
                + COL_ORIGEN + " TEXT NOT NULL, "
                + COL_FECHA + " INTEGER NOT NULL, "
                + COL_REVISADO + " INTEGER NOT NULL DEFAULT 0)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLA);
        onCreate(db);
    }
}
