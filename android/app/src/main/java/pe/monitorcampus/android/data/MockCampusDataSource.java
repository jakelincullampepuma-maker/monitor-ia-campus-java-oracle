package pe.monitorcampus.android.data;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import pe.monitorcampus.android.model.AsistenciaRegistro;
import pe.monitorcampus.android.model.AsistenciaResumen;
import pe.monitorcampus.android.model.CarneDigital;
import pe.monitorcampus.android.model.Curso;
import pe.monitorcampus.android.model.EvaluacionItem;
import pe.monitorcampus.android.model.NotaCurso;
import pe.monitorcampus.android.model.RecomendacionIA;
import pe.monitorcampus.android.model.Usuario;

public final class MockCampusDataSource implements CampusDataSource {

    public static final String DEMO_IDENTIFICADOR = "estudiante.demo";
    public static final String DEMO_PASSWORD = "campus2026";
    public static final String DEMO_TOKEN = "MOCK-JWT-DEMO-TOKEN-CAMPUS-2026";

    @Override
    public boolean esModoDemo() {
        return true;
    }

    @Override
    public Usuario autenticar(String identificador, String password) throws Exception {
        // Validación de credenciales para modo demo y casos de prueba
        if (identificador == null || identificador.trim().isEmpty()) {
            throw new IllegalArgumentException("El identificador de usuario no puede estar vacío");
        }
        if (password == null || password.trim().isEmpty()) {
            throw new IllegalArgumentException("La contraseña no puede estar vacía");
        }

        // Caso de error credencial inválida
        if ("invalido".equalsIgnoreCase(identificador.trim()) || "error".equalsIgnoreCase(password.trim())) {
            throw new SecurityException("Credenciales incorrectas (401 Unauthorized)");
        }

        return new Usuario(
                "USR-2026-001",
                identificador.trim(),
                "Jesús Estudiante Demo",
                "ESTUDIANTE",
                DEMO_TOKEN,
                true // Bandera explícita modo demo
        );
    }

    @Override
    public List<Curso> obtenerCursos(String token) {
        List<Curso> cursos = new ArrayList<>();
        cursos.add(new Curso(
                "CURSO-01",
                "INF-401",
                "Inteligencia Artificial y Machine Learning",
                "Ing. Jhoshef Quispe",
                4,
                "Sección A",
                "Lab 302 - Pabellón B",
                "Lun y Mié 08:00 - 10:00"
        ));
        cursos.add(new Curso(
                "CURSO-02",
                "INF-402",
                "Base de Datos Empresariales (Oracle 26ai)",
                "Dra. Jakelin Cullampe",
                4,
                "Sección A",
                "Aula 204 - Pabellón A",
                "Mar y Jue 10:00 - 12:00"
        ));
        cursos.add(new Curso(
                "CURSO-03",
                "INF-403",
                "Desarrollo de Aplicaciones Móviles Java",
                "Ing. Fabián Mendoza",
                3,
                "Sección B",
                "Lab Móvil 101",
                "Vie 14:00 - 18:00"
        ));
        return Collections.unmodifiableList(cursos);
    }

    @Override
    public AsistenciaResumen obtenerAsistencias(String token, String estudianteId) {
        List<AsistenciaRegistro> registros = new ArrayList<>();
        registros.add(new AsistenciaRegistro("SES-101", "Inteligencia Artificial", "2026-11-18", "PRESENTE", "08:02"));
        registros.add(new AsistenciaRegistro("SES-102", "Base de Datos Oracle", "2026-11-19", "PRESENTE", "10:00"));
        registros.add(new AsistenciaRegistro("SES-103", "Desarrollo Móvil Java", "2026-11-20", "TARDANZA", "14:18"));
        registros.add(new AsistenciaRegistro("SES-104", "Inteligencia Artificial", "2026-11-21", "PRESENTE", "07:58"));
        registros.add(new AsistenciaRegistro("SES-105", "Base de Datos Oracle", "2026-11-22", "PRESENTE", "10:05"));

        // Porcentaje: 4 presentes (100%), 1 tardanza (se cuenta asistida con penalidad), 0 faltas -> 96.0%
        return new AsistenciaResumen(
                estudianteId != null ? estudianteId : "USR-2026-001",
                96.0,
                5,
                4,
                1,
                0,
                registros
        );
    }

