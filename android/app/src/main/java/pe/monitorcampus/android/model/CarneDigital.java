package pe.monitorcampus.android.model;

import java.io.Serializable;

public final class CarneDigital implements Serializable {
    private final String estudianteId;
    private final String codigoEstudiante;
    private final String nombres;
    private final String apellidos;
    private final String carrera;
    private final String ciclo;
    private final String vigenciaHasta;
    private final String qrData; // Contenido firmado/identificador para el carné institucional

    public CarneDigital(String estudianteId, String codigoEstudiante, String nombres,
                        String apellidos, String carrera, String ciclo,
                        String vigenciaHasta, String qrData) {
        this.estudianteId = estudianteId;
        this.codigoEstudiante = codigoEstudiante;
        this.nombres = nombres;
        this.apellidos = apellidos;
        this.carrera = carrera;
        this.ciclo = ciclo;
        this.vigenciaHasta = vigenciaHasta;
        this.qrData = qrData;
    }

    public String getEstudianteId() { return estudianteId; }
    public String getCodigoEstudiante() { return codigoEstudiante; }
    public String getNombres() { return nombres; }
    public String getApellidos() { return apellidos; }
    public String getCarrera() { return carrera; }
    public String getCiclo() { return ciclo; }
    public String getVigenciaHasta() { return vigenciaHasta; }
    public String getQrData() { return qrData; }

    public String getNombreCompleto() {
        return nombres + " " + apellidos;
    }

    @Override
    public String toString() {
        return "CarneDigital[codigo=" + codigoEstudiante + ", carrera=" + carrera + "]";
    }
}
