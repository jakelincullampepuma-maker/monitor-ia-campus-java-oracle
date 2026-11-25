package pe.monitorcampus.web.views;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import pe.monitorcampus.web.preview.DemoCatalog;
import pe.monitorcampus.web.preview.PreviewRole;
import pe.monitorcampus.web.preview.PreviewState;
import java.util.List;
import static pe.monitorcampus.web.ui.Elements.*;

public class IntelligencePanel extends Div {

    private final PreviewRole role;
    private final String section;
    private final PreviewState state;

    private String emoState = "Resultados DEMO";
    private String chatContext = "General del campus";
    private String chatState = "Normal";
    private String recCourseFilter = "Todos mis cursos";
    private String recState = "Con recomendaciones";
    private String analyticsTab = "Estadística básica";
    private String analyticsState = "Resultados DEMO";
    private String labTypeFilter = "Todos";
    private String labState = "Catálogo DEMO";

    public IntelligencePanel(String section) {
        this(PreviewRole.STUDENT, section, new PreviewState());
    }

    public IntelligencePanel(PreviewRole role, String section, PreviewState state) {
        this.role = role;
        this.section = section;
        this.state = state;
        setClassName("page wb-page fade-up");
        render();
    }

    private void render() {
        removeAll();
        switch (section) {
            case "emoscan" -> renderEmoScan();
            case "asistente" -> renderChatbot();
            case "recomendaciones" -> renderRecommendations();
            case "laboratorio" -> renderAiLab();
            default -> renderIndicators();
        }
    }

    // ==================== A. EMOSCAN (DEMO PRIVADO ESTUDIANTE) ====================

