package com.example.puenteapp;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.RatingBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Adaptador del RecyclerView de incidencias (cada una en una CardView). */
public class IncidenciaAdapter extends RecyclerView.Adapter<IncidenciaAdapter.ViewHolder> {

    public interface OnIncidenciaClick {
        void onClick(Incidencia incidencia);
    }

    private static final SimpleDateFormat FORMATO =
            new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.forLanguageTag("es-CL"));

    private final List<Incidencia> incidencias;
    private final OnIncidenciaClick listener;

    public IncidenciaAdapter(List<Incidencia> incidencias, OnIncidenciaClick listener) {
        this.incidencias = incidencias;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View vista = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_incidencia, parent, false);
        return new ViewHolder(vista);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Incidencia inc = incidencias.get(position);
        holder.tvTitulo.setText(inc.getTitulo());
        holder.tvComponente.setText(inc.getComponente() + "  ·  " + FORMATO.format(new Date(inc.getFecha())));
        holder.tvEstado.setText(inc.isResuelta() ? "✔ Resuelta" : "● Pendiente");
        holder.tvEstado.setTextColor(inc.isResuelta() ? 0xFF2E7D32 : 0xFFE65100);
        holder.rbGravedad.setRating((float) inc.getGravedad());
        holder.itemView.setOnClickListener(v -> listener.onClick(inc));
    }

    @Override
    public int getItemCount() {
        return incidencias.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvTitulo, tvComponente, tvEstado;
        final RatingBar rbGravedad;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTitulo = itemView.findViewById(R.id.tvIncTitulo);
            tvComponente = itemView.findViewById(R.id.tvIncComponente);
            tvEstado = itemView.findViewById(R.id.tvIncEstado);
            rbGravedad = itemView.findViewById(R.id.rbIncGravedad);
        }
    }
}
