package pe.monitorcampus.android;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import pe.monitorcampus.android.data.CampusRepository;
import pe.monitorcampus.android.data.RemoteCampusDataSource;
import pe.monitorcampus.android.model.Usuario;

public class LoginActivity extends Activity {

    private EditText etIdentificador;
    private EditText etPassword;
    private CheckBox cbForzarDemo;
    private Button btnLogin;
    private ProgressBar pbLoading;
    private TextView tvError;
    private LinearLayout bannerDemo;
    private TextView tvDemoMsg;

    private CampusRepository repository;

    private LinearLayout cardLoginForm;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        cardLoginForm = findViewById(R.id.login_card);

        repository = CampusRepository.getInstance();
        // Si hay una URL en BuildConfig, se configura el origen remoto
        if (BuildConfig.API_BASE_URL != null && !BuildConfig.API_BASE_URL.isEmpty()) {
            try {
                repository.setRemoteDataSource(new RemoteCampusDataSource(BuildConfig.API_BASE_URL,BuildConfig.DEBUG));
            } catch (Exception unavailable) { repository.setRemoteDataSource(null); }
        }

        etIdentificador = findViewById(R.id.et_identificador);
        etPassword = findViewById(R.id.et_password);
        cbForzarDemo = findViewById(R.id.cb_forzar_demo);
        btnLogin = findViewById(R.id.btn_login);
        pbLoading = findViewById(R.id.pb_login_loading);
        tvError = findViewById(R.id.tv_login_error);
        bannerDemo = findViewById(R.id.banner_demo_login);
        tvDemoMsg = findViewById(R.id.tv_demo_login_msg);

        // No prefilled credentials. DEMO requires an explicit user choice.
        cbForzarDemo.setChecked(false);
        repository.setForzarModoDemo(false);

        // Animación suave de entrada de la tarjeta de login
        android.view.animation.Animation anim = android.view.animation.AnimationUtils.loadAnimation(this, R.anim.card_slide_in);
        findViewById(R.id.login_card).startAnimation(anim);

        cbForzarDemo.setOnCheckedChangeListener((btn, isChecked) -> {
            repository.setForzarModoDemo(isChecked);
            if (isChecked) {
                bannerDemo.setVisibility(View.VISIBLE);
                tvDemoMsg.setText("Modo Demo forzado: se utilizarán fixtures locales sin tocar la red.");
            } else {
                bannerDemo.setVisibility(View.GONE);
            }
        });

        btnLogin.setOnClickListener(v -> intentarLogin());
    }

    private void intentarLogin() {
        String id = etIdentificador.getText().toString();
        String pass = etPassword.getText().toString();

        if (!cbForzarDemo.isChecked()) {
            try { pe.monitorcampus.client.AcademicInput.login(id,pass); }
            catch (pe.monitorcampus.client.AcademicFailure invalid) { dispararErrorAnimado(invalid.getMessage());return; }
        }

        tvError.setVisibility(View.GONE);
        pbLoading.setVisibility(View.VISIBLE);
        btnLogin.setEnabled(false);

        repository.setForzarModoDemo(cbForzarDemo.isChecked());
        etPassword.setText("");

        repository.ejecutarAsync(() -> repository.login(id, pass), new CampusRepository.RepositoryCallback<Usuario>() {
            @Override
            public void onSuccess(Usuario usuario, boolean esFallback) {
                runOnUiThread(() -> {
                    pbLoading.setVisibility(View.GONE);
                    btnLogin.setEnabled(true);

                    Intent intent = new Intent(LoginActivity.this, usuario.isModoDemo()?DashboardActivity.class:AcademicCoursesActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    if(usuario.isModoDemo()) {
                        intent.putExtra("usuario",usuario);intent.putExtra("esFallback",true);
                    }
                    startActivity(intent);
                    finish();
                });
            }

            @Override
            public void onError(Exception error) {
                runOnUiThread(() -> {
                    pbLoading.setVisibility(View.GONE);
                    btnLogin.setEnabled(true);
                    dispararErrorAnimado("Error: " + error.getMessage());
                });
            }
        });
    }

    private void dispararErrorAnimado(String mensaje) {
        tvError.setText(mensaje);
        tvError.setVisibility(View.VISIBLE);
        android.view.animation.Animation shake = android.view.animation.AnimationUtils.loadAnimation(this, R.anim.shake_error);
        if (cardLoginForm != null) {
            cardLoginForm.startAnimation(shake);
        }
    }
}