    private void renderEmoScan() {
        add(heading("EXPLORACIÓN RESPONSABLE · DEMO", "EmoScan",
                "Interfaz visual DEMO de bienestar y atención personal. La cámara está apagada y no se procesa ningún rostro ni emoción real."));

        if (role != PreviewRole.STUDENT) {
            add(empty("Información privada del estudiante",
                    "Los resultados individuales de EmoScan son estrictamente privados del estudiante y no se exponen a docentes ni administradores."));
            return;
        }

        boolean consent = state.profilePrefs().consentEmoScan();

        add(node("section", "wb-emoscan-info",
                icon("shield"),
                node("div", "",
                        text("b", "", "Consentimiento informado y privacidad (DEMO)"),
                        text("p", "", "El uso de EmoScan es voluntario, no diagnostica condiciones clínicas y tus resultados personales no se comparten con docentes ni administradores. Esta vista no activa cámara ni envía imágenes."))));

        var consentActions = node("div", "wb-camera-actions",
                button(consent ? "Revocar consentimiento DEMO" : "Otorgar consentimiento DEMO",
                        consent ? "secondary" : "primary", () -> {
                            state.setEmoScanConsent(role, !consent);
                            render();
                        }),
                choice("Estado visual DEMO de EmoScan", value -> {
                    emoState = value;
                    render();
                }, "Resultados DEMO", "Sin resultados", "Estado de error"));

        var capturePanel = node("section", "panel wb-emoscan-capture",
                node("div", "panel-head",
                        node("div", "",
                                text("span", "eyebrow", "CÁMARA DESACTIVADA · SOLO DEMO"),
                                text("h2", "", "Estado de captura visual")),
                        text("span", "wb-source-badge", consent ? "CONSENTIMIENTO DEMO ACTIVO" : "SIN CONSENTIMIENTO")),
                node("div", "wb-emoscan-video",
                        node("div", "",
                                icon("camera"),
                                text("b", "", "La cámara real permanece apagada"),
                                text("p", "", "Integración I3 (Fabián) + I1 (Jakelin) pendiente. No se captura ni transmite video."))),
                node("div", "wb-consent",
                        text("span", "", consent
                                ? "Consentimiento DEMO registrado únicamente en esta pestaña. Puedes revocarlo en cualquier momento."
                                : "Otorga el consentimiento DEMO para inspeccionar el diseño del panel de resultados sintéticos.")),
                consentActions);

        var resultsColumn = node("div", "wb-emoscan-results");
        if (!consent) {
            resultsColumn.add(empty("Consentimiento requerido",
                    "Activa el control DEMO de consentimiento para previsualizar el área de resultados e historial. Sin consentimiento no se muestra ningún análisis."));
        } else if (emoState.equals("Sin resultados")) {
            resultsColumn.add(empty("Sin resultados registrados",
                    "Todavía no existen sesiones de EmoScan asociadas a tu cuenta DEMO."));
        } else if (emoState.equals("Estado de error")) {
            resultsColumn.add(node("section", "panel rose-empty",
                    icon("shield"),
                    text("h2", "", "Servicio de análisis no disponible (Error DEMO)"),
                    text("p", "", "No se pudo consultar el servicio de EmoScan. Cuando I3 e I1 conecten el motor real, aquí se informará cualquier indisponibilidad segura (503)."),
                    button("Reintentar vista DEMO", "secondary", () -> {
                        emoState = "Resultados DEMO";
                        render();
                    })));
        } else {
            resultsColumn.add(node("section", "metrics-grid demo-compact-metrics",
                    DashboardPanel.metric("face", "Atención DEMO", "78%", "Dato sintético ilustrativo", "violet"),
                    DashboardPanel.metric("activity", "Estabilidad DEMO", "84%", "No es diagnóstico clínico", "teal")));

            resultsColumn.add(node("section", "panel wb-emotion-chart",
                    node("div", "panel-head",
                            node("div", "",
                                    text("span", "eyebrow", "DISTRIBUCIÓN SINTÉTICA · DEMO"),
                                    text("h2", "", "Indicadores de demostración")),
                            text("span", "wb-source-badge", "DATOS DEMO")),
                    emotionBar("Atención sostenida (DEMO)", 78, ""),
                    emotionBar("Calma / neutral (DEMO)", 64, "emotion-1"),
                    emotionBar("Cansancio leve (DEMO)", 22, "emotion-2"),
                    emotionBar("Distracción puntual (DEMO)", 14, "emotion-3"),
                    text("p", "", "Gráfico de demostración visual. No representa análisis facial real ni emociones medidas de ninguna persona.")));

            var history = node("section", "panel wb-emotion-history",
                    text("h3", "", "Historial personal (DEMO)"),
                    text("p", "", "Registros sintéticos de ejemplo visibles únicamente para el estudiante."));
            history.add(historyRow("25/11/2026 · 07:15", "Sesión DEV-204 (DEMO)", "Atención 78%"));
            history.add(historyRow("20/11/2026 · 07:10", "Sesión DEV-204 (DEMO)", "Atención 81%"));
            history.add(historyRow("18/11/2026 · 18:10", "Sesión DB-310 (DEMO)", "Atención 72%"));
            resultsColumn.add(history);
        }

        add(node("div", "wb-emoscan-layout", capturePanel, resultsColumn));
        add(notice("Privacidad: EmoScan está en modo DEMO visual. Ninguna imagen es capturada, almacenada ni enviada. La revocación futura eliminará datos derivados según política institucional."));
    }

    private com.vaadin.flow.component.Component emotionBar(String label, int pct, String tone) {
        var fill = text("b", tone, "");
        fill.getStyle().set("width", pct + "%");
        return node("div", "",
                text("span", "", label),
                node("i", "", fill),
                text("strong", "", pct + "%"));
    }

    private com.vaadin.flow.component.Component historyRow(String date, String session, String summary) {
        return node("div", "",
                text("span", "", date),
                text("span", "", session),
                text("b", "", summary));
    }

    // ==================== B. CHATBOT ACADÉMICO (DEMO) ====================

