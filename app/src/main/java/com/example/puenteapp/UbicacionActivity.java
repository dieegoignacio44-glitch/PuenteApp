package com.example.puenteapp;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Looper;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase;
import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.util.MapTileIndex;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Ubicación de la maqueta: el operador marca con GPS dónde está instalada (ej. el stand de la feria),
 * la ve en el mapa y calcula su distancia. Incluye Intents implícitos: Maps, llamar y web.
 */
public class UbicacionActivity extends AppCompatActivity {

    private static final String PREFS = "ubicacion_maqueta";
    private static final double LAT_DEFECTO = -33.4489;     // Santiago, hasta que se marque
    private static final double LON_DEFECTO = -70.6693;
    private static final String TELEFONO_ENCARGADO = "+56912345678";   // número de ejemplo
    private static final String URL_SIMULADOR = "https://wokwi.com";

    private static final int REQ_UBICACION = 100;

    private MapView mapa;
    private Marker marcadorMaqueta, marcadorUsuario;
    private TextView tvMaqueta, tvLatitud, tvLongitud, tvDistancia;

    private double maquetaLat, maquetaLon;
    private boolean maquetaMarcada;
    private Location ultimaUbicacion;

    private LocationManager locationManager;
    private LocationListener locationListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // osmdroid: configuración e identificación antes de inflar el mapa
        Configuration.getInstance().load(getApplicationContext(),
                getSharedPreferences("osmdroid", MODE_PRIVATE));
        Configuration.getInstance().setUserAgentValue("PuenteApp/1.0 (proyecto academico Android)");

        setContentView(R.layout.activity_ubicacion);

        tvMaqueta = findViewById(R.id.tvMaquetaCoords);
        tvLatitud = findViewById(R.id.tvLatitud);
        tvLongitud = findViewById(R.id.tvLongitud);
        tvDistancia = findViewById(R.id.tvDistancia);
        Button btnUbicacion = findViewById(R.id.btnUbicacion);
        Button btnMarcar = findViewById(R.id.btnMarcarMaqueta);
        Button btnMaps = findViewById(R.id.btnAbrirMaps);
        Button btnLlamar = findViewById(R.id.btnLlamar);
        Button btnWeb = findViewById(R.id.btnWeb);

        cargarUbicacionMaqueta();
        configurarMapa();

        if (!RedUtil.hayConexion(this)) {
            Toast.makeText(this, "Sin conexión: el mapa puede no cargar.", Toast.LENGTH_LONG).show();
        }

        btnUbicacion.setOnClickListener(v -> obtenerUbicacion());
        btnMarcar.setOnClickListener(v -> marcarMaquetaAqui());