    @Override
    public List<NotaCurso> obtenerNotas(String token, String estudianteId) {
        List<NotaCurso> lista = new ArrayList<>();

        // Curso 1: IA y ML
        List<EvaluacionItem> ev1 = new ArrayList<>();
        ev1.add(new EvaluacionItem("Práctica Calificada 1 (Tribuo & Regresión)", 20.0, 18.0, "2026-10-15"));
        ev1.add(new EvaluacionItem("Examen Parcial (Algoritmos Supervisados)", 30.0, 16.5, "2026-11-05"));
        ev1.add(new EvaluacionItem("Laboratorio K-Means & Clustering", 20.0, 19.0, "2026-11-15"));
        ev1.add(new EvaluacionItem("Proyecto Final (Predicción Académica)", 30.0, 17.0, "2026-11-22"));
        lista.add(new NotaCurso("CURSO-01", "Inteligencia Artificial y Machine Learning", 17.45, "APROBADO", ev1));

        // Curso 2: Base de Datos Oracle
        List<EvaluacionItem> ev2 = new ArrayList<>();
        ev2.add(new EvaluacionItem("Control de Lectura PL/SQL & TCPS", 25.0, 16.0, "2026-10-18"));
        ev2.add(new EvaluacionItem("Práctica Calificada (Esquemas y Vistas)", 35.0, 15.5, "2026-11-08"));
        ev2.add(new EvaluacionItem("Examen Parcial de Consultas Optimizadas", 40.0, 17.0, "2026-11-16"));
        lista.add(new NotaCurso("CURSO-02", "Base de Datos Empresariales (Oracle 26ai)", 16.22, "APROBADO", ev2));

        // Curso 3: Móviles Java
        List<EvaluacionItem> ev3 = new ArrayList<>();
        ev3.add(new EvaluacionItem("Arquitectura MVC/Clean en Android", 30.0, 19.0, "2026-10-22"));
        ev3.add(new EvaluacionItem("Implementación de Vistas y Layouts XML", 30.0, 18.5, "2026-11-10"));
        ev3.add(new EvaluacionItem("Avance de Integración HTTP & Mocks", 40.0, 18.0, "2026-11-20"));
        lista.add(new NotaCurso("CURSO-03", "Desarrollo de Aplicaciones Móviles Java", 18.45, "APROBADO", ev3));

        return Collections.unmodifiableList(lista);
    }

    @Override
    public List<RecomendacionIA> obtenerRecomendaciones(String token, String estudianteId) {
        List<RecomendacionIA> recs = new ArrayList<>();
        recs.add(new RecomendacionIA(
                "REC-001",
                "Guía de Optimización de Clustering K-Means en Java",
                "Inteligencia Artificial y Machine Learning",
                "PDF",
                "Recomendado por tu interés en los laboratorios de partición temporal y clustering en Java Tribuo.",
                0.94
        ));
        recs.add(new RecomendacionIA(
                "REC-002",
                "Manual Práctico de Configuración de TCPS y Wallets en Oracle 26ai",
                "Base de Datos Empresariales (Oracle 26ai)",
                "ARTICULO",
                "Sugerido para complementar la resolución del handshake TLS y la configuración del listener.",
                0.89
        ));
        recs.add(new RecomendacionIA(
                "REC-003",
                "Patrones de Concurrencia con ExecutorService en Android Java",
                "Desarrollo de Aplicaciones Móviles Java",
                "VIDEO",
                "Recomendado para optimizar el consumo de APIs en hilos en segundo plano sin congelar la interfaz.",
                0.85
        ));
        return Collections.unmodifiableList(recs);
    }

    @Override
    public CarneDigital obtenerCarneDigital(String token, String estudianteId) {
        return new CarneDigital(
                estudianteId != null ? estudianteId : "USR-2026-001",
                "2026-CAMPUS-7421",
                "Jesús",
                "Estudiante Demo",
                "Ingeniería de Sistemas e Informática",
                "VIII Ciclo",
                "31 de Diciembre de 2026",
                "CAMPUS_ID:2026-CAMPUS-7421|SIG:MOCK-DIGITAL-SIGNATURE-2026"
        );
    }

    @Override
    public pe.monitorcampus.android.model.InfoRutaCampus obtenerRutasCampus(String token, String origen) {
        String origenEfectivo = (origen != null && !origen.trim().isEmpty()) ? origen : "Estación Central / Tren";
        List<pe.monitorcampus.android.model.RutaOpcion> opciones = new ArrayList<>();

        opciones.add(new pe.monitorcampus.android.model.RutaOpcion(
                "TRANSPORTE_PUBLICO",
                "Transporte Público (Corredor / Tren)",
                35,
                "Línea 201 + caminata 5 min por Puerta Principal",
                "Corredor Rojo / Línea 1",
                "S/. 2.50"
        ));

        opciones.add(new pe.monitorcampus.android.model.RutaOpcion(
                "AUTO_TAXI",
                "Auto / Taxi / Aplicativo",
                20,
                "Vía Expresa Javier Prado con tráfico regular",
                "Ruta Directa por Av. Universitaria",
                "S/. 14.00"
        ));

        opciones.add(new pe.monitorcampus.android.model.RutaOpcion(
                "A_PIE",
                "A Pie / Bicicleta",
                45,
                "Ciclovía universitaria iluminada por acceso peatonal norte",
                "Ruta Segura Peatonal",
                "Gratuito"
        ));

        return new pe.monitorcampus.android.model.InfoRutaCampus(
                "SENATI - Sede Independencia (San Martín de Porres)",
                "Lab 302 (Inteligencia Artificial)",
                "08:00 AM",
                origenEfectivo,
                opciones
        );
    }
}
