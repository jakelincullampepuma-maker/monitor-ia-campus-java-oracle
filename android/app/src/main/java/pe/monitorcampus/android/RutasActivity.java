package pe.monitorcampus.android;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.provider.Settings;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.Calendar;

import pe.monitorcampus.android.data.CampusRepository;
import pe.monitorcampus.android.model.InfoRutaCampus;
import pe.monitorcampus.android.model.RutaOpcion;

public class RutasActivity extends Activity {

    private TextView tvDestinoSede;
    private TextView tvAulaHora;
    private Spinner spOrigen;
    private TextView tvAlertaMensaje;
    private LinearLayout containerOpciones;
    private View btnVolver;

    private InfoRutaCampus rutaInfoActual;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_rutas);

        tvDestinoSede = findViewById(R.id.tv_ruta_destino_sede);
        tvAulaHora = findViewById(R.id.tv_ruta_aula_hora);
        spOrigen = findViewById(R.id.sp_ruta_origen);
        tvAlertaMensaje = findViewById(R.id.tv_alerta_mensaje);
        containerOpciones = findViewById(R.id.container_opciones_rutas);
        btnVolver = findViewById(R.id.btn_volver_rutas);

        btnVolver.setOnClickListener(v -> finish());

        findViewById(R.id.btn_abrir_mapa_externo).setOnClickListener(v -> abrirMapaExterno());

        // Entrada escalonada de las secciones superiores
        if (animacionesHabilitadas()) {
            View[] bloques = {
                    findViewById(R.id.card_hero_destino),
                    findViewById(R.id.card_origen_rutas),
                    findViewById(R.id.card_alerta_llegada)
            };
            for (int i = 0; i < bloques.length; i++) {
                View b = bloques[i];
                b.setAlpha(0f);
                b.setTranslationY(24f);
                b.animate().alpha(1f).translationY(0f).setDuration(550)
                        .setStartDelay(i * 70L)
                        .setInterpolator(new DecelerateInterpolator()).start();
            }
        }

        configurarSpinnerOrigenes();
    }

    private void abrirMapaExterno() {
        // Coordenadas exactas de SENATI Sede Independencia / San Martín de Porres (Av. Alfredo Mendiola 3520, cerca a Plaza Norte / MegaPlaza)
        android.net.Uri gmmIntentUri = android.net.Uri.parse("geo:-11.9944,-77.0617?q=" + android.net.Uri.encode("SENATI Sede Independencia, Av. Alfredo Mendiola 3520, Lima"));
        android.content.Intent mapIntent = new android.content.Intent(android.content.Intent.ACTION_VIEW, gmmIntentUri);
        try {
            startActivity(mapIntent);
        } catch (android.content.ActivityNotFoundException e) {
            android.widget.Toast.makeText(this, "No hay aplicación de mapas instalada en este dispositivo.", android.widget.Toast.LENGTH_SHORT).show();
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

    private void configurarSpinnerOrigenes() {
        String[] origenes = {
                "Estación Central / Metropolitano",
                "Óvalo Higuereta / Tren Línea 1",
                "Mi Domicilio (San Miguel)",
                "Av. Brasil / Javier Prado",
                "Ubicación GPS Actual (Bajo demanda)"
        };

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_dropdown_item,
                origenes
        );
        spOrigen.setAdapter(adapter);

        spOrigen.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                cargarRutaParaOrigen(origenes[position]);
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private void cargarRutaParaOrigen(String origen) {
        CampusRepository.getInstance().ejecutarAsync(
                () -> CampusRepository.getInstance().getRutasCampus("token", origen),
                new CampusRepository.RepositoryCallback<InfoRutaCampus>() {
                    @Override
                    public void onSuccess(InfoRutaCampus info, boolean esFallback) {
                        runOnUiThread(() -> {
                            rutaInfoActual = info;
                            actualizarVista(info);
                        });
                    }
                    @Override
                    public void onError(Exception error) {
                        runOnUiThread(() -> tvAlertaMensaje.setText("Error al consultar rutas: " + error.getMessage()));
                    }
                }
        );
    }

    private void actualizarVista(InfoRutaCampus info) {
        tvDestinoSede.setText(info.getDestinoSede());
        tvAulaHora.setText(info.getEdificioAula() + " · Inicio: " + info.getHoraClaseInicio());

        if (!info.getOpcionesTransporte().isEmpty()) {
            RutaOpcion primera = info.getOpcionesTransporte().get(0);
            Calendar now = Calendar.getInstance();
            String alerta = info.calcularAlertaLlegada(primera.getDuracionMinutos(), now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE));
            tvAlertaMensaje.setText(alerta);
        }

        renderizarOpciones(info);
    }

    private void renderizarOpciones(InfoRutaCampus info) {
        containerOpciones.removeAllViews();
        boolean anim = animacionesHabilitadas();

        for (int i = 0; i < info.getOpcionesTransporte().size(); i++) {
            RutaOpcion opcion = info.getOpcionesTransporte().get(i);

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(36, 30, 36, 30);
            card.setBackgroundResource(R.drawable.bg_card_white);
            card.setElevation(3f);
            card.setClickable(true);
            card.setFocusable(true);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, 20);
            card.setLayoutParams(lp);

            LinearLayout rowHeader = new LinearLayout(this);
            rowHeader.setOrientation(LinearLayout.HORIZONTAL);
            rowHeader.setGravity(android.view.Gravity.CENTER_VERTICAL);

            TextView tvModo = new TextView(this);
            tvModo.setText(opcion.getNombreModo());
            tvModo.setTextColor(getResources().getColor(R.color.text_primary));
            tvModo.setTextSize(14f);
            tvModo.setTypeface(null, Typeface.BOLD);
            LinearLayout.LayoutParams lpModo = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            tvModo.setLayoutParams(lpModo);

            TextView tvEta = new TextView(this);
            tvEta.setText("⏱️ " + opcion.getDuracionMinutos() + " min");
            tvEta.setTextColor(getResources().getColor(R.color.primary_violet));
            tvEta.setTextSize(12f);
            tvEta.setTypeface(null, Typeface.BOLD);
            tvEta.setPadding(20, 8, 20, 8);
            tvEta.setBackgroundResource(R.drawable.bg_pill_ciclo);

            rowHeader.addView(tvModo);
            rowHeader.addView(tvEta);

            TextView tvTrayecto = new TextView(this);
            tvTrayecto.setText(opcion.getDescripcionRuta());
            tvTrayecto.setTextColor(getResources().getColor(R.color.text_secondary));
            tvTrayecto.setTextSize(12f);
            tvTrayecto.setPadding(0, 10, 0, 4);

            TextView tvCosto = new TextView(this);
            tvCosto.setText("Línea: " + opcion.getLineaSugerida() + " · Costo: " + opcion.getCostoEstimado());
            tvCosto.setTextColor(getResources().getColor(R.color.text_muted));
            tvCosto.setTextSize(11f);

            card.addView(rowHeader);
            card.addView(tvTrayecto);
            card.addView(tvCosto);

            aplicarEfectoPulsacion(card);

            card.setOnClickListener(v -> {
                Calendar now = Calendar.getInstance();
                String nuevaAlerta = info.calcularAlertaLlegada(opcion.getDuracionMinutos(), now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE));
                tvAlertaMensaje.setText("Modo seleccionado (" + opcion.getNombreModo() + "):\n" + nuevaAlerta);
            });

            if (anim) {
                card.setAlpha(0f);
                card.setTranslationY(24f);
                card.animate().alpha(1f).translationY(0f).setDuration(550)
                        .setStartDelay((i + 3) * 70L)
                        .setInterpolator(new DecelerateInterpolator()).start();
            }

            containerOpciones.addView(card);
        }
    }
}
