package com.examen.entrevistas;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        Button btnNueva = findViewById(R.id.btnNueva);
        Button btnLista = findViewById(R.id.btnLista);

        btnNueva.setOnClickListener(v ->
                startActivity(new Intent(this, NewEditInterviewActivity.class)));

        btnLista.setOnClickListener(v ->
                startActivity(new Intent(this, ListInterviewsActivity.class)));
    }
}
