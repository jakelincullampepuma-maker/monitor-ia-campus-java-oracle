package pe.monitorcampus.android;

import android.app.Activity;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

import pe.monitorcampus.android.data.CampusRepository;
import pe.monitorcampus.android.model.EvaluacionItem;
import pe.monitorcampus.android.model.NotaCurso;

public class NotasActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_notas);

        LinearLayout container = findViewById(R.id.container_notas);
        Button btnVolver = findViewById(R.id.btn_volver_notas);
        btnVolver.setOnClickListener(v -> finish());

        CampusRepository.getInstance().ejecutarAsync(
                () -> CampusRepository.getInstance().getNotas("token", null),
                new CampusRepository.RepositoryCallback<List<NotaCurso>>() {
                    @Override
                    public void onSuccess(List<NotaCurso> notas, boolean esFallback) {
                        runOnUiThread(() -> renderizarNotas(container, notas));
                    }
                    @Override
                    public void onError(Exception error) {
                        runOnUiThread(() -> {
                            TextView err = new TextView(NotasActivity.this);
                            err.setText("Error: " + error.getMessage());
                            container.addView(err);
                        });
                    }
                }
        );
    }

    private void renderizarNotas(LinearLayout container, List<NotaCurso> notas) {
        container.removeAllViews();
        for (NotaCurso nota : notas) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(32, 28, 32, 28);
            card.setBackgroundResource(R.drawable.bg_card_white);
            card.setElevation(4f);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, 24);
            card.setLayoutParams(lp);

            TextView tvNombre = new TextView(this);
            tvNombre.setText(nota.getCursoNombre());
            tvNombre.setTextColor(getResources().getColor(R.color.primary_navy));
            tvNombre.setTextSize(16f);
            tvNombre.setTypeface(null, android.graphics.Typeface.BOLD);

            TextView tvProm = new TextView(this);
            tvProm.setText("Promedio Actual: " + nota.getPromedioActual() + " (" + nota.getEstado() + ")");
            tvProm.setTextColor(getResources().getColor(R.color.primary_blue));
            tvProm.setTextSize(14f);
            tvProm.setTypeface(null, android.graphics.Typeface.BOLD);
            tvProm.setPadding(0, 4, 0, 12);

            card.addView(tvNombre);
            card.addView(tvProm);

            for (EvaluacionItem ev : nota.getEvaluaciones()) {
                TextView tvEv = new TextView(this);
                tvEv.setText("• " + ev.getConcepto() + " (" + ev.getPesoPorcentaje() + "%): Nota " + ev.getNota());
                tvEv.setTextColor(getResources().getColor(R.color.text_secondary));
                tvEv.setTextSize(13f);
                card.addView(tvEv);
            }

            container.addView(card);
        }
    }
}
