package pe.monitorcampus.android.data;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.lang.reflect.Type;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;

import pe.monitorcampus.android.model.AsistenciaResumen;
import pe.monitorcampus.android.model.CarneDigital;
import pe.monitorcampus.android.model.Curso;
import pe.monitorcampus.android.model.NotaCurso;
import pe.monitorcampus.android.model.RecomendacionIA;
import pe.monitorcampus.android.model.Usuario;
import pe.monitorcampus.contracts.LoginRequest;

public final class RemoteCampusDataSource implements CampusDataSource {

    private final String baseUrl;
    private final Gson gson;
    private static final int DEFAULT_TIMEOUT_MS = 5000;

    public RemoteCampusDataSource(String baseUrl) {
        if (baseUrl == null || baseUrl.trim().isEmpty()) {
            throw new IllegalArgumentException("La URL base no puede estar vacía");
        }
        // Asegurar que termine en slash según la política de seguridad del proyecto
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl : baseUrl + "/";
        this.gson = new Gson();
        validarOrigenSeguro(this.baseUrl);
    }

    private void validarOrigenSeguro(String base) {
        URI uri = URI.create(base);
        if (uri.getHost() == null) {
            throw new IllegalArgumentException("Host inválido en la URL base");
        }
        boolean esLocal = "10.0.2.2".equals(uri.getHost()) || "127.0.0.1".equals(uri.getHost()) || "localhost".equals(uri.getHost());
        if (!"https".equalsIgnoreCase(uri.getScheme()) && !(esLocal && "http".equalsIgnoreCase(uri.getScheme()))) {
            throw new IllegalArgumentException("HTTPS es obligatorio excepto para orígenes locales de desarrollo (10.0.2.2 o 127.0.0.1)");
        }
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    @Override
    public boolean esModoDemo() {
        return false;
    }

    private HttpURLConnection crearConexion(String path, String metodo, String token) throws Exception {
        URI uri = URI.create(this.baseUrl).resolve(path);
        URL url = uri.toURL();
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod(metodo);
        conn.setConnectTimeout(DEFAULT_TIMEOUT_MS);
        conn.setReadTimeout(DEFAULT_TIMEOUT_MS);
        conn.setInstanceFollowRedirects(false);
        conn.setRequestProperty("Accept", "application/json");

        if (token != null && !token.trim().isEmpty()) {
            conn.setRequestProperty("Authorization", "Bearer " + token.trim());
        }

        return conn;
    }

    private String leerRespuesta(InputStream stream) throws Exception {
        if (stream == null) return "";
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String linea;
            while ((linea = reader.readLine()) != null) {
                sb.append(linea).append("\n");
            }
            return sb.toString().trim();
        }
    }

    @Override
    public Usuario autenticar(String identificador, String password) throws Exception {
        if (identificador == null || identificador.trim().isEmpty() || password == null || password.trim().isEmpty()) {
            throw new IllegalArgumentException("Identificador y contraseña requeridos");
        }

        HttpURLConnection conn = crearConexion("api/auth/login", "POST", null);
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/json");

        LoginRequest req = new LoginRequest(identificador, password, false);
        byte[] payload = gson.toJson(req).getBytes(StandardCharsets.UTF_8);

        try {
            try (OutputStream os = conn.getOutputStream()) {
                os.write(payload);
                os.flush();
            }

            int code = conn.getResponseCode();
            if (code == 200) {
                String responseBody = leerRespuesta(conn.getInputStream());
                Usuario user = gson.fromJson(responseBody, Usuario.class);
                if (user == null) {
                    throw new IllegalStateException("Respuesta de usuario inválida recibida del servidor");
                }
                return user;
            } else if (code == 401 || code == 403) {
                throw new SecurityException("Credenciales no autorizadas (HTTP " + code + ")");
            } else {
                throw new java.io.IOException("Error en servidor backend al autenticar: HTTP " + code);
            }
        } finally {
            conn.disconnect();
        }
    }

    @Override
    public List<Curso> obtenerCursos(String token) throws Exception {
        HttpURLConnection conn = crearConexion("api/v1/cursos", "GET", token);
        try {
            int code = conn.getResponseCode();
            if (code == 200) {
                String json = leerRespuesta(conn.getInputStream());
                Type tipoLista = new TypeToken<List<Curso>>() {}.getType();
                return gson.fromJson(json, tipoLista);
            } else if (code == 401 || code == 403) {
                throw new SecurityException("Sesión expirada o no autorizada para consultar cursos (HTTP " + code + ")");
            } else {
                throw new java.io.IOException("Error del backend al consultar cursos: HTTP " + code);
            }
        } finally {
            conn.disconnect();
        }
    }