        // ---------- Intents implícitos ----------
        btnMaps.setOnClickListener(v -> {
            String geo = "geo:" + maquetaLat + "," + maquetaLon
                    + "?q=" + maquetaLat + "," + maquetaLon + "(" + Uri.encode("Maqueta puente levadizo") + ")";
            abrir(new Intent(Intent.ACTION_VIEW, Uri.parse(geo)));
        });
        btnLlamar.setOnClickListener(v ->
                abrir(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + TELEFONO_ENCARGADO))));
        btnWeb.setOnClickListener(v ->
                abrir(new Intent(Intent.ACTION_VIEW, Uri.parse(URL_SIMULADOR))));
    }

    // ---------- Ubicación de la maqueta (SharedPreferences) ----------
    private void cargarUbicacionMaqueta() {
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        maquetaMarcada = prefs.contains("lat");
        maquetaLat = Double.longBitsToDouble(prefs.getLong("lat", Double.doubleToLongBits(LAT_DEFECTO)));
        maquetaLon = Double.longBitsToDouble(prefs.getLong("lon", Double.doubleToLongBits(LON_DEFECTO)));
        mostrarCoordsMaqueta();
    }

    private void mostrarCoordsMaqueta() {
        tvMaqueta.setText(maquetaMarcada
                ? String.format(Locale.US, "%.5f, %.5f", maquetaLat, maquetaLon)
                : "Sin marcar (se muestra Santiago)");
    }

    private void marcarMaquetaAqui() {
        if (ultimaUbicacion == null) {
            Toast.makeText(this, "Primero toca «Obtener mi ubicación»", Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Marcar la maqueta aquí")
                .setMessage("¿Guardar tu ubicación actual como el lugar donde está la maqueta?")
                .setPositiveButton("Guardar", (d, w) -> {
                    maquetaLat = ultimaUbicacion.getLatitude();
                    maquetaLon = ultimaUbicacion.getLongitude();
                    maquetaMarcada = true;
                    getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                            .putLong("lat", Double.doubleToLongBits(maquetaLat))
                            .putLong("lon", Double.doubleToLongBits(maquetaLon))
                            .apply();
                    mostrarCoordsMaqueta();
                    marcadorMaqueta.setPosition(new GeoPoint(maquetaLat, maquetaLon));
                    mostrarUbicacion(ultimaUbicacion);
                    Toast.makeText(this, "Ubicación de la maqueta guardada", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    // ---------- Mapa ----------
    private void configurarMapa() {
        mapa = findViewById(R.id.mapa);
        // Mapa de calles de Esri (no necesita API key). Su URL usa el orden zoom/y/x.
        mapa.setTileSource(new OnlineTileSourceBase("EsriCalles", 0, 19, 256, "",
                new String[]{"https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/"},
                "Esri, HERE, Garmin, OpenStreetMap contributors") {
            @Override
            public String getTileURLString(long indice) {
                return getBaseUrl() + MapTileIndex.getZoom(indice) + "/"
                        + MapTileIndex.getY(indice) + "/" + MapTileIndex.getX(indice);
            }
        });
        mapa.setMultiTouchControls(true);

        GeoPoint punto = new GeoPoint(maquetaLat, maquetaLon);
        mapa.getController().setZoom(maquetaMarcada ? 17.0 : 12.0);
        mapa.getController().setCenter(punto);

        marcadorMaqueta = new Marker(mapa);
        marcadorMaqueta.setPosition(punto);
        marcadorMaqueta.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        marcadorMaqueta.setTitle("Maqueta del puente levadizo");
        mapa.getOverlays().add(marcadorMaqueta);
    }

    private void abrir(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "No hay una app instalada para esta acción", Toast.LENGTH_SHORT).show();
        }
    }

    // ---------- GPS y permisos ----------
    private boolean tienePermiso() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void obtenerUbicacion() {
        if (tienePermiso()) {
            iniciarLocalizacion();
        } else {
            ActivityCompat.requestPermissions(this, new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_UBICACION);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQ_UBICACION) return;

        if (tienePermiso()) {
            iniciarLocalizacion();
        } else {
            tvDistancia.setText("Permiso denegado");
            Toast.makeText(this, "Sin permiso de ubicación no podemos calcular la distancia a la maqueta.",
                    Toast.LENGTH_LONG).show();
        }
    }

    @SuppressLint("MissingPermission")
    private void iniciarLocalizacion() {
        locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);
        if (locationManager == null) return;

        boolean gps = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER);
        boolean red = locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER);
        if (!gps && !red) {
            Toast.makeText(this, "Activa la ubicación (GPS) del celular", Toast.LENGTH_LONG).show();
            return;
        }

        tvDistancia.setText("Buscando ubicación...");

        Location ultima = null;
        if (gps) ultima = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER);
        if (ultima == null && red) ultima = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
        if (ultima != null) mostrarUbicacion(ultima);

        detenerLocalizacion();
        locationListener = new LocationListener() {
            @Override
            public void onLocationChanged(@NonNull Location location) {
                mostrarUbicacion(location);
                detenerLocalizacion();
            }

            @Override
            public void onStatusChanged(String provider, int status, Bundle extras) {
            }

            @Override
            public void onProviderEnabled(@NonNull String provider) {
            }

            @Override
            public void onProviderDisabled(@NonNull String provider) {
            }
        };
        if (gps) {
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 0, 0,
                    locationListener, Looper.getMainLooper());
        }
        if (red) {
            locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 0, 0,
                    locationListener, Looper.getMainLooper());
        }
    }

    private void detenerLocalizacion() {
        if (locationManager != null && locationListener != null) {
            locationManager.removeUpdates(locationListener);
            locationListener = null;
        }
    }

    private void mostrarUbicacion(Location location) {
        ultimaUbicacion = location;
        double lat = location.getLatitude();
        double lon = location.getLongitude();

        tvLatitud.setText(String.format(Locale.US, "%.6f", lat));
        tvLongitud.setText(String.format(Locale.US, "%.6f", lon));

        float[] resultado = new float[1];
        Location.distanceBetween(lat, lon, maquetaLat, maquetaLon, resultado);
        float metros = resultado[0];
        tvDistancia.setText(metros < 1000
                ? String.format(Locale.US, "%.0f m", metros)
                : String.format(Locale.US, "%.1f km", metros / 1000f));

        GeoPoint usuario = new GeoPoint(lat, lon);
        if (marcadorUsuario == null) {
            marcadorUsuario = new Marker(mapa);
            marcadorUsuario.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            marcadorUsuario.setTitle("Estás aquí");
            mapa.getOverlays().add(marcadorUsuario);
        }
        marcadorUsuario.setPosition(usuario);

        if (metros < 50) {
            // Muy cerca: basta con centrar
            mapa.getController().setZoom(18.0);
            mapa.getController().animateTo(usuario);
        } else {
            List<GeoPoint> puntos = new ArrayList<>();
            puntos.add(usuario);
            puntos.add(new GeoPoint(maquetaLat, maquetaLon));
            mapa.zoomToBoundingBox(BoundingBox.fromGeoPoints(puntos), true, 120);
        }
        mapa.invalidate();
    }

    // ---------- Ciclo de vida ----------
    @Override
    protected void onResume() {
        super.onResume();
        mapa.onResume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        mapa.onPause();
        detenerLocalizacion();
    }
}
