package pe.monitorcampus.android;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.*;
import pe.monitorcampus.android.data.CampusRepository;
import pe.monitorcampus.client.AcademicApiClient;

/** Real v1 path: no enriched prototype fields and no demo fallback. JWT never enters an Intent. */
public final class AcademicCoursesActivity extends Activity {
    private final CampusRepository repository=CampusRepository.getInstance();
    private LinearLayout content;
    private Button next;
    private Long cursor;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        if(!repository.sesionAcademicaActiva()){finish();return;}
        var root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
        var title=new TextView(this);title.setText(repository.backendPruebas()?"DEMO · backend de pruebas · cursos sinteticos":"Mis cursos · servicio academico");root.addView(title);
        var exit=new Button(this);exit.setText("Cerrar sesion");exit.setOnClickListener(v->{repository.cerrarSesion();var intent=new Intent(this,LoginActivity.class);intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK);startActivity(intent);finish();});root.addView(exit);
        content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);
        var scroll=new ScrollView(this);scroll.addView(content);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        next=new Button(this);next.setText("Siguiente pagina");next.setOnClickListener(v->load(cursor==null?0:cursor));root.addView(next);
        setContentView(root);load(0);
    }
    private void load(long after) {
        next.setEnabled(false);content.removeAllViews();
        repository.ejecutarAsync(()->repository.cursos(after,20,null),new CampusRepository.RepositoryCallback<AcademicApiClient.Page<AcademicApiClient.Course>>() {
            public void onSuccess(AcademicApiClient.Page<AcademicApiClient.Course> page,boolean demo){runOnUiThread(()->{
                if(isFinishing() || isDestroyed() || !repository.sesionAcademicaActiva())return;
                content.removeAllViews();if(page.items().isEmpty())text("Sin cursos autorizados.");
                for(var course:page.items()) {
                    text(course.codigo()+" · "+course.nombre()+" · "+(course.activo()?"Activo":"Inactivo"));
                    for(boolean grades:new boolean[]{true,false}) {
                        var button=new Button(AcademicCoursesActivity.this);button.setText(grades?"Notas":"Asistencia");
                        button.setOnClickListener(v->{var intent=new Intent(AcademicCoursesActivity.this,AcademicRecordsActivity.class);
                            intent.putExtra("courseId",course.id());intent.putExtra("grades",grades);startActivity(intent);});content.addView(button);
                    }
                }
                cursor=page.nextAfterId();next.setEnabled(page.hasNext());
            });}
            public void onError(Exception error){runOnUiThread(()->{content.removeAllViews();text(error instanceof pe.monitorcampus.client.AcademicFailure?error.getMessage():"Servicio academico no disponible.");});}
        });
    }
    private void text(String value){var view=new TextView(this);view.setText(value);content.addView(view);}
    @Override protected void onResume(){super.onResume();if(!repository.sesionAcademicaActiva())finish();}
}
