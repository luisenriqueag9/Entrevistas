package com.examen.entrevistas;

import android.Manifest;
import android.app.DatePickerDialog;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import com.bumptech.glide.Glide;
import com.examen.entrevistas.model.Entrevista;
import com.google.firebase.firestore.Blob;
import com.google.firebase.firestore.FirebaseFirestore;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Map;

public class NewEditInterviewActivity extends AppCompatActivity {

    // UI
    private ImageView imgPreview;
    private Button btnElegirImagen, btnTomarFoto, btnFecha, btnGrabar, btnDetener, btnGuardar;
    private EditText etIdOrden, etDescripcion, etPeriodista;
    private TextView tvFecha, tvTimer;

    // Estado
    private Uri imagenUri = null;
    private Uri cameraImageUri = null;
    private String audioLocalPath = null;
    private long fechaMillis = 0L;
    private MediaRecorder recorder;

    // Timer grabación
    private long recordStartMs = 0L;
    private final android.os.Handler timerHandler = new android.os.Handler();
    private final Runnable timerTick = new Runnable() {
        @Override public void run() {
            if (recordStartMs > 0) {
                long el = System.currentTimeMillis() - recordStartMs;
                int sec = (int) (el / 1000);
                int mm = sec / 60, ss = sec % 60;
                tvTimer.setText(String.format("%02d:%02d", mm, ss));
                timerHandler.postDelayed(this, 500);
            }
        }
    };

    // Modo edición
    private String editingDocId = null;
    private Blob originalImageBlob = null;
    private Blob originalAudioBlob = null;