    private void renderChatbot() {
        add(heading("ASISTENCIA ACADÉMICA · DEMO", "Asistente IA",
                "Interfaz visual DEMO del chatbot académico. Las respuestas son sintéticas y no provienen de un LLM real ni consultan Oracle."));

        var courseNames = new java.util.ArrayList<String>();
        courseNames.add("General del campus");
        DemoCatalog.courses(role).forEach(c -> courseNames.add(c.code() + " · " + c.name()));

        var contextSelect = choice("Contexto del curso", value -> {
            chatContext = value;
            render();
        }, courseNames.toArray(String[]::new));

        var stateSelect = choice("Simular estado visual", value -> {
            chatState = value;
            render();
        }, "Normal", "Estado cargando", "Estado de error");

        add(node("div", "rose-toolbar",
                contextSelect,
                stateSelect,
                button("Limpiar historial DEMO", "secondary", () -> {
                    state.clearChat();
                    chatState = "Normal";
                    render();
                })));

        var chatShell = node("section", "panel demo-chat-box");
        chatShell.add(node("div", "chat-head",
                node("span", "ai-mark", icon("spark")),
                node("div", "",
                        text("b", "", "Asistente académico · DEMO"),
                        text("span", "", "Contexto: " + chatContext + " · Sin LLM conectado")),
                text("span", "wb-source-badge", "DEMO")));

        var chatBody = node("div", "chat-body demo-chat-body");
        if (chatState.equals("Estado cargando")) {
            chatBody.add(node("div", "wb-model-loading",
                    text("h3", "", "Consultando materiales autorizados (DEMO)…"),
                    text("p", "", "Representación visual del estado de carga mientras el backend I1 procesa POST /api/chatbot/message.")));
        } else if (chatState.equals("Estado de error")) {
            chatBody.add(node("div", "rose-empty",
                    icon("shield"),
                    text("h2", "", "Asistente temporalmente no disponible (Error DEMO)"),
                    text("p", "", "Simulación de error 503 / 409 de contexto vencido. No se enviaron datos académicos reales."),
                    button("Volver a modo normal", "secondary", () -> {
                        chatState = "Normal";
                        render();
                    })));
        } else if (state.chatMessages().isEmpty()) {
            chatBody.add(node("div", "wb-model-empty",
                    node("span", "", icon("spark")),
                    text("h2", "", "Inicia una consulta DEMO"),
                    text("p", "", "Escribe una pregunta o prueba una sugerencia rápida para validar el flujo visual de conversación y fuentes."),
                    text("small", "", "Las respuestas se marcan como DEMO y no sustituyen un servicio de IA conectado.")));

            var suggestions = node("div", "suggestions demo-chat-suggestions",
                    text("small", "", "PREGUNTAS SUGERIDAS (DEMO)"));
            for (var prompt : List.of(
                    "¿Qué temas entran en la unidad de patrones de Java?",
                    "Resume las próximas entregas de mi curso",
                    "¿Cómo se calcula la asistencia y tardanza?")) {
                suggestions.add(button(prompt + " →", "", () -> {
                    state.sendDemoChat(chatContext, prompt);
                    render();
                }));
            }
            chatBody.add(suggestions);
        } else {
            for (var msg : state.chatMessages()) {
                var bubble = node("div", msg.fromUser() ? "message user" : "message");
                if (!msg.fromUser()) {
                    bubble.add(node("span", "", icon("spark")));
                }
                var bodyWrap = node("div", "demo-msg-wrap",
                        text("p", "", msg.content()),
                        text("small", "demo-msg-meta", msg.timestamp() + " · " + msg.courseContext()));
                if (!msg.sources().isEmpty()) {
                    var sourcesBox = node("div", "demo-sources",
                            text("small", "", "FUENTES / REFERENCIAS DEMO:"));
                    msg.sources().forEach(src -> sourcesBox.add(text("span", "demo-source-chip", src)));
                    bodyWrap.add(sourcesBox);
                }
                bubble.add(bodyWrap);
                chatBody.add(bubble);
            }
        }
        chatShell.add(chatBody);

        TextField messageInput = new TextField();
        messageInput.setPlaceholder("Escribe tu consulta académica DEMO…");
        messageInput.setWidthFull();
        messageInput.setMaxLength(500);
        messageInput.setValueChangeMode(ValueChangeMode.EAGER);

        var sendBtn = button("Enviar", "primary", () -> {
            try {
                state.sendDemoChat(chatContext, messageInput.getValue());
                chatState = "Normal";
                render();
            } catch (IllegalArgumentException ex) {
                PreviewDialogs.info("Mensaje vacío", ex.getMessage());
            }
        });

        chatShell.add(node("div", "demo-chat-composer",
                messageInput, sendBtn),
                text("div", "demo-chat-foot",
                        "Modo DEMO: no se envían mensajes privados ni existe conexión a un modelo LLM."));

        add(chatShell);
    }

    // ==================== C. RECOMENDACIONES (DEMO) ====================

