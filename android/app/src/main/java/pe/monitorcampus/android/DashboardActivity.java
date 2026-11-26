package pe.monitorcampus.android;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

import pe.monitorcampus.android.data.CampusRepository;
import pe.monitorcampus.android.model.AsistenciaRegistro;
import pe.monitorcampus.android.model.AsistenciaResumen;
import pe.monitorcampus.android.model.Curso;
import pe.monitorcampus.android.model.EvaluacionItem;
import pe.monitorcampus.android.model.NotaCurso;
import pe.monitorcampus.android.model.Usuario;

public class DashboardActivity extends Activity {

    private Usuario usuario;
    private boolean esModoDemo;
    private FrameLayout fragmentContainer;

    // Elementos de la Tab Bar (07 Cristal flotante)
    private FrameLayout tabInicio, tabCursos, tabAsistencia, tabNotas, tabMas;
    private android.widget.ImageView iconInicio, iconCursos, iconAsistencia, iconNotas, iconMas;
    private View haloInicio, haloCursos, haloAsistencia, haloNotas, haloMas;
    private ObjectAnimator haloAnimator;

    // Vistas infladas en memoria para intercambio fluido
    private View viewInicio, viewCursos, viewAsistencia, viewNotas, viewMas;
    private int currentTab = 0; // 0: Inicio, 1: Cursos, 2: Asistencia, 3: Notas, 4: Más

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dashboard);

        usuario = (Usuario) getIntent().getSerializableExtra("usuario");
        esModoDemo = getIntent().getBooleanExtra("esFallback", true);

        fragmentContainer = findViewById(R.id.fragment_container);

        inicializarTabBar();
        inflarVistas();
        mostrarTab(0); // Inicia en la pestaña Inicio
    }

    private void inicializarTabBar() {
        tabInicio = findViewById(R.id.tab_inicio);
        tabCursos = findViewById(R.id.tab_cursos);
        tabAsistencia = findViewById(R.id.tab_asistencia);
        tabNotas = findViewById(R.id.tab_notas);
        tabMas = findViewById(R.id.tab_mas);

        iconInicio = findViewById(R.id.icon_tab_inicio);
        iconCursos = findViewById(R.id.icon_tab_cursos);
        iconAsistencia = findViewById(R.id.icon_tab_asistencia);
        iconNotas = findViewById(R.id.icon_tab_notas);
        iconMas = findViewById(R.id.icon_tab_mas);

        haloInicio = findViewById(R.id.halo_tab_inicio);
        haloCursos = findViewById(R.id.halo_tab_cursos);
        haloAsistencia = findViewById(R.id.halo_tab_asistencia);
        haloNotas = findViewById(R.id.halo_tab_notas);
        haloMas = findViewById(R.id.halo_tab_mas);

        tabInicio.setOnClickListener(v -> mostrarTab(0));
        tabCursos.setOnClickListener(v -> mostrarTab(1));
        tabAsistencia.setOnClickListener(v -> mostrarTab(2));
        tabNotas.setOnClickListener(v -> mostrarTab(3));
        tabMas.setOnClickListener(v -> mostrarTab(4));
    }

    private void inflarVistas() {
        LayoutInflater inflater = LayoutInflater.from(this);

        // 1. Vista Inicio
        viewInicio = inflater.inflate(R.layout.fragment_inicio, fragmentContainer, false);
        View banner = viewInicio.findViewById(R.id.banner_demo_dashboard);
        TextView tvWelcome = viewInicio.findViewById(R.id.tv_dash_welcome);

        banner.setVisibility(esModoDemo ? View.VISIBLE : View.GONE);
        if (usuario != null) {
            tvWelcome.setText(usuario.getNombreCompleto());
        }

        viewInicio.findViewById(R.id.card_metric_asistencia).setOnClickListener(v -> mostrarTab(2));
        viewInicio.findViewById(R.id.card_metric_notas).setOnClickListener(v -> mostrarTab(3));
        viewInicio.findViewById(R.id.card_destacada_ia).setOnClickListener(v -> {
            startActivity(new Intent(this, RecomendacionesActivity.class));
        });
        viewInicio.findViewById(R.id.card_proxima_clase_inicio).setOnClickListener(v -> {
            startActivity(new Intent(this, RutasActivity.class));
        });
        viewInicio.findViewById(R.id.tv_ver_historial_semana).setOnClickListener(v -> mostrarTab(2));
        viewInicio.findViewById(R.id.btn_bell_notifs).setOnClickListener(v -> mostrarNotificacionesDialog());

        // Animación suave de entrada al cargar
        android.view.animation.Animation anim = android.view.animation.AnimationUtils.loadAnimation(this, R.anim.card_slide_in);
        viewInicio.findViewById(R.id.layout_inicio_content).startAnimation(anim);

        // 2. Vista Cursos
        viewCursos = inflater.inflate(R.layout.fragment_cursos, fragmentContainer, false);
        configurarVistaCursos();

        // 3. Vista Asistencia
        viewAsistencia = inflater.inflate(R.layout.fragment_asistencia, fragmentContainer, false);
        viewAsistencia.findViewById(R.id.btn_filter_asistencia).setOnClickListener(v -> mostrarFiltroAsistenciasDialog());
        cargarAsistenciaAsync();

        // 4. Vista Notas
        viewNotas = inflater.inflate(R.layout.fragment_notas, fragmentContainer, false);
        viewNotas.findViewById(R.id.btn_filter_notas).setOnClickListener(v -> mostrarFiltroNotasDialog());
        cargarNotasAsync(viewNotas.findViewById(R.id.container_notas));

        // 5. Vista Más
        viewMas = inflater.inflate(R.layout.fragment_mas, fragmentContainer, false);
        configurarVistaMas(viewMas);
    }

    private void mostrarTab(int index) {
        currentTab = index;
        fragmentContainer.removeAllViews();

        int colorActivo = getResources().getColor(R.color.primary_violet);
        int colorInactivo = 0xFF646873;

        if (haloAnimator != null) {
            haloAnimator.cancel();
        }

        // Resetear estilos visuales, fondo y halos
        FrameLayout[] tabs = {tabInicio, tabCursos, tabAsistencia, tabNotas, tabMas};
        android.widget.ImageView[] icons = {iconInicio, iconCursos, iconAsistencia, iconNotas, iconMas};
        View[] halos = {haloInicio, haloCursos, haloAsistencia, haloNotas, haloMas};

        for (int i = 0; i < tabs.length; i++) {
            tabs[i].setBackground(null);
            icons[i].setColorFilter(colorInactivo);
            halos[i].setVisibility(View.INVISIBLE);
        }

        switch (index) {
            case 0: fragmentContainer.addView(viewInicio); break;
            case 1: fragmentContainer.addView(viewCursos); break;
            case 2: fragmentContainer.addView(viewAsistencia); break;
            case 3: fragmentContainer.addView(viewNotas); break;
            case 4: fragmentContainer.addView(viewMas); break;
        }

        FrameLayout tabActiva = tabs[index];
        android.widget.ImageView iconActivo = icons[index];
        View haloActivo = halos[index];

        tabActiva.setBackground(null);
        iconActivo.setColorFilter(colorActivo);
        haloActivo.setVisibility(View.VISIBLE);

        if (animacionesHabilitadas()) {
            // Rebote suave del icono al activar
            iconActivo.setScaleX(0.85f);
            iconActivo.setScaleY(0.85f);
            iconActivo.animate().scaleX(1.05f).scaleY(1.05f).setDuration(250)
                    .setInterpolator(new android.view.animation.OvershootInterpolator(1.8f)).start();

            // Halo que respira en bucle bajo el icono activo (1.9s)
            haloAnimator = ObjectAnimator.ofPropertyValuesHolder(
                    haloActivo,
                    PropertyValuesHolder.ofFloat("scaleX", 0.85f, 1.25f, 0.85f),
                    PropertyValuesHolder.ofFloat("scaleY", 0.85f, 1.25f, 0.85f),
                    PropertyValuesHolder.ofFloat("alpha", 0.45f, 0.95f, 0.45f)
            );
            haloAnimator.setDuration(1900);
            haloAnimator.setRepeatCount(ValueAnimator.INFINITE);
            haloAnimator.start();
        }
    }

    private boolean animacionesHabilitadas() {
        try {
            float scale = Settings.Global.getFloat(getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
            return scale > 0f;
        } catch (Exception e) {
            return true;
        }
    }

    private void configurarVistaCursos() {
        LinearLayout container = viewCursos.findViewById(R.id.container_cursos);
        View btnSearch = viewCursos.findViewById(R.id.btn_search_cursos);
        EditText etSearch = viewCursos.findViewById(R.id.et_search_cursos);
        TextView chipCursos = viewCursos.findViewById(R.id.chip_total_cursos);
        TextView chipCreditos = viewCursos.findViewById(R.id.chip_total_creditos);

        btnSearch.setOnClickListener(v -> {
            if (etSearch.getVisibility() == View.GONE) {
                etSearch.setVisibility(View.VISIBLE);
                if (animacionesHabilitadas()) {
                    etSearch.setAlpha(0f);
                    etSearch.animate().alpha(1f).setDuration(300).start();
                }
                etSearch.requestFocus();
            } else {
                etSearch.setText("");
                etSearch.setVisibility(View.GONE);
            }
        });

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void afterTextChanged(Editable s) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String q = s.toString().toLowerCase().trim();
                for (int i = 0; i < container.getChildCount(); i++) {
                    View card = container.getChildAt(i);
                    String tag = (String) card.getTag();
                    if (tag != null) {
                        boolean match = q.isEmpty() || tag.toLowerCase().contains(q);
                        if (animacionesHabilitadas()) {
                            card.animate().alpha(match ? 1f : 0.2f).setDuration(200).start();
                        } else {
                            card.setAlpha(match ? 1f : 0.2f);
                        }
                    }
                }
            }
        });

        cargarCursosAsync(container, chipCursos, chipCreditos);
    }

    private void animarConteoChip(TextView tv, int target, String sufijo) {
        if (!animacionesHabilitadas()) {
            tv.setText(target + " " + sufijo);
            return;
        }
        ValueAnimator animator = ValueAnimator.ofInt(0, target);
        animator.setDuration(800);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(anim -> tv.setText(anim.getAnimatedValue() + " " + sufijo));
        animator.start();
    }

    private void aplicarEfectoPulsacion(View card) {
        card.setOnTouchListener((v, event) -> {
            if (!animacionesHabilitadas()) return false;
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(100).start();
            } else if (event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL) {
                v.animate().scaleX(1f).scaleY(1f).setDuration(150).start();
            }
            return false;
        });
    }

    private void cargarCursosAsync(LinearLayout container, TextView chipCursos, TextView chipCreditos) {
        CampusRepository.getInstance().ejecutarAsync(
                () -> CampusRepository.getInstance().getCursos("token"),
                new CampusRepository.RepositoryCallback<List<Curso>>() {
                    @Override
                    public void onSuccess(List<Curso> cursos, boolean esFallback) {
                        runOnUiThread(() -> {
                            container.removeAllViews();
                            int totalCreditos = 0;
                            for (Curso c : cursos) totalCreditos += c.getCreditos();
                            animarConteoChip(chipCursos, cursos.size(), "cursos");
                            animarConteoChip(chipCreditos, totalCreditos, "créditos");

                            for (int i = 0; i < cursos.size(); i++) {
                                Curso curso = cursos.get(i);
                                boolean esHoy = (i == 0); // Primera tarjeta es Hoy (Grafito)

                                LinearLayout card = new LinearLayout(DashboardActivity.this);
                                card.setOrientation(LinearLayout.VERTICAL);
                                card.setPadding(44, 40, 44, 40);
                                card.setBackgroundResource(esHoy ? R.drawable.bg_card_next_class : R.drawable.bg_card_white);
                                card.setElevation(esHoy ? 8f : 3f);
                                card.setTag(curso.getNombre() + " " + curso.getDocente() + " " + curso.getCodigo());
                                card.setClickable(true);
                                card.setFocusable(true);

                                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                                lp.setMargins(0, 0, 0, 32);
                                card.setLayoutParams(lp);

                                // Fila superior: Icono de color + Código + Pill Créditos
                                LinearLayout topRow = new LinearLayout(DashboardActivity.this);
                                topRow.setOrientation(LinearLayout.HORIZONTAL);
                                topRow.setGravity(android.view.Gravity.CENTER_VERTICAL);

                                LinearLayout iconBox = new LinearLayout(DashboardActivity.this);
                                LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(104, 104);
                                iconBox.setLayoutParams(iconLp);
                                iconBox.setGravity(android.view.Gravity.CENTER);
                                if (i == 0) iconBox.setBackgroundResource(R.drawable.bg_icon_ia_violet);
                                else if (i == 1) iconBox.setBackgroundResource(R.drawable.bg_icon_curso_teal);
                                else iconBox.setBackgroundResource(R.drawable.bg_icon_curso_amber);

                                TextView tvIcon = new TextView(DashboardActivity.this);
                                tvIcon.setText(i == 0 ? "✦" : (i == 1 ? "🗄️" : "📱"));
                                tvIcon.setTextColor(0xFFFFFFFF);
                                tvIcon.setTextSize(18f);
                                iconBox.addView(tvIcon);

                                LinearLayout codeCol = new LinearLayout(DashboardActivity.this);
                                codeCol.setOrientation(LinearLayout.VERTICAL);
                                LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                                colLp.setMargins(26, 0, 12, 0);
                                codeCol.setLayoutParams(colLp);

                                TextView tvCod = new TextView(DashboardActivity.this);
                                tvCod.setText(curso.getCodigo() + " · " + curso.getSeccion().toUpperCase());
                                tvCod.setTextColor(esHoy ? 0xFF8BCAC3 : getResources().getColor(R.color.text_secondary));
                                tvCod.setTextSize(11f);
                                tvCod.setTypeface(null, Typeface.BOLD);
                                codeCol.addView(tvCod);

                                if (esHoy) {
                                    LinearLayout hoyRow = new LinearLayout(DashboardActivity.this);
                                    hoyRow.setOrientation(LinearLayout.HORIZONTAL);
                                    hoyRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
                                    hoyRow.setPadding(0, 4, 0, 0);

                                    View dot = new View(DashboardActivity.this);
                                    LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(16, 16);
                                    dotLp.setMargins(0, 0, 12, 0);
                                    dot.setLayoutParams(dotLp);
                                    dot.setBackgroundResource(R.drawable.bg_dot_amber);

                                    // Animación punto pulsante ámbar en bucle
                                    if (animacionesHabilitadas()) {
                                        ObjectAnimator pulse = ObjectAnimator.ofPropertyValuesHolder(
                                                dot,
                                                PropertyValuesHolder.ofFloat("scaleX", 1f, 1.35f, 1f),
                                                PropertyValuesHolder.ofFloat("scaleY", 1f, 1.35f, 1f),
                                                PropertyValuesHolder.ofFloat("alpha", 1f, 0.45f, 1f)
                                        );
                                        pulse.setDuration(1200);
                                        pulse.setRepeatCount(ValueAnimator.INFINITE);
                                        pulse.start();
                                    }

                                    TextView tvHoy = new TextView(DashboardActivity.this);
                                    tvHoy.setText("HOY · 08:00");
                                    tvHoy.setTextColor(0xFFD99A4A);
                                    tvHoy.setTextSize(11f);
                                    tvHoy.setTypeface(null, Typeface.BOLD);

                                    hoyRow.addView(dot);
                                    hoyRow.addView(tvHoy);
                                    codeCol.addView(hoyRow);
                                }

                                TextView tvCred = new TextView(DashboardActivity.this);
                                tvCred.setText(curso.getCreditos() + " créditos");
                                tvCred.setTextSize(11f);
                                tvCred.setTypeface(null, Typeface.BOLD);
                                tvCred.setPadding(24, 10, 24, 10);
                                if (esHoy) {
                                    tvCred.setTextColor(0xFFE4E2ED);
                                    tvCred.setBackgroundResource(R.drawable.bg_pill_dark);
                                } else {
                                    tvCred.setTextColor(getResources().getColor(R.color.primary_violet));
                                    tvCred.setBackgroundResource(R.drawable.bg_pill_ciclo);
                                }

                                topRow.addView(iconBox);
                                topRow.addView(codeCol);
                                topRow.addView(tvCred);
                                card.addView(topRow);

                                // Nombre del Curso
                                TextView tvNom = new TextView(DashboardActivity.this);
                                tvNom.setText(curso.getNombre());
                                tvNom.setTextColor(esHoy ? 0xFFFFFFFF : getResources().getColor(R.color.text_primary));
                                tvNom.setTextSize(17f);
                                tvNom.setTypeface(null, Typeface.BOLD);
                                tvNom.setPadding(0, 26, 0, 20);
                                card.addView(tvNom);

                                // Fila Docente
                                LinearLayout docRow = new LinearLayout(DashboardActivity.this);
                                docRow.setOrientation(LinearLayout.HORIZONTAL);
                                docRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
                                docRow.setPadding(0, 0, 0, 24);

                                TextView tvDocAv = new TextView(DashboardActivity.this);
                                String[] partes = curso.getDocente().split(" ");
                                String iniciales = partes.length >= 2 ? ("" + partes[1].charAt(0) + (partes.length > 2 ? partes[2].charAt(0) : "")).toUpperCase() : "DO";
                                tvDocAv.setText(iniciales);
                                tvDocAv.setTextSize(10f);
                                tvDocAv.setTypeface(null, Typeface.BOLD);
                                tvDocAv.setGravity(android.view.Gravity.CENTER);
                                LinearLayout.LayoutParams avLp = new LinearLayout.LayoutParams(64, 64);
                                avLp.setMargins(0, 0, 20, 0);
                                tvDocAv.setLayoutParams(avLp);
                                if (esHoy) {
                                    tvDocAv.setTextColor(0xFFFFFFFF);
                                    tvDocAv.setBackgroundResource(R.drawable.bg_avatar_docente);
                                } else {
                                    tvDocAv.setTextColor(getResources().getColor(R.color.primary_violet));
                                    tvDocAv.setBackgroundResource(R.drawable.bg_avatar_violet_light);
                                }

                                TextView tvDoc = new TextView(DashboardActivity.this);
                                tvDoc.setText(curso.getDocente());
                                tvDoc.setTextColor(esHoy ? 0xFFFFFFFF : getResources().getColor(R.color.text_primary));
                                tvDoc.setTextSize(13f);
                                tvDoc.setTypeface(null, Typeface.BOLD);
                                LinearLayout.LayoutParams docLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                                tvDoc.setLayoutParams(docLp);

                                TextView tvRoleDoc = new TextView(DashboardActivity.this);
                                tvRoleDoc.setText("DOCENTE");
                                tvRoleDoc.setTextColor(esHoy ? 0xFF8F94A2 : getResources().getColor(R.color.text_muted));
                                tvRoleDoc.setTextSize(10f);
                                tvRoleDoc.setTypeface(null, Typeface.BOLD);

                                docRow.addView(tvDocAv);
                                docRow.addView(tvDoc);
                                docRow.addView(tvRoleDoc);
                                card.addView(docRow);

                                // Fila inferior: Chips de días + Horario + Aula
                                LinearLayout bottomRow = new LinearLayout(DashboardActivity.this);
                                bottomRow.setOrientation(LinearLayout.HORIZONTAL);
                                bottomRow.setGravity(android.view.Gravity.CENTER_VERTICAL);

                                String[] dias = (i == 0) ? new String[]{"Lun", "Mié"} : (i == 1 ? new String[]{"Mar", "Jue"} : new String[]{"Vie"});
                                for (String d : dias) {
                                    TextView tvDia = new TextView(DashboardActivity.this);
                                    tvDia.setText(d);
                                    tvDia.setTextSize(11f);
                                    tvDia.setTypeface(null, Typeface.BOLD);
                                    tvDia.setPadding(22, 8, 22, 8);
                                    LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                                            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                                    dLp.setMargins(0, 0, 12, 0);
                                    tvDia.setLayoutParams(dLp);

                                    if (esHoy) {
                                        tvDia.setTextColor(0xFFFFFFFF);
                                        tvDia.setBackgroundResource(R.drawable.bg_pill_dark);
                                    } else if (i == 1) {
                                        tvDia.setTextColor(0xFF2F7F75);
                                        tvDia.setBackgroundResource(R.drawable.bg_pill_teal);
                                    } else {
                                        tvDia.setTextColor(0xFF8A5818);
                                        tvDia.setBackgroundResource(R.drawable.bg_pill_demo);
                                    }
                                    bottomRow.addView(tvDia);
                                }

                                TextView tvMeta = new TextView(DashboardActivity.this);
                                tvMeta.setText("🕒 " + curso.getHorario() + "  📍 " + curso.getAula());
                                tvMeta.setTextColor(esHoy ? 0xFFBFC1C7 : getResources().getColor(R.color.text_secondary));
                                tvMeta.setTextSize(11f);
                                bottomRow.addView(tvMeta);

                                card.addView(bottomRow);
                                aplicarEfectoPulsacion(card);

                                // Entrada escalonada: sube 16px con fundido, 70ms entre tarjetas, 550ms duración
                                if (animacionesHabilitadas()) {
                                    card.setAlpha(0f);
                                    card.setTranslationY(24f);
                                    card.animate()
                                            .alpha(1f)
                                            .translationY(0f)
                                            .setDuration(550)
                                            .setStartDelay(i * 70L)
                                            .setInterpolator(new DecelerateInterpolator())
                                            .start();
                                }

                                container.addView(card);
                            }
                        });
                    }
                    @Override
                    public void onError(Exception error) {}
                }
        );
    }

    private void cargarAsistenciaAsync() {
        TextView tvHeader = viewAsistencia.findViewById(R.id.tv_asistencia_resumen_header);
        LinearLayout container = viewAsistencia.findViewById(R.id.container_asistencias);
        pe.monitorcampus.android.ui.AsistenciaRingView ringView = viewAsistencia.findViewById(R.id.asistencia_ring_view);
        TextView tvCheck = viewAsistencia.findViewById(R.id.tv_ring_check);
        TextView tvPctHero = viewAsistencia.findViewById(R.id.tv_asistencia_pct_hero);
        TextView tvPres = viewAsistencia.findViewById(R.id.tv_count_presentes);
        TextView tvTard = viewAsistencia.findViewById(R.id.tv_count_tardanzas);
        TextView tvFalt = viewAsistencia.findViewById(R.id.tv_count_faltas);
        View cardHero = viewAsistencia.findViewById(R.id.card_hero_asistencia);

        CampusRepository.getInstance().ejecutarAsync(
                () -> CampusRepository.getInstance().getAsistencias("token", null),
                new CampusRepository.RepositoryCallback<AsistenciaResumen>() {
                    @Override
                    public void onSuccess(AsistenciaResumen resumen, boolean esFallback) {
                        runOnUiThread(() -> {
                            tvHeader.setText(resumen.getTotalSesiones() + " sesiones registradas · periodo 2026-II");

                            boolean anim = animacionesHabilitadas();
                            // 1. Entrada escalonada de la tarjeta grafito
                            if (anim) {
                                cardHero.setAlpha(0f);
                                cardHero.setTranslationY(24f);
                                cardHero.animate().alpha(1f).translationY(0f).setDuration(550)
                                        .setInterpolator(new DecelerateInterpolator()).start();
                            }

                            // 2. Anillo se dibuja de 0 a 96% en 1.1s y el check aparece al final con rebote
                            ringView.setPercentage((float) resumen.getPorcentajeAsistencia(), anim, () -> {
                                if (anim) {
                                    tvCheck.setScaleX(0.4f);
                                    tvCheck.setScaleY(0.4f);
                                    tvCheck.animate().alpha(1f).scaleX(1f).scaleY(1f)
                                            .setDuration(300)
                                            .setInterpolator(new android.view.animation.OvershootInterpolator(2.0f))
                                            .start();
                                } else {
                                    tvCheck.setAlpha(1f);
                                }
                            });

                            // 3. Contadores: 96.0% con el anillo (1100ms), y 4, 1, 0 en 800ms
                            if (anim) {
                                ValueAnimator pctAnim = ValueAnimator.ofFloat(0f, (float) resumen.getPorcentajeAsistencia());
                                pctAnim.setDuration(1100);
                                pctAnim.setInterpolator(new DecelerateInterpolator());
                                pctAnim.addUpdateListener(a -> tvPctHero.setText(String.format("%.1f%%", (float) a.getAnimatedValue())));
                                pctAnim.start();

                                animarConteoChip(tvPres, resumen.getTotalPresentes(), "");
                                animarConteoChip(tvTard, resumen.getTotalTardanzas(), "");
                                animarConteoChip(tvFalt, resumen.getTotalFaltas(), "");
                            } else {
                                tvPctHero.setText(String.format("%.1f%%", resumen.getPorcentajeAsistencia()));
                                tvPres.setText(String.valueOf(resumen.getTotalPresentes()));
                                tvTard.setText(String.valueOf(resumen.getTotalTardanzas()));
                                tvFalt.setText(String.valueOf(resumen.getTotalFaltas()));
                            }

                            // 4. Filas del historial
                            container.removeAllViews();
                            List<AsistenciaRegistro> registros = resumen.getRegistros();
                            String[] diasSemana = {"Mié", "Jue", "Vie", "Sáb", "Dom"};
                            for (int i = 0; i < registros.size(); i++) {
                                AsistenciaRegistro reg = registros.get(i);
                                boolean esTardanza = "TARDANZA".equalsIgnoreCase(reg.getEstado());

                                LinearLayout row = new LinearLayout(DashboardActivity.this);
                                row.setOrientation(LinearLayout.HORIZONTAL);
                                row.setGravity(android.view.Gravity.CENTER_VERTICAL);
                                row.setPadding(32, 26, 32, 26);
                                row.setBackgroundResource(esTardanza ? R.drawable.bg_card_tardanza : R.drawable.bg_card_white);
                                row.setElevation(2f);
                                row.setClickable(true);
                                row.setFocusable(true);

                                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                                lp.setMargins(0, 0, 0, 20);
                                row.setLayoutParams(lp);

                                // Caja de Fecha (NOV 18)
                                LinearLayout dateBox = new LinearLayout(DashboardActivity.this);
                                dateBox.setOrientation(LinearLayout.VERTICAL);
                                dateBox.setGravity(android.view.Gravity.CENTER);
                                LinearLayout.LayoutParams dbLp = new LinearLayout.LayoutParams(112, 112);
                                dbLp.setMargins(0, 0, 28, 0);
                                dateBox.setLayoutParams(dbLp);
                                dateBox.setBackgroundResource(esTardanza ? R.drawable.bg_date_amber : R.drawable.bg_date_teal);

                                TextView tvMes = new TextView(DashboardActivity.this);
                                tvMes.setText("NOV");
                                tvMes.setTextSize(9f);
                                tvMes.setTypeface(null, Typeface.BOLD);
                                tvMes.setTextColor(esTardanza ? 0xFF8A5818 : 0xFF2F7F75);

                                TextView tvDiaNum = new TextView(DashboardActivity.this);
                                String diaNum = reg.getFecha().length() >= 10 ? reg.getFecha().substring(8, 10) : String.valueOf(18 + i);
                                tvDiaNum.setText(diaNum);
                                tvDiaNum.setTextSize(17f);
                                tvDiaNum.setTypeface(null, Typeface.BOLD);
                                tvDiaNum.setTextColor(esTardanza ? 0xFF8A5818 : 0xFF2F7F75);

                                dateBox.addView(tvMes);
                                dateBox.addView(tvDiaNum);

                                // Centro: Nombre curso + hora
                                LinearLayout centerCol = new LinearLayout(DashboardActivity.this);
                                centerCol.setOrientation(LinearLayout.VERTICAL);
                                LinearLayout.LayoutParams ccLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                                centerCol.setLayoutParams(ccLp);

                                TextView tvCurso = new TextView(DashboardActivity.this);
                                tvCurso.setText(reg.getCursoNombre());
                                tvCurso.setTextColor(getResources().getColor(R.color.text_primary));
                                tvCurso.setTextSize(14f);
                                tvCurso.setTypeface(null, Typeface.BOLD);

                                TextView tvHora = new TextView(DashboardActivity.this);
                                String diaTxt = i < diasSemana.length ? diasSemana[i] : "Lun";
                                tvHora.setText("🕒 " + diaTxt + " · " + reg.getHoraRegistro());
                                tvHora.setTextColor(getResources().getColor(R.color.text_secondary));
                                tvHora.setTextSize(11f);
                                tvHora.setPadding(0, 4, 0, 0);

                                centerCol.addView(tvCurso);
                                centerCol.addView(tvHora);

                                // Píldora de estado
                                TextView tvBadge = new TextView(DashboardActivity.this);
                                tvBadge.setText(esTardanza ? "!  TARDANZA" : "✓  PRESENTE");
                                tvBadge.setTextSize(10f);
                                tvBadge.setTypeface(null, Typeface.BOLD);
                                tvBadge.setPadding(24, 12, 24, 12);
                                if (esTardanza) {
                                    tvBadge.setTextColor(0xFF8A5818);
                                    tvBadge.setBackgroundResource(R.drawable.bg_pill_demo);
                                    if (anim) {
                                        ObjectAnimator pulseTard = ObjectAnimator.ofFloat(tvBadge, "alpha", 1f, 0.5f, 1f);
                                        pulseTard.setDuration(1400);
                                        pulseTard.setRepeatCount(ValueAnimator.INFINITE);
                                        pulseTard.start();
                                    }
                                } else {
                                    tvBadge.setTextColor(0xFF2F7F75);
                                    tvBadge.setBackgroundResource(R.drawable.bg_pill_teal);
                                }

                                row.addView(dateBox);
                                row.addView(centerCol);
                                row.addView(tvBadge);

                                // 6. Pulsación de filas (-4% al tocar)
                                aplicarEfectoPulsacion(row);

                                // 1. Entrada escalonada de cada fila (70ms diferencia)
                                if (anim) {
                                    row.setAlpha(0f);
                                    row.setTranslationY(24f);
                                    row.animate()
                                            .alpha(1f)
                                            .translationY(0f)
                                            .setDuration(550)
                                            .setStartDelay((i + 1) * 70L)
                                            .setInterpolator(new DecelerateInterpolator())
                                            .start();
                                }

                                container.addView(row);
                            }
                        });
                    }
                    @Override
                    public void onError(Exception error) {}
                }
        );
    }

    private List<NotaCurso> listaNotasCache;
    private int notaExpandidaIndex = 0;

    private void cargarNotasAsync(LinearLayout container) {
        CampusRepository.getInstance().ejecutarAsync(
                () -> CampusRepository.getInstance().getNotas("token", null),
                new CampusRepository.RepositoryCallback<List<NotaCurso>>() {
                    @Override
                    public void onSuccess(List<NotaCurso> notas, boolean esFallback) {
                        runOnUiThread(() -> {
                            listaNotasCache = notas;
                            renderizarNotasAcordeon(container, true);
                        });
                    }
                    @Override
                    public void onError(Exception error) {}
                }
        );
    }

    private void renderizarNotasAcordeon(LinearLayout container, boolean animarEntrada) {
        if (listaNotasCache == null) return;
        container.removeAllViews();
        boolean anim = animarEntrada && animacionesHabilitadas();

        for (int i = 0; i < listaNotasCache.size(); i++) {
            final int idx = i;
            NotaCurso nota = listaNotasCache.get(i);
            boolean esExpandida = (i == notaExpandidaIndex);

            View card = esExpandida
                    ? crearTarjetaNotaExpandida(nota, i, anim)
                    : crearTarjetaNotaCompacta(nota, i, anim);

            card.setOnClickListener(v -> {
                if (notaExpandidaIndex != idx) {
                    notaExpandidaIndex = idx;
                    renderizarNotasAcordeon(container, false);
                }
            });

            container.addView(card);
        }
    }

    private View crearTarjetaNotaExpandida(NotaCurso nota, int index, boolean anim) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(44, 40, 44, 40);
        card.setBackgroundResource(R.drawable.bg_card_next_class);
        card.setElevation(8f);
        card.setClickable(true);
        card.setFocusable(true);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, 28);
        card.setLayoutParams(lp);

        // Fila superior: Info curso + Anillo Promedio
        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(android.view.Gravity.CENTER_VERTICAL);

        LinearLayout leftCol = new LinearLayout(this);
        leftCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        leftLp.setMargins(0, 0, 16, 0);
        leftCol.setLayoutParams(leftLp);

        TextView tvCod = new TextView(this);
        tvCod.setText("INF-401 · SECCIÓN A");
        tvCod.setTextColor(0xFF8BCAC3);
        tvCod.setTextSize(10f);
        tvCod.setTypeface(null, Typeface.BOLD);

        TextView tvNombre = new TextView(this);
        tvNombre.setText(nota.getCursoNombre());
        tvNombre.setTextColor(0xFFFFFFFF);
        tvNombre.setTextSize(17f);
        tvNombre.setTypeface(null, Typeface.BOLD);
        tvNombre.setPadding(0, 6, 0, 14);

        TextView tvEstado = new TextView(this);
        tvEstado.setText("Aprobando");
        tvEstado.setTextColor(0xFF8BCAC3);
        tvEstado.setTextSize(10f);
        tvEstado.setTypeface(null, Typeface.BOLD);
        tvEstado.setPadding(22, 8, 22, 8);
        tvEstado.setBackgroundResource(R.drawable.bg_pill_cumplimiento_dark);
        LinearLayout.LayoutParams estLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tvEstado.setLayoutParams(estLp);

        leftCol.addView(tvCod);
        leftCol.addView(tvNombre);
        leftCol.addView(tvEstado);

        // Anillo derecho con Promedio
        android.widget.FrameLayout ringBox = new android.widget.FrameLayout(this);
        LinearLayout.LayoutParams rbLp = new LinearLayout.LayoutParams(190, 190);
        ringBox.setLayoutParams(rbLp);

        pe.monitorcampus.android.ui.AsistenciaRingView ring = new pe.monitorcampus.android.ui.AsistenciaRingView(this);
        ring.setLayoutParams(new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout centerTxt = new LinearLayout(this);
        centerTxt.setOrientation(LinearLayout.VERTICAL);
        centerTxt.setGravity(android.view.Gravity.CENTER);
        android.widget.FrameLayout.LayoutParams ctLp = new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                android.view.Gravity.CENTER);
        centerTxt.setLayoutParams(ctLp);

        TextView tvPromVal = new TextView(this);
        tvPromVal.setText("0.00");
        tvPromVal.setTextColor(0xFFFFFFFF);
        tvPromVal.setTextSize(16f);
        tvPromVal.setTypeface(null, Typeface.BOLD);
        tvPromVal.setGravity(android.view.Gravity.CENTER);

        TextView tvPromLbl = new TextView(this);
        tvPromLbl.setText("PROMEDIO");
        tvPromLbl.setTextColor(0xFF8F94A2);
        tvPromLbl.setTextSize(8f);
        tvPromLbl.setTypeface(null, Typeface.BOLD);
        tvPromLbl.setGravity(android.view.Gravity.CENTER);

        centerTxt.addView(tvPromVal);
        centerTxt.addView(tvPromLbl);
        ringBox.addView(ring);
        ringBox.addView(centerTxt);

        topRow.addView(leftCol);
        topRow.addView(ringBox);
        card.addView(topRow);

        // Animar anillo y contador de promedio
        float pctRing = (float) (nota.getPromedioActual() / 20.0 * 100.0);
        ring.setPercentage(pctRing, anim, null);
        if (anim) {
            ValueAnimator promAnim = ValueAnimator.ofFloat(0f, (float) nota.getPromedioActual());
            promAnim.setDuration(1100);
            promAnim.setInterpolator(new DecelerateInterpolator());
            promAnim.addUpdateListener(a -> tvPromVal.setText(String.format("%.2f", (float) a.getAnimatedValue())));
            promAnim.start();
        } else {
            tvPromVal.setText(String.format("%.2f", nota.getPromedioActual()));
        }

        View div = new View(this);
        div.setBackgroundColor(0xFF2E3342);
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 2);
        divLp.setMargins(0, 28, 0, 24);
        div.setLayoutParams(divLp);
        card.addView(div);

        // Desglose de los 4 rubros con barras de progreso
        int[] coloresRubro = {0xFF6556A8, 0xFF3E9C91, 0xFFD99A4A, 0xFFC07366};
        String[] iconosRubro = {"📄", "📋", "⚗️", "🎓"};
        List<EvaluacionItem> evs = nota.getEvaluaciones();
        for (int j = 0; j < evs.size(); j++) {
            EvaluacionItem ev = evs.get(j);
            int color = coloresRubro[j % coloresRubro.length];
            String ico = iconosRubro[j % iconosRubro.length];

            LinearLayout evRow = new LinearLayout(this);
            evRow.setOrientation(LinearLayout.HORIZONTAL);
            evRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams evLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            evLp.setMargins(0, 0, 0, 22);
            evRow.setLayoutParams(evLp);

            TextView tvIco = new TextView(this);
            tvIco.setText(ico);
            tvIco.setTextSize(14f);
            tvIco.setGravity(android.view.Gravity.CENTER);
            LinearLayout.LayoutParams icoLp = new LinearLayout.LayoutParams(76, 76);
            icoLp.setMargins(0, 0, 22, 0);
            tvIco.setLayoutParams(icoLp);
            tvIco.setBackgroundResource(R.drawable.bg_pill_dark);

            LinearLayout midCol = new LinearLayout(this);
            midCol.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams midLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            midLp.setMargins(0, 0, 16, 0);
            midCol.setLayoutParams(midLp);

            TextView tvTitulo = new TextView(this);
            tvTitulo.setText(ev.getConcepto() + " (" + (int) ev.getPesoPorcentaje() + "%)");
            tvTitulo.setTextColor(0xFFFFFFFF);
            tvTitulo.setTextSize(12f);
            tvTitulo.setTypeface(null, Typeface.BOLD);

            // Barra de progreso
            android.widget.FrameLayout barBg = new android.widget.FrameLayout(this);
            LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 12);
            barLp.setMargins(0, 10, 0, 0);
            barBg.setLayoutParams(barLp);
            barBg.setBackgroundColor(0xFF2E3342);

            View barFill = new View(this);
            barFill.setBackgroundColor(color);
            int widthFill = (int) ((ev.getNota() / 20.0) * 420);
            barFill.setLayoutParams(new android.widget.FrameLayout.LayoutParams(widthFill, LinearLayout.LayoutParams.MATCH_PARENT));
            barBg.addView(barFill);

            midCol.addView(tvTitulo);
            midCol.addView(barBg);

            TextView tvNotaVal = new TextView(this);
            tvNotaVal.setText(String.format("%.1f", ev.getNota()));
            tvNotaVal.setTextColor(0xFFFFFFFF);
            tvNotaVal.setTextSize(16f);
            tvNotaVal.setTypeface(null, Typeface.BOLD);

            evRow.addView(tvIco);
            evRow.addView(midCol);
            evRow.addView(tvNotaVal);
            card.addView(evRow);
        }

        aplicarEfectoPulsacion(card);
        if (anim) {
            card.setAlpha(0f);
            card.setTranslationY(24f);
            card.animate().alpha(1f).translationY(0f).setDuration(550)
                    .setStartDelay(index * 70L)
                    .setInterpolator(new DecelerateInterpolator()).start();
        }
        return card;
    }

    private View crearTarjetaNotaCompacta(NotaCurso nota, int index, boolean anim) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(android.view.Gravity.CENTER_VERTICAL);
        card.setPadding(36, 32, 36, 32);
        card.setBackgroundResource(R.drawable.bg_card_white);
        card.setElevation(3f);
        card.setClickable(true);
        card.setFocusable(true);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, 24);
        card.setLayoutParams(lp);

        // Avatar con iniciales del curso
        TextView tvAv = new TextView(this);
        tvAv.setText(index == 1 ? "BD" : "MJ");
        tvAv.setTextColor(0xFFFFFFFF);
        tvAv.setTextSize(14f);
        tvAv.setTypeface(null, Typeface.BOLD);
        tvAv.setGravity(android.view.Gravity.CENTER);
        LinearLayout.LayoutParams avLp = new LinearLayout.LayoutParams(96, 96);
        avLp.setMargins(0, 0, 26, 0);
        tvAv.setLayoutParams(avLp);
        tvAv.setBackgroundResource(index == 1 ? R.drawable.bg_icon_curso_teal : R.drawable.bg_icon_curso_amber);

        LinearLayout midCol = new LinearLayout(this);
        midCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams midLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        midLp.setMargins(0, 0, 16, 0);
        midCol.setLayoutParams(midLp);

        TextView tvNom = new TextView(this);
        tvNom.setText(nota.getCursoNombre());
        tvNom.setTextColor(getResources().getColor(R.color.text_primary));
        tvNom.setTextSize(14f);
        tvNom.setTypeface(null, Typeface.BOLD);
        midCol.addView(tvNom);

        // Mini barritas de colores de los rubros
        LinearLayout miniBars = new LinearLayout(this);
        miniBars.setOrientation(LinearLayout.HORIZONTAL);
        miniBars.setPadding(0, 14, 0, 0);
        int[] cols = {0xFF6556A8, 0xFF3E9C91, 0xFFD99A4A, 0xFFC07366};
        for (int c = 0; c < 4; c++) {
            View b = new View(this);
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(44, 10);
            bLp.setMargins(0, 0, 10, 0);
            b.setLayoutParams(bLp);
            b.setBackgroundColor((index == 2 && c == 3) ? 0xFFE2E1DC : cols[c]);
            miniBars.addView(b);
        }
        midCol.addView(miniBars);

        LinearLayout rightCol = new LinearLayout(this);
        rightCol.setOrientation(LinearLayout.VERTICAL);
        rightCol.setGravity(android.view.Gravity.END);

        TextView tvProm = new TextView(this);
        tvProm.setText(String.format("%.2f", nota.getPromedioActual()));
        tvProm.setTextColor(index == 1 ? 0xFF3E9C91 : 0xFFD99A4A);
        tvProm.setTextSize(18f);
        tvProm.setTypeface(null, Typeface.BOLD);

        TextView tvLbl = new TextView(this);
        tvLbl.setText(index == 1 ? "PROMEDIO" : "PROM. PARCIAL");
        tvLbl.setTextColor(getResources().getColor(R.color.text_secondary));
        tvLbl.setTextSize(9f);
        tvLbl.setTypeface(null, Typeface.BOLD);

        rightCol.addView(tvProm);
        rightCol.addView(tvLbl);

        card.addView(tvAv);
        card.addView(midCol);
        card.addView(rightCol);

        aplicarEfectoPulsacion(card);
        if (anim) {
            card.setAlpha(0f);
            card.setTranslationY(24f);
            card.animate().alpha(1f).translationY(0f).setDuration(550)
                    .setStartDelay(index * 70L)
                    .setInterpolator(new DecelerateInterpolator()).start();
        }
        return card;
    }

    private void configurarVistaMas(View view) {
        TextView tvDesc = view.findViewById(R.id.tv_mas_perfil_desc);
        if (usuario != null) {
            tvDesc.setText(usuario.getNombreCompleto() + " (" + usuario.getIdentificador() + ")");
        }

        // 1. Carné Digital
        view.findViewById(R.id.item_mas_carne).setOnClickListener(v ->
                startActivity(new Intent(this, CarneDigitalActivity.class)));

        // 2. Recomendaciones IA
        view.findViewById(R.id.item_mas_recomendaciones).setOnClickListener(v ->
                startActivity(new Intent(this, RecomendacionesActivity.class)));

        // Rutas Inteligentes al Campus (Anexo 15)
        view.findViewById(R.id.item_mas_rutas).setOnClickListener(v ->
                startActivity(new Intent(this, RutasActivity.class)));

        // 3. Mi Perfil -> Abre la pantalla dedicada PerfilActivity
        view.findViewById(R.id.item_mas_perfil).setOnClickListener(v -> {
            Intent intent = new Intent(this, PerfilActivity.class);
            intent.putExtra("usuario", usuario);
            intent.putExtra("esModoDemo", esModoDemo);
            startActivity(intent);
        });

        // 4. Acerca de -> Abre el diálogo moderno estilizado
        view.findViewById(R.id.item_mas_acerca_de).setOnClickListener(v -> {
            View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_acerca_de, null);
            AlertDialog dialog = new AlertDialog.Builder(this)
                    .setView(dialogView)
                    .create();
            dialog.setCanceledOnTouchOutside(true);
            if (dialog.getWindow() != null) {
                dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            }
            dialogView.findViewById(R.id.btn_close_acerca_x).setOnClickListener(vw -> dialog.dismiss());
            dialogView.findViewById(R.id.btn_acerca_aceptar).setOnClickListener(vw -> dialog.dismiss());
            dialog.show();
        });

        // 5. Botón Cerrar Sesión
        view.findViewById(R.id.btn_mas_logout).setOnClickListener(v -> {
            new AlertDialog.Builder(this)
                    .setTitle("Cerrar Sesión")
                    .setMessage("¿Deseas salir de la aplicación?")
                    .setPositiveButton("Salir", (d, w) -> {
                        startActivity(new Intent(this, LoginActivity.class));
                        finish();
                    })
                    .setNegativeButton("Cancelar", null)
                    .show();
        });

        // Animaciones del Bento Grid
        aplicarAnimacionesBentoGrid(view);
    }

    private void aplicarAnimacionesBentoGrid(View view) {
        if (!animacionesHabilitadas()) return;

        // 1. Entrada escalonada de las 6 tarjetas
        View[] tarjetas = {
                view.findViewById(R.id.item_mas_carne),
                view.findViewById(R.id.item_mas_recomendaciones),
                view.findViewById(R.id.item_mas_perfil),
                view.findViewById(R.id.item_mas_rutas),
                view.findViewById(R.id.item_mas_acerca_de),
                view.findViewById(R.id.btn_mas_logout)
        };
        for (int i = 0; i < tarjetas.length; i++) {
            View card = tarjetas[i];
            card.setAlpha(0f);
            card.setTranslationY(24f);
            card.animate().alpha(1f).translationY(0f).setDuration(450)
                    .setStartDelay(i * 65L)
                    .setInterpolator(new DecelerateInterpolator()).start();
        }

        // 2. Sombra suave al presionar + Flecha que se desliza
        configurarToqueBento(view.findViewById(R.id.item_mas_carne), view.findViewById(R.id.arrow_carne), 8f);
        configurarToqueBento(view.findViewById(R.id.item_mas_recomendaciones), null, 4f);
        configurarToqueBento(view.findViewById(R.id.item_mas_perfil), null, 3f);
        configurarToqueBento(view.findViewById(R.id.item_mas_rutas), view.findViewById(R.id.arrow_rutas), 3f);
        configurarToqueBento(view.findViewById(R.id.item_mas_acerca_de), view.findViewById(R.id.arrow_acerca), 3f);

        // 3. Línea de escaneo en QR (Carné Digital)
        View scanLine = view.findViewById(R.id.qr_scan_line);
        ObjectAnimator scanAnim = ObjectAnimator.ofFloat(scanLine, "translationY", 0f, 180f);
        scanAnim.setDuration(1800);
        scanAnim.setRepeatMode(ValueAnimator.REVERSE);
        scanAnim.setRepeatCount(ValueAnimator.INFINITE);
        scanAnim.start();

        // 4. Pulso del ícono (Halo blanco en Recomendaciones IA)
        View haloIa = view.findViewById(R.id.ia_robot_halo);
        ObjectAnimator pulsoIa = ObjectAnimator.ofPropertyValuesHolder(
                haloIa,
                PropertyValuesHolder.ofFloat("scaleX", 0.85f, 1.35f, 0.85f),
                PropertyValuesHolder.ofFloat("scaleY", 0.85f, 1.35f, 0.85f),
                PropertyValuesHolder.ofFloat("alpha", 0.45f, 0.10f, 0.45f)
        );
        pulsoIa.setDuration(1900);
        pulsoIa.setRepeatCount(ValueAnimator.INFINITE);
        pulsoIa.start();

        // 5. Punto en vivo (ETA en ruta)
        View dotLive = view.findViewById(R.id.dot_eta_live);
        ObjectAnimator vivoAnim = ObjectAnimator.ofPropertyValuesHolder(
                dotLive,
                PropertyValuesHolder.ofFloat("scaleX", 1f, 1.45f, 1f),
                PropertyValuesHolder.ofFloat("scaleY", 1f, 1.45f, 1f),
                PropertyValuesHolder.ofFloat("alpha", 1f, 0.4f, 1f)
        );
        vivoAnim.setDuration(1300);
        vivoAnim.setRepeatCount(ValueAnimator.INFINITE);
        vivoAnim.start();
    }

    private void configurarToqueBento(View card, View arrow, float baseElevation) {
        card.setOnTouchListener((v, event) -> {
            if (!animacionesHabilitadas()) return false;
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                v.animate().scaleX(0.97f).scaleY(0.97f).setDuration(120).start();
                v.setElevation(1f);
                if (arrow != null) arrow.animate().translationX(8f).setDuration(120).start();
            } else if (event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL) {
                v.animate().scaleX(1f).scaleY(1f).setDuration(150).start();
                v.setElevation(baseElevation);
                if (arrow != null) arrow.animate().translationX(0f).setDuration(150).start();
            }
            return false;
        });
    }

    private void actualizarBadgeNotificaciones() {
        View badgeDot = viewInicio.findViewById(R.id.badge_notif_dot);
        if (badgeDot == null) return;
        int pendientes = pe.monitorcampus.android.data.NotificacionManager.getInstance().contarNoLeidas();
        if (pendientes > 0) {
            badgeDot.setVisibility(View.VISIBLE);
            badgeDot.setAlpha(1f);
            badgeDot.setScaleX(1f);
            badgeDot.setScaleY(1f);
        } else {
            badgeDot.setVisibility(View.GONE);
        }
    }

    private void mostrarNotificacionesDialog() {
        pe.monitorcampus.android.data.NotificacionManager manager = pe.monitorcampus.android.data.NotificacionManager.getInstance();
        java.util.List<pe.monitorcampus.android.model.NotificacionCampus> todas = manager.obtenerTodasOrdenadas();

        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_notificaciones, null);
        LinearLayout container = dialogView.findViewById(R.id.container_notificaciones_items);
        TextView tvEmpty = dialogView.findViewById(R.id.tv_notifs_empty);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();
        dialog.setCanceledOnTouchOutside(true);

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        if (todas.isEmpty()) {
            container.setVisibility(View.GONE);
            tvEmpty.setVisibility(View.VISIBLE);
        } else {
            container.setVisibility(View.VISIBLE);
            tvEmpty.setVisibility(View.GONE);

            boolean headerSinLeerAgregado = false;
            boolean headerLeidasAgregado = false;

            for (int i = 0; i < todas.size(); i++) {
                pe.monitorcampus.android.model.NotificacionCampus n = todas.get(i);
                boolean noLeida = !n.isLeida();

                if (noLeida && !headerSinLeerAgregado) {
                    container.addView(crearHeaderSeccionNotif("Notificaciones sin Leer"));
                    headerSinLeerAgregado = true;
                } else if (!noLeida && !headerLeidasAgregado) {
                    container.addView(crearHeaderSeccionNotif("Notificaciones Leídas"));
                    headerLeidasAgregado = true;
                }

                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(android.view.Gravity.CENTER_VERTICAL);
                row.setPadding(20, 22, 20, 22);
                row.setBackgroundColor(noLeida ? 0xFFEEEAF8 : 0xFFFFFFFF);
                row.setAlpha(noLeida ? 1.0f : 0.60f);
                row.setClickable(true);
                row.setFocusable(true);

                android.widget.ImageView iv = new android.widget.ImageView(this);
                LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(60, 60);
                ivLp.setMargins(8, 0, 24, 0);
                iv.setLayoutParams(ivLp);

                if ("IA".equals(n.getTipo())) {
                    iv.setImageResource(R.drawable.ic_notif_star);
                    iv.setColorFilter(0xFFD99A4A);
                } else if ("CLASE".equals(n.getTipo())) {
                    iv.setImageResource(R.drawable.ic_notif_clock);
                    iv.setColorFilter(0xFF3E9C91);
                } else {
                    iv.setImageResource(R.drawable.ic_notif_warning);
                    iv.setColorFilter(0xFFC07366);
                }

                LinearLayout textCol = new LinearLayout(this);
                textCol.setOrientation(LinearLayout.VERTICAL);
                textCol.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

                if (noLeida) {
                    TextView tvTag = new TextView(this);
                    tvTag.setText("● NUEVA · PRIORIDAD");
                    tvTag.setTextColor(getResources().getColor(R.color.primary_violet));
                    tvTag.setTextSize(9f);
                    tvTag.setTypeface(null, Typeface.BOLD);
                    tvTag.setPadding(0, 0, 0, 4);
                    textCol.addView(tvTag);
                }

                TextView tvMsg = new TextView(this);
                tvMsg.setText(n.getMensaje());
                tvMsg.setTextColor(noLeida ? getResources().getColor(R.color.text_primary) : getResources().getColor(R.color.text_secondary));
                tvMsg.setTextSize(13f);
                tvMsg.setTypeface(null, noLeida ? Typeface.BOLD : Typeface.NORMAL);
                textCol.addView(tvMsg);

                TextView tvFecha = new TextView(this);
                tvFecha.setText("🕒 " + n.getFechaHora());
                tvFecha.setTextColor(getResources().getColor(R.color.text_muted));
                tvFecha.setTextSize(10f);
                tvFecha.setPadding(0, 4, 0, 0);
                textCol.addView(tvFecha);

                row.addView(iv);
                row.addView(textCol);

                if (noLeida) {
                    View dot = new View(this);
                    LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(20, 20);
                    dotLp.setMargins(16, 0, 0, 0);
                    dot.setLayoutParams(dotLp);
                    dot.setBackgroundResource(R.drawable.bg_dot_notif_badge);
                    row.addView(dot);
                }

                row.setOnClickListener(v -> {
                    manager.marcarComoLeida(n.getId());
                    actualizarBadgeNotificaciones();
                    dialog.dismiss();
                    if ("IA".equals(n.getTipo())) startActivity(new Intent(this, RecomendacionesActivity.class));
                    else if ("CLASE".equals(n.getTipo())) startActivity(new Intent(this, RutasActivity.class));
                    else mostrarTab(2);
                });

                container.addView(row);

                if (i < todas.size() - 1) {
                    View div = new View(this);
                    div.setBackgroundColor(getResources().getColor(R.color.divider));
                    div.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 2));
                    container.addView(div);
                }
            }
        }

        actualizarBadgeNotificaciones();

        dialogView.findViewById(R.id.btn_close_notif_x).setOnClickListener(v -> dialog.dismiss());
        dialogView.findViewById(R.id.btn_close_notif_pill).setOnClickListener(v -> dialog.dismiss());

        dialog.show();
    }

    private TextView crearHeaderSeccionNotif(String titulo) {
        TextView tv = new TextView(this);
        tv.setText(titulo);
        tv.setTextColor(getResources().getColor(R.color.text_secondary));
        tv.setTextSize(11f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding(8, 18, 8, 10);
        return tv;
    }

    private void mostrarFiltroAsistenciasDialog() {
        final String[] filtros = {"Todas las sesiones", "Solo Presentes", "Solo Tardanzas"};
        mostrarDialogoOpcionesEstilizado("Filtrar Asistencias", filtros, which -> {
            LinearLayout container = viewAsistencia.findViewById(R.id.container_asistencias);
            for (int i = 0; i < container.getChildCount(); i++) {
                View row = container.getChildAt(i);
                boolean esTardanza = (i == 2);
                if (which == 0) row.setVisibility(View.VISIBLE);
                else if (which == 1) row.setVisibility(esTardanza ? View.GONE : View.VISIBLE);
                else row.setVisibility(esTardanza ? View.VISIBLE : View.GONE);
            }
            Toast.makeText(this, "Filtro: " + filtros[which], Toast.LENGTH_SHORT).show();
        });
    }

    private void mostrarFiltroNotasDialog() {
        final String[] opciones = {"Ordenar por Mayor Promedio", "Ordenar por Menor Promedio", "Restablecer orden original"};
        mostrarDialogoOpcionesEstilizado("Opciones de Mis Notas", opciones, which -> {
            if (listaNotasCache == null) return;
            java.util.List<NotaCurso> copia = new java.util.ArrayList<>(listaNotasCache);
            if (which == 0) {
                java.util.Collections.sort(copia, (a, b) -> Double.compare(b.getPromedioActual(), a.getPromedioActual()));
            } else if (which == 1) {
                java.util.Collections.sort(copia, (a, b) -> Double.compare(a.getPromedioActual(), b.getPromedioActual()));
            }
            listaNotasCache = copia;
            notaExpandidaIndex = 0;
            renderizarNotasAcordeon(viewNotas.findViewById(R.id.container_notas), true);
            Toast.makeText(this, opciones[which], Toast.LENGTH_SHORT).show();
        });
    }

    private void mostrarDialogoOpcionesEstilizado(String titulo, String[] items, java.util.function.IntConsumer onSelect) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_opciones_lista, null);
        TextView tvTitulo = dialogView.findViewById(R.id.tv_dialog_opciones_titulo);
        LinearLayout container = dialogView.findViewById(R.id.container_dialog_opciones);
        tvTitulo.setText(titulo);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();
        dialog.setCanceledOnTouchOutside(true);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        dialogView.findViewById(R.id.btn_close_opciones_x).setOnClickListener(v -> dialog.dismiss());

        for (int i = 0; i < items.length; i++) {
            final int idx = i;
            TextView tvItem = new TextView(this);
            tvItem.setText(items[i]);
            tvItem.setTextColor(getResources().getColor(R.color.text_primary));
            tvItem.setTextSize(14f);
            tvItem.setPadding(24, 32, 24, 32);
            tvItem.setClickable(true);
            tvItem.setFocusable(true);
            tvItem.setOnClickListener(v -> {
                dialog.dismiss();
                onSelect.accept(idx);
            });
            container.addView(tvItem);

            if (i < items.length - 1) {
                View div = new View(this);
                div.setBackgroundColor(getResources().getColor(R.color.divider));
                div.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 2));
                container.addView(div);
            }
        }

        dialog.show();
    }

    @Override
    public void onBackPressed() {
        if (currentTab != 0) {
            mostrarTab(0); // Si está en cualquier tab secundaria, vuelve a Inicio
        } else {
            super.onBackPressed();
        }
    }
}
