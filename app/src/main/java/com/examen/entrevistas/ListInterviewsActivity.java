package com.examen.entrevistas;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.examen.entrevistas.adapters.EntrevistaAdapter;
import com.examen.entrevistas.model.Entrevista;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.List;

public class ListInterviewsActivity extends AppCompatActivity {

    private RecyclerView recycler;
    private EntrevistaAdapter adapter;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_list_interviews);

        recycler = findViewById(R.id.recycler);
        recycler.setLayoutManager(new LinearLayoutManager(this));
        adapter = new EntrevistaAdapter(this);
        recycler.setAdapter(adapter);

        // Acciones desde el adapter
        adapter.setOnItemAction(new EntrevistaAdapter.OnItemAction() {
            @Override public void onDelete(Entrevista e) {
                // ahora mostramos opciones Editar/Eliminar en un solo diálogo
                mostrarAcciones(e);
            }
            @Override public void onEdit(Entrevista e) {
                // no lo usa el adapter en esta versión
            }
        });

        cargar();
    }

    @Override
    protected void onResume() {
        super.onResume();
        cargar(); // al volver de editar, refresca
    }

    private void cargar() {
        FirebaseFirestore.getInstance()
                .collection("entrevistas")
                .orderBy("fecha", Query.Direction.DESCENDING)
                .get()
                .addOnSuccessListener(snap -> {
                    List<Entrevista> list = new ArrayList<>();
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        Entrevista e = d.toObject(Entrevista.class);
                        if (e != null) {
                            e.setId(d.getId());
                            list.add(e);
                        }
                    }
                    adapter.submit(list);
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show()
                );
    }

    private void mostrarAcciones(Entrevista e) {
        final CharSequence[] opciones = {"Editar", "Eliminar", "Cancelar"};
        new AlertDialog.Builder(this)
                .setTitle(e.getDescripcion())
                .setItems(opciones, (dialog, which) -> {
                    if (which == 0) { // Editar
                        Intent i = new Intent(this, NewEditInterviewActivity.class);
                        i.putExtra("docId", e.getId());
                        startActivity(i);
                    } else if (which == 1) { // Eliminar
                        confirmarEliminar(e);
                    } // Cancelar no hace nada
                })
                .show();
    }

    private void confirmarEliminar(Entrevista e) {
        new AlertDialog.Builder(this)
                .setTitle("Eliminar entrevista")
                .setMessage("¿Deseas eliminar esta entrevista?")
                .setPositiveButton("Sí", (d, w) -> eliminar(e))
                .setNegativeButton("No", null)
                .show();
    }

    private void eliminar(Entrevista e) {
        FirebaseFirestore.getInstance()
                .collection("entrevistas")
                .document(e.getId())
                .delete()
                .addOnSuccessListener(v -> {
                    Toast.makeText(this, "Entrevista eliminada", Toast.LENGTH_SHORT).show();
                    cargar();
                })
                .addOnFailureListener(err ->
                        Toast.makeText(this, "Error: " + err.getMessage(), Toast.LENGTH_LONG).show()
                );
    }
}
