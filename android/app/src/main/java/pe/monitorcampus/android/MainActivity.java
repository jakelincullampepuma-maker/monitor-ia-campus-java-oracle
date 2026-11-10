package pe.monitorcampus.android;
import android.app.Activity;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
public final class MainActivity extends Activity {
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        var layout=new LinearLayout(this); layout.setOrientation(LinearLayout.VERTICAL); layout.setPadding(32,32,32,32);
        var output=new TextView(this); output.setText("Monitor IA Campus — base Java. Login, cursos, notas y chatbot pendientes.");
        var check=new Button(this); check.setText("Verificar backend de preparación");
        check.setOnClickListener(view->{ check.setEnabled(false); output.setText("Consultando estado…");
            io.execute(()->{
                String result;
                try { result="Backend: "+new StatusClient().read(BuildConfig.API_BASE_URL).getStage(); }
                catch (Exception error) { result="Sin conexión. Verificar servidor y configuración local."; }
                final String text=result;
                runOnUiThread(()->{ if(!isFinishing() && !isDestroyed()) { output.setText(text); check.setEnabled(true); } });
            });
        });
        layout.addView(output); layout.addView(check); setContentView(layout);
    }
    @Override protected void onDestroy() { io.shutdownNow(); super.onDestroy(); }
}
