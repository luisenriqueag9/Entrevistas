package com.examen.entrevistas.adapters;

import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.examen.entrevistas.PlayerActivity;
import com.examen.entrevistas.R;
import com.examen.entrevistas.model.Entrevista;
import com.google.firebase.firestore.Blob;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class EntrevistaAdapter extends RecyclerView.Adapter<EntrevistaAdapter.VH> {

    // Listener para acciones sobre el ítem
    public interface OnItemAction {
        void onDelete(Entrevista e);
        void onEdit(Entrevista e); // para usar luego
    }

    private OnItemAction listener;
    public void setOnItemAction(OnItemAction l) { this.listener = l; }

    private final Context ctx;
    private final List<Entrevista> data = new ArrayList<>();

    public EntrevistaAdapter(Context ctx) { this.ctx = ctx; }

    public void submit(List<Entrevista> list) {
        data.clear();
        if (list != null) data.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_entrevista, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Entrevista e = data.get(position);

        h.tvDescripcion.setText(e.getDescripcion());
        h.tvPeriodista.setText(e.getPeriodista());

        String f = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
                .format(new Date(e.getFecha()));
        h.tvFecha.setText(f);

        // Imagen desde BLOB
        Blob imgBlob = e.getImagenBlob();
        if (imgBlob != null) {
            Glide.with(ctx).load(imgBlob.toBytes()).into(h.img);
        } else {
            h.img.setImageResource(android.R.drawable.ic_menu_report_image);
        }

        // Tap: abrir reproductor si hay audio
        h.itemView.setOnClickListener(v -> {
            if (e.getAudioBlob() == null) return;
            Intent i = new Intent(ctx, PlayerActivity.class);
            i.putExtra("docId", e.getId());
            i.putExtra("titulo", e.getDescripcion());
            ctx.startActivity(i);
        });

        // Long press: pedir eliminación
        h.itemView.setOnLongClickListener(v -> {
            if (listener != null) listener.onDelete(e);
            return true;
        });
    }

    @Override public int getItemCount() { return data.size(); }

    static class VH extends RecyclerView.ViewHolder {
        ImageView img;
        TextView tvDescripcion, tvPeriodista, tvFecha;
        VH(@NonNull View itemView) {
            super(itemView);
            img = itemView.findViewById(R.id.img);
            tvDescripcion = itemView.findViewById(R.id.tvDescripcion);
            tvPeriodista = itemView.findViewById(R.id.tvPeriodista);
            tvFecha = itemView.findViewById(R.id.tvFecha);
        }
    }
}
