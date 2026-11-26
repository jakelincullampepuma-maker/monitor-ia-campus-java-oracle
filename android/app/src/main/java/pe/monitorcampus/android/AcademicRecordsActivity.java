package pe.monitorcampus.android;

import android.app.Activity;
import android.os.Bundle;
import android.widget.*;
import java.util.List;
import pe.monitorcampus.android.data.CampusRepository;

/** Own per-course records. courseId selects a resource, never the actor's identity. */
public final class AcademicRecordsActivity extends Activity {
    private final CampusRepository repository=CampusRepository.getInstance();
    private LinearLayout content;private Button next;private Long cursor;
    private long course;private boolean grades;
    private record Display(List<String> rows,boolean hasNext,Long cursor) {}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);course=getIntent().getLongExtra("courseId",0);grades=getIntent().getBooleanExtra("grades",true);
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        if(course<1 || !repository.sesionAcademicaActiva()){finish();return;}
        var root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
        var title=new TextView(this);title.setText((repository.backendPruebas()?"DEMO · DATOS SINTETICOS · ":"")+(grades?"Notas publicadas autorizadas":"Asistencia autorizada"));root.addView(title);
        content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);var scroll=new ScrollView(this);scroll.addView(content);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        next=new Button(this);next.setText("Siguiente pagina");next.setOnClickListener(v->load(cursor==null?0:cursor));root.addView(next);setContentView(root);load(0);
    }
    private void load(long after){
        next.setEnabled(false);content.removeAllViews();
        repository.ejecutarAsync(()->{
            if(grades){var page=repository.notas(course,after,20);return new Display(page.items().stream().map(item->"Evaluacion "+item.evaluacionId()+": "+(item.nota()==null?"Sin nota":item.nota().toPlainString())).collect(java.util.stream.Collectors.toList()),page.hasNext(),page.nextAfterId());}
            var page=repository.asistencias(course,after,20);return new Display(page.items().stream().map(item->"Sesion "+item.sesionId()+": "+item.estado()).collect(java.util.stream.Collectors.toList()),page.hasNext(),page.nextAfterId());
        },new CampusRepository.RepositoryCallback<Display>(){
            public void onSuccess(Display page,boolean demo){runOnUiThread(()->{if(isFinishing() || isDestroyed() || !repository.sesionAcademicaActiva())return;content.removeAllViews();if(page.rows().isEmpty())text("Sin registros autorizados.");page.rows().forEach(AcademicRecordsActivity.this::text);cursor=page.cursor();next.setEnabled(page.hasNext());});}
            public void onError(Exception error){runOnUiThread(()->{content.removeAllViews();text(error instanceof pe.monitorcampus.client.AcademicFailure?error.getMessage():"Servicio academico no disponible.");});}
        });
    }
    private void text(String value){var view=new TextView(this);view.setText(value);content.addView(view);}
    @Override protected void onResume(){super.onResume();if(!repository.sesionAcademicaActiva())finish();}
}
