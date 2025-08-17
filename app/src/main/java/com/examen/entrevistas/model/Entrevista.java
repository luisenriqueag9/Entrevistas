package com.examen.entrevistas.model;

import com.google.firebase.firestore.Blob;

public class Entrevista {
    private String id;
    private int idOrden;
    private String descripcion;
    private String periodista;
    private long fecha;
    private Blob imagenBlob; // imagen como bytes
    private Blob audioBlob;  // audio como bytes

    public Entrevista() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public int getIdOrden() { return idOrden; }
    public void setIdOrden(int idOrden) { this.idOrden = idOrden; }

    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }

    public String getPeriodista() { return periodista; }
    public void setPeriodista(String periodista) { this.periodista = periodista; }

    public long getFecha() { return fecha; }
    public void setFecha(long fecha) { this.fecha = fecha; }

    public Blob getImagenBlob() { return imagenBlob; }
    public void setImagenBlob(Blob imagenBlob) { this.imagenBlob = imagenBlob; }

    public Blob getAudioBlob() { return audioBlob; }
    public void setAudioBlob(Blob audioBlob) { this.audioBlob = audioBlob; }
}
