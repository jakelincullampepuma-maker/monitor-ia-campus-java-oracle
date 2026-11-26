package pe.monitorcampus.android;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.provider.Settings;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

import pe.monitorcampus.android.data.CampusRepository;
import pe.monitorcampus.android.model.RecomendacionIA;

public class RecomendacionesActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_recomendaciones);

        LinearLayout container = findViewById(R.id.container_recomendaciones);
        View btnVolver = findViewById(R.id.btn_volver_recomendaciones);
        btnVolver.setOnClickListener(v -> finish());

        CampusRepository.getInstance().ejecutarAsync(
                () -> CampusRepository.getInstance().getRecomendaciones("token", null),
                new CampusRepository.RepositoryCallback<List<RecomendacionIA>>() {
                    @Override
                    public void onSuccess(List<RecomendacionIA> recs, boolean esFallback) {
                        runOnUiThread(() -> renderizarRecomendaciones(container, recs));
                    }
                    @Override
                    public void onError(Exception error) {
                        runOnUiThread(() -> {
                            TextView err = new TextView(RecomendacionesActivity.this);
                            err.setText("Error: " + error.getMessage());
                            container.addView(err);
                        });
                    }
                }
        );
    }

    private boolean animacionesHabilitadas() {
        try {
            float scale = Settings.Global.getFloat(getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
            return scale > 0f;
        } catch (Exception e) {
            return true;
        }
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

    private void renderizarRecomendaciones(LinearLayout container, List<RecomendacionIA> recs) {
        container.removeAllViews();
        boolean anim = animacionesHabilitadas();

        for (int i = 0; i < recs.size(); i++) {
            RecomendacionIA rec = recs.get(i);
            boolean esDestacada = (i == 0); // Primera tarjeta en Grafito Oscuro

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(40, 36, 40, 36);
            card.setBackgroundResource(esDestacada ? R.drawable.bg_card_next_class : R.drawable.bg_card_white);
            card.setElevation(esDestacada ? 8f : 3f);
            card.setClickable(true);
            card.setFocusable(true);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, 26);
            card.setLayoutParams(lp);

            // Fila superior: Tipo + Score
            LinearLayout topRow = new LinearLayout(this);
            topRow.setOrientation(LinearLayout.HORIZONTAL);
            topRow.setGravity(android.view.Gravity.CENTER_VERTICAL);

            TextView tvTipo = new TextView(this);
            tvTipo.setText(rec.getTipoRecurso());
            tvTipo.setTextSize(10f);
            tvTipo.setTypeface(null, Typeface.BOLD);
            tvTipo.setPadding(20, 8, 20, 8);
            if (esDestacada) {
                tvTipo.setTextColor(0xFFFFFFFF);
                tvTipo.setBackgroundResource(R.drawable.bg_btn_ver_ruta);
            } else {
                tvTipo.setTextColor(getResources().getColor(R.color.primary_violet));
                tvTipo.setBackgroundResource(R.drawable.bg_pill_ciclo);
            }

            View spacer = new View(this);
            spacer.setLayoutParams(new LinearLayout.LayoutParams(0, 0, 1f));

            TextView tvScore = new TextView(this);
            tvScore.setText("✦ Match " + (int)(rec.getPuntuacionScore() * 100) + "%");
            tvScore.setTextColor(esDestacada ? 0xFF8BCAC3 : 0xFF3E9C91);
            tvScore.setTextSize(11f);
            tvScore.setTypeface(null, Typeface.BOLD);

            topRow.addView(tvTipo);
            topRow.addView(spacer);
            topRow.addView(tvScore);

            TextView tvTitulo = new TextView(this);
            tvTitulo.setText(rec.getTitulo());
            tvTitulo.setTextColor(esDestacada ? 0xFFFFFFFF : getResources().getColor(R.color.text_primary));
            tvTitulo.setTextSize(16f);
            tvTitulo.setTypeface(null, Typeface.BOLD);
            tvTitulo.setPadding(0, 20, 0, 6);

            TextView tvCurso = new TextView(this);
            tvCurso.setText(rec.getCursoRelacionado());
            tvCurso.setTextColor(esDestacada ? 0xFFBFC1C7 : getResources().getColor(R.color.text_secondary));
            tvCurso.setTextSize(12f);

            // Bloque de Explicabilidad
            LinearLayout badgeExplicacion = new LinearLayout(this);
            badgeExplicacion.setOrientation(LinearLayout.VERTICAL);
            badgeExplicacion.setPadding(24, 18, 24, 18);
            badgeExplicacion.setBackgroundResource(esDestacada ? R.drawable.bg_pill_dark : R.drawable.bg_card_ia_soft);
            LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            badgeLp.setMargins(0, 20, 0, 0);
            badgeExplicacion.setLayoutParams(badgeLp);

            TextView tvPorQue = new TextView(this);
            tvPorQue.setText("¿POR QUÉ TE LO RECOMENDAMOS?");
            tvPorQue.setTextColor(esDestacada ? 0xFF8BCAC3 : getResources().getColor(R.color.primary_violet));
            tvPorQue.setTextSize(9f);
            tvPorQue.setTypeface(null, Typeface.BOLD);

            TextView tvMotivo = new TextView(this);
            tvMotivo.setText(rec.getMotivoExplicacion());
            tvMotivo.setTextColor(esDestacada ? 0xFFE4E2ED : getResources().getColor(R.color.text_primary));
            tvMotivo.setTextSize(12f);
            tvMotivo.setPadding(0, 4, 0, 0);

            badgeExplicacion.addView(tvPorQue);
            badgeExplicacion.addView(tvMotivo);

            card.addView(topRow);
            card.addView(tvTitulo);
            card.addView(tvCurso);
            card.addView(badgeExplicacion);

            aplicarEfectoPulsacion(card);

            if (anim) {
                card.setAlpha(0f);
                card.setTranslationY(24f);
                card.animate().alpha(1f).translationY(0f).setDuration(550)
                        .setStartDelay(i * 70L)
                        .setInterpolator(new DecelerateInterpolator()).start();
            }

            container.addView(card);
        }
    }
}