    private void renderRecommendations() {
        add(heading("RECURSOS SUGERIDOS · DEMO", "Recomendaciones IA",
                "Listado visual DEMO de materiales ordenados por prioridad con explicación del motivo. El motor real corresponde a I2 (Jhoshef) vía I1 (Jakelin)."));

        var courses = new java.util.ArrayList<String>();
        courses.add("Todos mis cursos");
        DemoCatalog.courses(role).forEach(c -> courses.add(c.name()));

        add(node("div", "rose-toolbar",
                choice("Filtrar recomendaciones por curso", value -> {
                    recCourseFilter = value;
                    render();
                }, courses.toArray(String[]::new)),
                choice("Estado visual DEMO", value -> {
                    recState = value;
                    render();
                }, "Con recomendaciones", "Sin resultados", "Estado de error"),
                text("span", "wb-source-badge", "MOTOR I2 PENDIENTE · DEMO")));

        if (recState.equals("Estado de error")) {
            add(node("section", "panel rose-empty",
                    icon("shield"),
                    text("h2", "", "No se pudieron cargar las recomendaciones (Error DEMO)"),
                    text("p", "", "Simulación de error de red/503. El frontend nunca sustituye un error del servidor por datos de ejemplo en producción."),
                    button("Reintentar vista DEMO", "secondary", () -> {
                        recState = "Con recomendaciones";
                        render();
                    })));
            return;
        }

        if (recState.equals("Sin resultados")) {
            add(empty("Sin recomendaciones disponibles",
                    "Todavía no hay recursos recomendados para el curso o filtro seleccionado."));
            return;
        }

        record RecItem(String courseId, String courseName, String priority, String title, String resourceType, String reason) {}
        var all = List.of(
                new RecItem("oracle", "Base de Datos Oracle", "Alta",
                        "Guía práctica de subconsultas y joins en Oracle", "Guía PDF · DEMO",
                        "Motivo DEMO: próxima evaluación de consultas relacionales y refuerzo preventivo de unidad 2."),
                new RecItem("java", "Programación Java", "Alta",
                        "Patrones Factory y Strategy explicados con ejemplos Java 21", "Laboratorio · DEMO",
                        "Motivo DEMO: actividad próxima «Proyecto de patrones de diseño» con entrega en curso."),
                new RecItem("web", "Desarrollo Web", "Media",
                        "Checklist de accesibilidad y diseño responsive", "Lectura · DEMO",
                        "Motivo DEMO: refuerzo recomendado tras la sesión de diseño adaptable."),
                new RecItem("ia", "Inteligencia Artificial", "Baja",
                        "Introducción a partición temporal y evaluación sin fuga de datos", "Artículo · DEMO",
                        "Motivo DEMO: lectura complementaria introductoria mientras se publica la evaluación."));

        var filtered = all.stream()
                .filter(r -> DemoCatalog.course(role, r.courseId()).isPresent())
                .filter(r -> recCourseFilter.equals("Todos mis cursos") || r.courseName().equals(recCourseFilter))
                .toList();

        if (filtered.isEmpty()) {
            add(empty("Sin recomendaciones para este curso",
                    "Prueba otro curso del filtro DEMO."));
            return;
        }

        var list = node("section", "wb-resource-list");
        for (var r : filtered) {
            String priorityClass = r.priority().equals("Alta") ? "status urgent"
                    : r.priority().equals("Media") ? "status" : "status complete";
            list.add(node("article", "panel demo-rec-card",
                    node("div", "wb-resource-icon", icon("spark")),
                    node("div", "demo-rec-body",
                            node("div", "demo-rec-meta",
                                    text("small", "", r.courseName() + " · " + r.resourceType()),
                                    text("span", priorityClass, "Prioridad " + r.priority())),
                            text("h3", "", r.title()),
                            text("p", "", r.reason())),
                    node("div", "demo-rec-actions",
                            button("Abrir curso →", "secondary", () -> PreviewShell.course(role, r.courseId())))));
        }
        add(list);
        add(notice("Datos DEMO: el ranking y las explicaciones mostradas son ilustrativos. La recomendación real dependerá de I2 (Tribuo/embeddings) y GET /api/v1/recomendaciones de I1."));
    }

    // ==================== D. INDICADORES (4 MÓDULOS SOLO LECTURA DEMO) ====================

