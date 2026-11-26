package pe.monitorcampus.android;

import android.app.Activity;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import pe.monitorcampus.android.data.CampusRepository;
import pe.monitorcampus.android.model.AsistenciaRegistro;
import pe.monitorcampus.android.model.AsistenciaResumen;

public class AsistenciaActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_asistencia);

        LinearLayout container = findViewById(R.id.container_asistencias);
        TextView tvHeader = findViewById(R.id.tv_asistencia_resumen_header);
        Button btnVolver = findViewById(R.id.btn_volver_asistencia);
        btnVolver.setOnClickListener(v -> finish());

        CampusRepository.getInstance().ejecutarAsync(
                () -> CampusRepository.getInstance().getAsistencias("token", null),
                new CampusRepository.RepositoryCallback<AsistenciaResumen>() {
                    @Override
                    public void onSuccess(AsistenciaResumen resumen, boolean esFallback) {
                        runOnUiThread(() -> {
                            tvHeader.setText("Asistencia Global: " + resumen.getPorcentajeAsistencia() + "% (" +
                                    resumen.getTotalSesiones() + " sesiones: " + resumen.getTotalPresentes() + " pres, " +
                                    resumen.getTotalTardanzas() + " tard, " + resumen.getTotalFaltas() + " faltas)");
                            renderizarRegistros(container, resumen);
                        });
                    }
                    @Override
                    public void onError(Exception error) {
                        runOnUiThread(() -> {
                            TextView err = new TextView(AsistenciaActivity.this);
                            err.setText("Error: " + error.getMessage());
                            container.addView(err);
                        });
                    }
                }
        );
    }

    private void renderizarRegistros(LinearLayout container, AsistenciaResumen resumen) {
        container.removeAllViews();
        for (AsistenciaRegistro reg : resumen.getRegistros()) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(32, 24, 32, 24);
            card.setBackgroundResource(R.drawable.bg_card_white);
            card.setElevation(2f);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, 16);
            card.setLayoutParams(lp);

            TextView tvCurso = new TextView(this);
            tvCurso.setText(reg.getCursoNombre());
            tvCurso.setTextColor(getResources().getColor(R.color.text_primary));
            tvCurso.setTextSize(15f);
            tvCurso.setTypeface(null, android.graphics.Typeface.BOLD);

            TextView tvDetalle = new TextView(this);
            tvDetalle.setText("Fecha: " + reg.getFecha() + " · Hora: " + reg.getHoraRegistro());
            tvDetalle.setTextColor(getResources().getColor(R.color.text_secondary));
            tvDetalle.setTextSize(13f);

            TextView tvEstado = new TextView(this);
            tvEstado.setText("Estado: " + reg.getEstado());
            tvEstado.setTextSize(13f);
            tvEstado.setTypeface(null, android.graphics.Typeface.BOLD);
            if ("PRESENTE".equalsIgnoreCase(reg.getEstado())) {
                tvEstado.setTextColor(getResources().getColor(R.color.status_presente));
            } else if ("TARDANZA".equalsIgnoreCase(reg.getEstado())) {
                tvEstado.setTextColor(getResources().getColor(R.color.status_tardanza));
            } else {
                tvEstado.setTextColor(getResources().getColor(R.color.status_falta));
            }

            card.addView(tvCurso);
            card.addView(tvDetalle);
            card.addView(tvEstado);
            container.addView(card);
        }
    }
}
