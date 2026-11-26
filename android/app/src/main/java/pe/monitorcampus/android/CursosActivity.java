package pe.monitorcampus.android;

import android.app.Activity;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

import pe.monitorcampus.android.data.CampusRepository;
import pe.monitorcampus.android.model.Curso;

public class CursosActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cursos);

        LinearLayout container = findViewById(R.id.container_cursos);
        Button btnVolver = findViewById(R.id.btn_volver_cursos);
        btnVolver.setOnClickListener(v -> finish());

        CampusRepository.getInstance().ejecutarAsync(
                () -> CampusRepository.getInstance().getCursos("token"),
                new CampusRepository.RepositoryCallback<List<Curso>>() {
                    @Override
                    public void onSuccess(List<Curso> cursos, boolean esFallback) {
                        runOnUiThread(() -> renderizarCursos(container, cursos));
                    }
                    @Override
                    public void onError(Exception error) {
                        runOnUiThread(() -> {
                            TextView err = new TextView(CursosActivity.this);
                            err.setText("Error al cargar cursos: " + error.getMessage());
                            container.addView(err);
                        });
                    }
                }
        );
    }

    private void renderizarCursos(LinearLayout container, List<Curso> cursos) {
        container.removeAllViews();
        for (Curso curso : cursos) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(32, 32, 32, 32);
            card.setBackgroundResource(R.drawable.bg_card_white);
            card.setElevation(4f);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, 24);
            card.setLayoutParams(lp);

            TextView tvCod = new TextView(this);
            tvCod.setText(curso.getCodigo() + " · " + curso.getCreditos() + " Créditos · " + curso.getSeccion());
            tvCod.setTextColor(getResources().getColor(R.color.primary_blue));
            tvCod.setTextSize(12f);

            TextView tvNom = new TextView(this);
            tvNom.setText(curso.getNombre());
            tvNom.setTextColor(getResources().getColor(R.color.text_primary));
            tvNom.setTextSize(16f);
            tvNom.setTypeface(null, android.graphics.Typeface.BOLD);

            TextView tvDoc = new TextView(this);
            tvDoc.setText("Docente: " + curso.getDocente());
            tvDoc.setTextColor(getResources().getColor(R.color.text_secondary));
            tvDoc.setTextSize(13f);

            TextView tvHorario = new TextView(this);
            tvHorario.setText("Horario: " + curso.getHorario() + " (" + curso.getAula() + ")");
            tvHorario.setTextColor(getResources().getColor(R.color.text_secondary));
            tvHorario.setTextSize(12f);

            card.addView(tvCod);
            card.addView(tvNom);
            card.addView(tvDoc);
            card.addView(tvHorario);
            container.addView(card);
        }
    }
}