    private void renderIndicators() {
        add(heading("ANALÍTICA ACADÉMICA · SOLO LECTURA DEMO", "Indicadores",
                "Visualización DEMO de los cuatro módulos analíticos. Los algoritmos pertenecen a I2 (Jhoshef) y los servicios a I1 (Jakelin); aquí no se entrenan ni ejecutan modelos."));

        var tabs = node("nav", "wb-model-tabs");
        for (var module : List.of("Estadística básica", "Regresión y predicción", "Segmentación K-Means", "Detección de anomalías")) {
            tabs.add(button(module, analyticsTab.equals(module) ? "active" : "", () -> {
                analyticsTab = module;
                render();
            }));
        }
        add(tabs);

        add(node("div", "rose-toolbar",
                choice("Estado visual DEMO", value -> {
                    analyticsState = value;
                    render();
                }, "Resultados DEMO", "Sin resultados", "Estado de error"),
                text("span", "wb-source-badge", "SOLO LECTURA · DATOS DEMO")));

        if (analyticsState.equals("Sin resultados")) {
            add(empty("Sin métricas disponibles para " + analyticsTab,
                    "Aún no existen snapshots publicados por el backend para este curso en modo DEMO."));
            return;
        }
        if (analyticsState.equals("Estado de error")) {
            add(node("section", "panel rose-empty",
                    icon("shield"),
                    text("h2", "", "Error al consultar " + analyticsTab + " (Error DEMO)"),
                    text("p", "", "Simulación de indisponibilidad de métricas (503). Ningún dato sintético reemplaza un error real."),
                    button("Restaurar vista DEMO", "secondary", () -> {
                        analyticsState = "Resultados DEMO";
                        render();
                    })));
            return;
        }

        switch (analyticsTab) {
            case "Estadística básica" -> renderBasicStats();
            case "Regresión y predicción" -> renderRegression();
            case "Segmentación K-Means" -> renderKMeans();
            default -> renderAnomalies();
        }

        add(notice("Módulo de consulta en modo DEMO. Las cifras, gráficos y explicaciones son sintéticas hasta que I2 entregue métricas validadas e I1 publique los endpoints autorizados."));
    }

    private void renderBasicStats() {
        add(node("section", "metrics-grid",
                DashboardPanel.metric("grade", "Media DEMO", "16.4", "Escala 0–20 · sintética", "violet"),
                DashboardPanel.metric("activity", "Mediana DEMO", "16.8", "Distribución de ejemplo", "teal"),
                DashboardPanel.metric("attendance", "Desv. estándar DEMO", "1.9", "Dispersión ilustrativa", "amber"),
                DashboardPanel.metric("courses", "Muestra DEMO", "32", "Estudiantes DEV-204", "graphite")));

        var descriptive = node("section", "panel wb-descriptive",
                node("div", "panel-head",
                        node("div", "",
                                text("span", "eyebrow", "RESUMEN DESCRIPTIVO · DEMO"),
                                text("h2", "", "Estadística básica del curso")),
                        text("span", "wb-source-badge", "DEMO")),
                kvRow("Mínimo / Máximo (DEMO)", "11.5 / 19.2"),
                kvRow("Percentil 25 / 75 (DEMO)", "15.1 / 17.8"),
                kvRow("Tasa de aprobación ilustrativa", "87.5%"),
                kvRow("Evaluaciones pendientes sin nota", "3 (no promediadas como 0)"));

        var chart = barChartPanel("DISTRIBUCIÓN POR RANGO · DEMO", "Histograma ilustrativo de calificaciones", false,
                new String[]{"0–10", "11–13", "14–16", "17–18", "19–20"},
                new int[]{12, 24, 58, 82, 46});

        add(node("div", "wb-charts-grid", descriptive, chart));
        add(explanationPanel("Interpretación de ejemplo (Estadística básica)",
                "Este espacio mostrará la explicación automática generada a partir de consultas Oracle autorizadas por curso, manteniendo paridad numérica y diferenciando evaluaciones pendientes de cero."));
    }

