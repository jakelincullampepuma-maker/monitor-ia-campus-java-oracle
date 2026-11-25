package pe.monitorcampus.android;

import android.app.Activity;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;

import pe.monitorcampus.android.data.CampusRepository;
import pe.monitorcampus.android.model.CarneDigital;

public class CarneDigitalActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_carne_digital);

        TextView tvNombre = findViewById(R.id.tv_carne_nombre);
        TextView tvCodigo = findViewById(R.id.tv_carne_codigo);
        TextView tvCarrera = findViewById(R.id.tv_carne_carrera);
        TextView tvVigencia = findViewById(R.id.tv_carne_vigencia);
        TextView tvQr = findViewById(R.id.tv_carne_qr_data);
        Button btnVolver = findViewById(R.id.btn_volver_carne);

        btnVolver.setOnClickListener(v -> finish());

        CampusRepository.getInstance().ejecutarAsync(
                () -> CampusRepository.getInstance().getCarneDigital("token", null),
                new CampusRepository.RepositoryCallback<CarneDigital>() {
                    @Override
                    public void onSuccess(CarneDigital carne, boolean esFallback) {
                        runOnUiThread(() -> {
                            if (carne != null) {
                                tvNombre.setText(carne.getNombreCompleto());
                                tvCodigo.setText("Código: " + carne.getCodigoEstudiante());
                                tvCarrera.setText("Carrera: " + carne.getCarrera() + " (" + carne.getCiclo() + ")");
                                tvVigencia.setText("Vigente hasta: " + carne.getVigenciaHasta());
                                tvQr.setText(carne.getQrData());
                            }
                        });
                    }
                    @Override
                    public void onError(Exception error) {
                        // Conserva datos por defecto de la vista
                    }
                }
        );
    }
}
