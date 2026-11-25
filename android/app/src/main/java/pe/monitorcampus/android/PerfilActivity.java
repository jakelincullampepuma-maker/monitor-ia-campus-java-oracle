package pe.monitorcampus.android;

import android.app.Activity;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.TextView;

import pe.monitorcampus.android.model.Usuario;

public class PerfilActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_perfil);

        findViewById(R.id.btn_volver_perfil).setOnClickListener(v -> finish());

        Usuario usuario = (Usuario) getIntent().getSerializableExtra("usuario");
        boolean esModoDemo = getIntent().getBooleanExtra("esModoDemo", true);

        TextView tvNombre = findViewById(R.id.tv_perfil_nombre);
        TextView tvUsuario = findViewById(R.id.tv_perfil_usuario);
        TextView tvEstado = findViewById(R.id.tv_perfil_estado_red);

        if (usuario != null) {
            tvNombre.setText(usuario.getNombreCompleto());
            tvUsuario.setText(usuario.getIdentificador() + "@campus.edu.pe");
        }
        tvEstado.setText(esModoDemo ? "● Modo Demo" : "● Conectado");

        if (animacionesHabilitadas()) {
            View[] cards = {
                    findViewById(R.id.card_perfil_hero),
                    findViewById(R.id.card_perfil_datos)
            };
            for (int i = 0; i < cards.length; i++) {
                View c = cards[i];
                c.setAlpha(0f);
                c.setTranslationY(24f);
                c.animate().alpha(1f).translationY(0f).setDuration(500)
                        .setStartDelay(i * 75L)
                        .setInterpolator(new DecelerateInterpolator()).start();
            }
        }
    }

    private boolean animacionesHabilitadas() {
        try {
            return Settings.Global.getFloat(getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f;
        } catch (Exception e) {
            return true;
        }
    }
}