    @Override
    public AsistenciaResumen obtenerAsistencias(String token, String estudianteId) throws Exception {
        String path = (estudianteId != null && !estudianteId.trim().isEmpty())
                ? "api/v1/asistencias/" + estudianteId.trim()
                : "api/v1/asistencias/me";
        HttpURLConnection conn = crearConexion(path, "GET", token);
        try {
            int code = conn.getResponseCode();
            if (code == 200) {
                String json = leerRespuesta(conn.getInputStream());
                return gson.fromJson(json, AsistenciaResumen.class);
            } else if (code == 401 || code == 403) {
                throw new SecurityException("No autorizado para consultar asistencia (HTTP " + code + ")");
            } else {
                throw new java.io.IOException("Error del backend al consultar asistencia: HTTP " + code);
            }
        } finally {
            conn.disconnect();
        }
    }

    @Override
    public List<NotaCurso> obtenerNotas(String token, String estudianteId) throws Exception {
        String path = (estudianteId != null && !estudianteId.trim().isEmpty())
                ? "api/v1/notas/" + estudianteId.trim()
                : "api/v1/notas/me";
        HttpURLConnection conn = crearConexion(path, "GET", token);
        try {
            int code = conn.getResponseCode();
            if (code == 200) {
                String json = leerRespuesta(conn.getInputStream());
                Type tipoLista = new TypeToken<List<NotaCurso>>() {}.getType();
                return gson.fromJson(json, tipoLista);
            } else if (code == 401 || code == 403) {
                throw new SecurityException("No autorizado para consultar notas (HTTP " + code + ")");
            } else {
                throw new java.io.IOException("Error del backend al consultar notas: HTTP " + code);
            }
        } finally {
            conn.disconnect();
        }
    }

    @Override
    public List<RecomendacionIA> obtenerRecomendaciones(String token, String estudianteId) throws Exception {
        HttpURLConnection conn = crearConexion("api/v1/recomendaciones", "GET", token);
        try {
            int code = conn.getResponseCode();
            if (code == 200) {
                String json = leerRespuesta(conn.getInputStream());
                Type tipoLista = new TypeToken<List<RecomendacionIA>>() {}.getType();
                return gson.fromJson(json, tipoLista);
            } else if (code == 401 || code == 403) {
                throw new SecurityException("No autorizado para consultar recomendaciones (HTTP " + code + ")");
            } else {
                throw new java.io.IOException("Error del backend al consultar recomendaciones: HTTP " + code);
            }
        } finally {
            conn.disconnect();
        }
    }

    @Override
    public CarneDigital obtenerCarneDigital(String token, String estudianteId) throws Exception {
        String path = (estudianteId != null && !estudianteId.trim().isEmpty())
                ? "api/v1/carne/" + estudianteId.trim()
                : "api/v1/carne/me";
        HttpURLConnection conn = crearConexion(path, "GET", token);
        try {
            int code = conn.getResponseCode();
            if (code == 200) {
                String json = leerRespuesta(conn.getInputStream());
                return gson.fromJson(json, CarneDigital.class);
            } else if (code == 401 || code == 403) {
                throw new SecurityException("No autorizado para consultar carné digital (HTTP " + code + ")");
            } else {
                throw new java.io.IOException("Error del backend al consultar carné digital: HTTP " + code);
            }
        } finally {
            conn.disconnect();
        }
    }

    @Override
    public pe.monitorcampus.android.model.InfoRutaCampus obtenerRutasCampus(String token, String origen) throws Exception {
        String query = (origen != null && !origen.trim().isEmpty()) ? "?origen=" + java.net.URLEncoder.encode(origen, StandardCharsets.UTF_8) : "";
        HttpURLConnection conn = crearConexion("api/v1/rutas" + query, "GET", token);
        try {
            int code = conn.getResponseCode();
            if (code == 200) {
                String json = leerRespuesta(conn.getInputStream());
                return gson.fromJson(json, pe.monitorcampus.android.model.InfoRutaCampus.class);
            } else if (code == 401 || code == 403) {
                throw new SecurityException("No autorizado para consultar rutas del campus (HTTP " + code + ")");
            } else {
                throw new java.io.IOException("Error del backend al consultar rutas: HTTP " + code);
            }
        } finally {
            conn.disconnect();
        }
    }
}
