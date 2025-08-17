package com.examen.entrevistas;

import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.firestore.Blob;
import com.google.firebase.firestore.FirebaseFirestore;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

public class PlayerActivity extends AppCompatActivity {

    private MediaPlayer player;
    private Button btnPlayPause;
    private SeekBar seekBar;
    private final Handler handler = new Handler();
    private boolean userSeeking = false;

    private final Runnable updater = new Runnable() {
        @Override public void run() {
            if (player != null && player.isPlaying() && !userSeeking) {
                seekBar.setProgress(player.getCurrentPosition());
            }
            handler.postDelayed(this, 500);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_player);

        TextView tvTitulo = findViewById(R.id.tvTitulo);
        btnPlayPause = findViewById(R.id.btnPlayPause);
        seekBar = findViewById(R.id.seekBar);

        String titulo = getIntent().getStringExtra("titulo");
        if (titulo != null) tvTitulo.setText(titulo);

        String docId = getIntent().getStringExtra("docId");
        if (docId == null || docId.isEmpty()) {
            Toast.makeText(this, "Sin referencia de audio", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        // Cargar BLOB desde Firestore y reproducir
        FirebaseFirestore.getInstance()
                .collection("entrevistas")
                .document(docId)
                .get()
                .addOnSuccessListener(doc -> {
                    Blob blob = doc.getBlob("audioBlob");
                    if (blob == null) {
                        Toast.makeText(this, "No hay audio para reproducir", Toast.LENGTH_LONG).show();
                        finish();
                        return;
                    }
                    try {
                        byte[] bytes = blob.toBytes();
                        Toast.makeText(this, "Audio bytes: " + bytes.length, Toast.LENGTH_SHORT).show(); // diagnóstico

                        // Escribir a archivo temporal .3gp (AMR-NB)
                        File out = new File(getCacheDir(), "play_" + docId + ".3gp");
                        try (FileOutputStream fos = new FileOutputStream(out)) {
                            fos.write(bytes);
                        }
                        prepararYReproducir(out.getAbsolutePath());
                    } catch (IOException e) {
                        Toast.makeText(this, "Error preparando audio", Toast.LENGTH_LONG).show();
                        finish();
                    }
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    finish();
                });

        btnPlayPause.setOnClickListener(v -> {
            if (player == null) return;
            if (player.isPlaying()) {
                player.pause();
                btnPlayPause.setText("Play");
            } else {
                player.start();
                btnPlayPause.setText("Pausar");
            }
        });

        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {}
            @Override public void onStartTrackingTouch(SeekBar seekBar) { userSeeking = true; }
            @Override public void onStopTrackingTouch(SeekBar seekBar) {
                userSeeking = false;
                if (player != null) player.seekTo(seekBar.getProgress());
            }
        });
    }

    private void prepararYReproducir(String path) throws IOException {
        player = new MediaPlayer();
        player.setAudioAttributes(new AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .build());

        player.setDataSource(path);
        player.setOnPreparedListener(mp -> {
            int dur = mp.getDuration();
            Toast.makeText(this, "Duración: " + (dur / 1000) + "s", Toast.LENGTH_SHORT).show(); // diagnóstico
            seekBar.setMax(dur);
            mp.start();
            btnPlayPause.setText("Pausar");
            handler.post(updater);
        });
        player.setOnCompletionListener(mp -> {
            btnPlayPause.setText("Play");
            seekBar.setProgress(seekBar.getMax());
        });
        player.setOnErrorListener((mp, what, extra) -> {
            Toast.makeText(this, "Error de reproducción", Toast.LENGTH_LONG).show();
            return true;
        });
        player.prepareAsync();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(updater);
        if (player != null) {
            try { player.release(); } catch (Exception ignored) {}
            player = null;
        }
        super.onDestroy();
    }
}