    private void renderRegression() {
        add(node("section", "metrics-grid",
                DashboardPanel.metric("activity", "R² referencia DEMO", "0.74", "Solo ilustrativo", "violet"),
                DashboardPanel.metric("grade", "MAE referencia DEMO", "1.12", "Puntos sobre 20", "teal"),
                DashboardPanel.metric("clock", "Partición temporal", "Pendiente", "Requiere I2 Tribuo", "amber"),
                DashboardPanel.metric("shield", "Estado modelo", "DEMO", "Sin inferencia activa", "graphite")));

        var coeffs = node("section", "panel wb-coefficients",
                node("div", "panel-head",
                        node("div", "",
                                text("span", "eyebrow", "VARIABLES DE REFERENCIA · DEMO"),
                                text("h2", "", "Regresión y predicción")),
                        text("span", "wb-source-badge", "I2 TRIBUO PENDIENTE")),
                kvRow("Asistencia acumulada (peso DEMO)", "+0.42"),
                kvRow("Entregas a tiempo (peso DEMO)", "+0.36"),
                kvRow("Prácticas previas (peso DEMO)", "+0.28"),
                text("p", "", "Los coeficientes mostrados son placeholders visuales. No se ejecuta regresión ni predicción sobre estudiantes reales."));

        var chart = barChartPanel("PROYECCIÓN ILUSTRATIVA · DEMO", "Comparativa real vs estimado (ejemplo)", true,
                new String[]{"Sem 2", "Sem 4", "Sem 6", "Sem 8", "Sem 10"},
                new int[]{62, 68, 74, 79, 85});

        add(node("div", "wb-charts-grid", coeffs, chart));
        add(explanationPanel("Interpretación de ejemplo (Regresión)",
                "Cuando Jhoshef (I2) valide el modelo de regresión en Tribuo con partición temporal sin fuga y Jakelin (I1) publique el endpoint, aquí se presentarán tendencias agregadas y métricas frente al baseline."));
    }

    private void renderKMeans() {
        add(node("section", "panel wb-segment-summary",
                node("div", "panel-head",
                        node("div", "",
                                text("span", "eyebrow", "AGRUPACIÓN EXPLORATORIA · DEMO"),
                                text("h2", "", "Segmentación K-Means (sin etiquetas deterministas)")),
                        text("span", "wb-source-badge", "DEMO")),
                node("div", "wb-segment-cards",
                        segmentCard("GRUPO DEMO A", "Ritmo constante", "14", "Participación regular y entregas oportunas en datos sintéticos."),
                        segmentCard("GRUPO DEMO B", "Refuerzo en prácticas", "11", "Buen rendimiento teórico con oportunidad de apoyo en laboratorio."),
                        segmentCard("GRUPO DEMO C", "Seguimiento temprano", "7", "Baja actividad reciente en fixtures; sugiere acompañamiento docente."))));

        add(explanationPanel("Interpretación responsable (K-Means)",
                "Los grupos K-Means son herramientas exploratorias de apoyo pedagógico y nunca etiquetas definitivas sobre una persona. Métricas de silhouette y estabilidad vendrán del pipeline offline de I2."));
    }

    private void renderAnomalies() {
        add(node("section", "metrics-grid",
                DashboardPanel.metric("shield", "Alertas DEMO", "2", "Requieren revisión humana", "amber"),
                DashboardPanel.metric("activity", "Severidad alta", "0", "Sin incidentes críticos", "violet"),
                DashboardPanel.metric("courses", "Curso evaluado", "DEV-204", "Ámbito asignado", "teal"),
                DashboardPanel.metric("clock", "Último corte DEMO", "25/11/2026", "Snapshot ilustrativo", "graphite")));

        var table = node("table", "rose-table",
                text("caption", "", "Eventos atípicos de demostración · Revisión humana obligatoria"),
                RecordsPanel.row(true, List.of("Referencia DEMO", "Indicador", "Variación sintética", "Estado de revisión")));
        table.add(RecordsPanel.row(false, List.of("Caso DEMO #01", "Caída súbita de asistencia", "-35% en 2 semanas", "Pendiente revisión humana")));
        table.add(RecordsPanel.row(false, List.of("Caso DEMO #02", "Entregas fuera de ventana", "3 actividades consecutivas", "Pendiente revisión humana")));
        add(node("div", "rose-table-wrap", table));

        add(explanationPanel("Criterio ético (Detección de anomalías)",
                "Ninguna anomalía detectada por un modelo implica sanción automática. Toda alerta exige revisión humana por personal autorizado dentro de sus cursos asignados."));
    }

    private com.vaadin.flow.component.Component kvRow(String label, String value) {
        return node("div", "", text("span", "", label), text("b", "", value));
    }

    private com.vaadin.flow.component.Component segmentCard(String code, String title, String count, String detail) {
        return node("div", "", text("small", "", code), text("h3", "", title),
                text("b", "", count), text("p", "", detail));
    }