    // Launchers
    private final ActivityResultLauncher<String> pickImage =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    imagenUri = uri;
                    Glide.with(this).load(uri).into(imgPreview);
                }
            });

    private final ActivityResultLauncher<Uri> takePhoto =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (success && cameraImageUri != null) {
                    imagenUri = cameraImageUri;
                    Glide.with(this).load(imagenUri).into(imgPreview);
                } else {
                    Toast.makeText(this, "No se tomó la foto", Toast.LENGTH_SHORT).show();
                }
            });

    private final ActivityResultLauncher<String> requestMicPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) iniciarGrabacion();
                else Toast.makeText(this, "Se requiere permiso de micrófono", Toast.LENGTH_SHORT).show();
            });

    private final ActivityResultLauncher<String> requestCameraPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) abrirCamara();
                else Toast.makeText(this, "Permiso de cámara denegado", Toast.LENGTH_SHORT).show();
            });

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_new_edit_interview);

        // UI refs
        imgPreview = findViewById(R.id.imgPreview);
        btnElegirImagen = findViewById(R.id.btnElegirImagen);
        btnTomarFoto = findViewById(R.id.btnTomarFoto);
        etIdOrden = findViewById(R.id.etIdOrden);
        etDescripcion = findViewById(R.id.etDescripcion);
        etPeriodista = findViewById(R.id.etPeriodista);
        btnFecha = findViewById(R.id.btnFecha);
        tvFecha = findViewById(R.id.tvFecha);
        tvTimer = findViewById(R.id.tvTimer);
        btnGrabar = findViewById(R.id.btnGrabar);
        btnDetener = findViewById(R.id.btnDetener);
        btnGuardar = findViewById(R.id.btnGuardar);

        // Imagen: galería / cámara
        btnElegirImagen.setOnClickListener(v -> pickImage.launch("image/*"));
        btnTomarFoto.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
                    ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                            != PackageManager.PERMISSION_GRANTED) {
                requestCameraPermission.launch(Manifest.permission.CAMERA);
            } else abrirCamara();
        });

        // Fecha
        btnFecha.setOnClickListener(v -> {
            Calendar c = Calendar.getInstance();
            DatePickerDialog dp = new DatePickerDialog(this, (view, y, m, d) -> {
                Calendar sel = Calendar.getInstance();
                sel.set(y, m, d, 0, 0, 0);
                fechaMillis = sel.getTimeInMillis();
                tvFecha.setText(String.format("%02d/%02d/%04d", d, (m + 1), y));
            }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
            dp.show();
        });

        // Audio
        btnGrabar.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
                    ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                            != PackageManager.PERMISSION_GRANTED) {
                requestMicPermission.launch(Manifest.permission.RECORD_AUDIO);
            } else iniciarGrabacion();
        });
        btnDetener.setOnClickListener(v -> detenerGrabacion());

        // Guardar
        btnGuardar.setOnClickListener(v -> guardarTodo());

        // ¿Editar?
        editingDocId = getIntent().getStringExtra("docId");
        if (editingDocId != null) {
            btnGuardar.setText("Actualizar");
            cargarParaEditar(editingDocId);
        }
    }

    private void cargarParaEditar(String docId) {
        FirebaseFirestore.getInstance()
                .collection("entrevistas")
                .document(docId)
                .get()
                .addOnSuccessListener(d -> {
                    Entrevista e = d.toObject(Entrevista.class);
                    if (e == null) return;

                    etIdOrden.setText(String.valueOf(e.getIdOrden()));
                    etDescripcion.setText(e.getDescripcion());
                    etPeriodista.setText(e.getPeriodista());
                    fechaMillis = e.getFecha();
                    Calendar cal = Calendar.getInstance();
                    cal.setTimeInMillis(fechaMillis);
                    tvFecha.setText(String.format("%02d/%02d/%04d",
                            cal.get(Calendar.DAY_OF_MONTH),
                            cal.get(Calendar.MONTH) + 1,
                            cal.get(Calendar.YEAR)));

                    originalImageBlob = e.getImagenBlob();
                    originalAudioBlob = e.getAudioBlob();

                    if (originalImageBlob != null) {
                        Glide.with(this).load(originalImageBlob.toBytes()).into(imgPreview);
                    }
                })
                .addOnFailureListener(err ->
                        Toast.makeText(this, "Error al cargar: " + err.getMessage(), Toast.LENGTH_LONG).show()
                );
    }

    private void abrirCamara() {
        try {
            File dir = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
            if (dir == null) { Toast.makeText(this, "Sin acceso a Pictures", Toast.LENGTH_SHORT).show(); return; }
            File photo = File.createTempFile("foto_", ".jpg", dir);
            cameraImageUri = FileProvider.getUriForFile(this, getPackageName()+".fileprovider", photo);
            takePhoto.launch(cameraImageUri);
        } catch (IOException e) {
            Toast.makeText(this, "No se pudo crear archivo de foto", Toast.LENGTH_LONG).show();
        }
    }

    private void iniciarGrabacion() {
        try {
            // Usamos 3GP/AMR-NB por compatibilidad y tamaño
            File out = new File(getExternalCacheDir(), "audio_" + System.currentTimeMillis() + ".3gp");
            audioLocalPath = out.getAbsolutePath();

            recorder = new MediaRecorder();
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            recorder.setOutputFormat(MediaRecorder.OutputFormat.THREE_GPP);
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB);
            recorder.setOutputFile(audioLocalPath);
            recorder.prepare();
            recorder.start();

            recordStartMs = System.currentTimeMillis();
            timerHandler.post(timerTick);

            Toast.makeText(this, "Grabando…", Toast.LENGTH_SHORT).show();
        } catch (IOException e) {
            Toast.makeText(this, "No se pudo iniciar la grabación", Toast.LENGTH_LONG).show();
        }
    }

    private void detenerGrabacion() {
        try {
            if (recorder != null) {
                recorder.stop();
                recorder.release();
                recorder = null;
                Toast.makeText(this, "Grabación guardada", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception ignored) {}
        recordStartMs = 0L;
        timerHandler.removeCallbacks(timerTick);
        if (tvTimer != null) tvTimer.setText("00:00");
    }

    private void guardarTodo() {
        // por si el usuario olvidó detener
        if (recorder != null) detenerGrabacion();

        String sIdOrden = etIdOrden.getText().toString().trim();
        String desc = etDescripcion.getText().toString().trim();
        String per = etPeriodista.getText().toString().trim();

        if (sIdOrden.isEmpty() || desc.isEmpty() || per.isEmpty() || fechaMillis == 0L) {
            Toast.makeText(this, "Completa IdOrden, Descripción, Periodista y Fecha", Toast.LENGTH_SHORT).show();
            return;
        }

        int idOrden;
        try { idOrden = Integer.parseInt(sIdOrden); }
        catch (NumberFormatException e) {
            Toast.makeText(this, "IdOrden debe ser número", Toast.LENGTH_SHORT).show();
            return;
        }

        btnGuardar.setEnabled(false);
        btnGuardar.setText(editingDocId == null ? "Guardando…" : "Actualizando…");

        // Preparar blobs finales
        Blob imgBlob = originalImageBlob; // por defecto conservamos
        Blob audBlob = originalAudioBlob;

        try {
            if (imagenUri != null) {
                byte[] imgBytes = loadAndCompressImage(imagenUri, 1024, 80);
                imgBlob = Blob.fromBytes(imgBytes);
            }
        } catch (Exception e) {
            Toast.makeText(this, "No se pudo procesar la imagen", Toast.LENGTH_LONG).show();
        }

        try {
            if (audioLocalPath != null) {
                byte[] audioBytes = readAllBytes(new File(audioLocalPath));
                audBlob = Blob.fromBytes(audioBytes);
            }
        } catch (Exception e) {
            Toast.makeText(this, "No se pudo leer el audio", Toast.LENGTH_LONG).show();
        }

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        String docId = (editingDocId != null) ? editingDocId : db.collection("entrevistas").document().getId();

        Map<String, Object> entrevista = new HashMap<>();
        entrevista.put("idOrden", idOrden);
        entrevista.put("descripcion", desc);
        entrevista.put("periodista", per);
        entrevista.put("fecha", fechaMillis);
        entrevista.put("imagenBlob", imgBlob);
        entrevista.put("audioBlob", audBlob);

        db.collection("entrevistas").document(docId).set(entrevista)
                .addOnSuccessListener((Void v) -> {
                    Toast.makeText(
                            NewEditInterviewActivity.this,
                            (editingDocId == null ? "Entrevista guardada" : "Entrevista actualizada"),
                            Toast.LENGTH_SHORT
                    ).show();
                    finish();
                })
                .addOnFailureListener(e -> {
                    btnGuardar.setEnabled(true);
                    btnGuardar.setText("Guardar");
                    Toast.makeText(NewEditInterviewActivity.this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });

    }

    // Utilidades

    private byte[] loadAndCompressImage(Uri uri, int maxSize, int quality) throws IOException {
        InputStream is = getContentResolver().openInputStream(uri);
        Bitmap bmp = BitmapFactory.decodeStream(is);
        if (is != null) is.close();
        if (bmp == null) throw new IOException("bitmap nulo");

        int w = bmp.getWidth(), h = bmp.getHeight();
        float scale = Math.min(1f, (float) maxSize / Math.max(w, h));
        if (scale < 1f) {
            w = Math.round(w * scale);
            h = Math.round(h * scale);
            bmp = Bitmap.createScaledBitmap(bmp, w, h, true);
        }

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        bmp.compress(Bitmap.CompressFormat.JPEG, quality, bos);
        return bos.toByteArray();
    }

    private byte[] readAllBytes(File file) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        try (InputStream in = new FileInputStream(file)) {
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
        }
        return bos.toByteArray();
    }

    @Override
    protected void onDestroy() {
        timerHandler.removeCallbacks(timerTick);
        if (recorder != null) {
            try { recorder.release(); } catch (Exception ignored) {}
            recorder = null;
        }
        super.onDestroy();
    }
}
