package com.example.puenteapp;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Adaptador del RecyclerView del historial (cada evento en una CardView). */
public class EventoAdapter extends RecyclerView.Adapter<EventoAdapter.ViewHolder> {

    public interface Listener {
        void onMarcarRevisado(Evento evento, boolean revisado);
        void onEditar(Evento evento);
        void onEliminar(Evento evento);
    }

    private static final SimpleDateFormat FORMATO =
            new SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.forLanguageTag("es-CL"));

    private final List<Evento> eventos;
    private final Listener listener;

    public EventoAdapter(List<Evento> eventos, Listener listener) {
        this.eventos = eventos;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View vista = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_evento, parent, false);
        return new ViewHolder(vista);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Evento evento = eventos.get(position);
        holder.tvTipo.setText(iconoDe(evento.getTipo()) + "  " + evento.getTipo());
        holder.tvDescripcion.setText(evento.getDescripcion());
        holder.tvDetalle.setText(FORMATO.format(new Date(evento.getFecha())) + "  ·  " + evento.getOrigen());

        holder.cbRevisado.setOnCheckedChangeListener(null);
        holder.cbRevisado.setChecked(evento.isRevisado());
        holder.cbRevisado.setOnCheckedChangeListener((b, marcado) -> listener.onMarcarRevisado(evento, marcado));

        holder.itemView.setOnClickListener(v -> listener.onEditar(evento));
        holder.btnEliminar.setOnClickListener(v -> listener.onEliminar(evento));
    }

    @Override
    public int getItemCount() {
        return eventos.size();
    }

    static String iconoDe(String tipo) {
        switch (tipo) {
            case "Apertura": return "⬆";
            case "Cierre": return "⬇";
            case "Barco": return "⛵";
            case "Emergencia": return "⚠";
            case "Botón": return "🔘";
            case "Mantención": return "🔧";
            case "Falla": return "❌";
            default: return "📝";
        }
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvTipo, tvDescripcion, tvDetalle;
        final CheckBox cbRevisado;
        final ImageButton btnEliminar;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTipo = itemView.findViewById(R.id.tvEventoTipo);
            tvDescripcion = itemView.findViewById(R.id.tvEventoDescripcion);
            tvDetalle = itemView.findViewById(R.id.tvEventoDetalle);
            cbRevisado = itemView.findViewById(R.id.cbEventoRevisado);
            btnEliminar = itemView.findViewById(R.id.btnEventoEliminar);
        }
    }
}