    private com.vaadin.flow.component.Component barChartPanel(
            String eyebrow, String title, boolean teal, String[] labels, int[] values) {
        var bars = node("div", teal ? "wb-bars teal-bars" : "wb-bars");
        for (int i = 0; i < labels.length; i++) {
            var fill = node("i", "");
            fill.getStyle().set("height", values[i] + "%");
            bars.add(node("div", "", text("span", "", values[i] + "%"), fill, text("small", "", labels[i])));
        }
        return node("section", "panel wb-chart",
                node("div", "panel-head",
                        node("div", "", text("span", "eyebrow", eyebrow), text("h2", "", title)),
                        text("span", "wb-source-badge", "DEMO")),
                bars);
    }

    private com.vaadin.flow.component.Component explanationPanel(String title, String body) {
        return node("section", "panel demo-explanation",
                text("span", "eyebrow", "EXPLICACIÓN DE RESULTADOS · DEMO"),
                text("h3", "", title),
                text("p", "", body));
    }

    // ==================== E. LABORATORIO IA (SOLO LECTURA DEMO) ====================

    private void renderAiLab() {
        add(heading("GOBERNANZA DE MODELOS · SOLO LECTURA", "Laboratorio IA",
                "Catálogo visual DEMO de modelos ML y DL en consulta estrictamente de solo lectura. No permite entrenar, activar ni modificar modelos desde el navegador."));

        add(node("div", "rose-toolbar",
                choice("Filtrar por tipo de modelo", value -> {
                    labTypeFilter = value;
                    render();
                }, "Todos", "ML", "DL"),
                choice("Estado visual DEMO", value -> {
                    labState = value;
                    render();
                }, "Catálogo DEMO", "Sin modelos"),
                text("span", "wb-source-badge", "SOLO LECTURA · SIN ACTIVACIÓN")));

        if (labState.equals("Sin modelos")) {
            add(empty("Sin modelos registrados",
                    "No se encontraron modelos o snapshots disponibles para el filtro actual."));
            return;
        }

        record LabModel(String name, String type, String status, String version, String date, String metric, int scorePct) {}
        var all = List.of(
                new LabModel("Regresión de rendimiento académico (Tribuo)", "ML", "EXPERIMENTAL", "0.1.0-demo", "20/11/2026", "MAE 1.12 (DEMO)", 78),
                new LabModel("Segmentación K-Means exploratoria (Tribuo)", "ML", "EXPERIMENTAL", "0.1.0-demo", "20/11/2026", "Silhouette 0.61 (DEMO)", 61),
                new LabModel("Recomendador de materiales por curso", "ML", "ACTIVO (DEMO)", "0.2.0-demo", "22/11/2026", "NDCG@5 0.82 (DEMO)", 82),
                new LabModel("Detector de anomalías de participación", "ML", "EXPERIMENTAL", "0.1.0-demo", "21/11/2026", "F1 0.74 (DEMO)", 74),
                new LabModel("EmoScan expresiones faciales (DJL)", "DL", "EXPERIMENTAL", "0.1.0-demo", "23/11/2026", "Pendiente hardware I3", 45),
                new LabModel("Asistencia facial / Visión YOLO (DJL)", "DL", "EXPERIMENTAL", "0.1.0-demo", "23/11/2026", "Pendiente dispositivos I3", 50));

        var filtered = all.stream()
                .filter(m -> labTypeFilter.equals("Todos") || m.type().equals(labTypeFilter))
                .toList();

        var table = node("table", "rose-table",
                text("caption", "", "Catálogo de modelos DEMO · Consulta solo lectura"),
                RecordsPanel.row(true, List.of("Modelo", "Tipo", "Estado DEMO", "Versión", "Fecha ref.", "Métrica DEMO")));
        for (var m : filtered) {
            var row = RecordsPanel.row(false, List.of(m.name(), m.type(), m.status(), m.version(), m.date(), m.metric()));
            table.add(row);
        }
        add(node("div", "rose-table-wrap", table));

        var labels = filtered.stream().map(m -> m.type() + " · " + m.name().split(" ")[0]).toArray(String[]::new);
        var scores = filtered.stream().mapToInt(LabModel::scorePct).toArray();
        add(barChartPanel("COMPARACIÓN VISUAL · DATOS DEMO", "Referencia comparativa de modelos (solo consulta)", false, labels, scores));

        add(notice("Laboratorio IA es estrictamente de solo lectura. El entrenamiento, evaluación offline y versionado pertenecen a I2 (Tribuo) e I3 (DJL), expuestos posteriormente vía I1."));
    }
}
