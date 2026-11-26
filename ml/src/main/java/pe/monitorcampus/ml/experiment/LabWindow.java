package pe.monitorcampus.ml.experiment;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.nio.file.Path;
import java.util.Locale;
import org.knowm.xchart.XChartPanel;

/** Independent local Swing demo. Explicit launch only, no network or Oracle. */
public final class LabWindow {
    private LabWindow() {}
    public static void main(String[] args) {
        if(GraphicsEnvironment.isHeadless()) throw new IllegalStateException("La demo visual requiere escritorio; usa LabReport para exportar PNG.");
        var report=LabReport.compute();
        Path out=Path.of(args.length==0?"ml/target/i2/lab":args[0]);
        SwingUtilities.invokeLater(()->show(report,out));
    }
    private static void show(LabReport.Report r,Path out) {
        var frame=new JFrame("Monitor IA Campus 3.0 | Laboratorio I2");frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        var root=new JPanel(new BorderLayout(12,12));root.setBorder(new EmptyBorder(18,18,18,18));
        var head=new JPanel(new BorderLayout(4,8));
        var title=new JLabel("Monitor IA Campus 3.0  /  Machine Learning");title.setFont(title.getFont().deriveFont(Font.BOLD,24f));head.add(title,BorderLayout.NORTH);
        var subtitle=new JLabel("I2 • Java 21 / Tribuo 4.3.2 / XChart • SOLO DATOS SINTÉTICOS");head.add(subtitle,BorderLayout.CENTER);
        var export=new JButton("Exportar gráficos y métricas");head.add(export,BorderLayout.EAST);
        export.addActionListener(e->{export.setEnabled(false);new SwingWorker<Void,Void>(){
            protected Void doInBackground()throws Exception{LabReport.export(r,out);return null;}
            protected void done(){try{get();JOptionPane.showMessageDialog(frame,"Resultados: "+out.toAbsolutePath());}catch(Exception ex){JOptionPane.showMessageDialog(frame,ex.getMessage(),"Error al exportar",JOptionPane.ERROR_MESSAGE);}finally{export.setEnabled(true);}}
        }.execute();});root.add(head,BorderLayout.NORTH);
        var tabs=new JTabbedPane();var stats=new JPanel(new GridLayout(0,1,8,8));stats.setBorder(new EmptyBorder(16,16,16,16));
        var m=r.test();stats.add(new JLabel("600 registros | 360 entrenamiento / 120 validación / 120 prueba"));
        stats.add(new JLabel(String.format(Locale.ROOT,"Regresión: MAE %.3f | RMSE %.3f | R² %.3f",m.mae(),m.rmse(),m.r2())));
        stats.add(new JLabel(String.format(Locale.ROOT,"CART: Accuracy %.2f%% | F1 %.2f%% | TP %d / TN %d / FP %d / FN %d",100*m.accuracy(),100*m.f1(),m.tp(),m.tn(),m.fp(),m.fn())));
        stats.add(new JLabel(String.format(Locale.ROOT,"K-Means: K=2 | Silhouette %.3f",m.silhouette())));
        stats.add(new JLabel(String.format(Locale.ROOT,"Recomendaciones: Precision@3 R0 %.2f%% / R1 %.2f%%",100*r.r0Precision(),100*r.r1Precision())));
        stats.add(new JLabel("Los grupos no son categorías disciplinarias. Predicciones orientativas; requieren revisión."));
        tabs.addTab("Resumen",stats);tabs.addTab("Regresión",new XChartPanel<>(LabReport.actualPredicted(r)));tabs.addTab("Error MAE",new XChartPanel<>(LabReport.errors(r)));tabs.addTab("Clasificación",new XChartPanel<>(LabReport.accuracy(r)));tabs.addTab("K-Means",new XChartPanel<>(LabReport.clusters(r)));tabs.addTab("Recomendaciones",new XChartPanel<>(LabReport.recommendations(r)));
        var sim=new JPanel(new BorderLayout(8,8));sim.setBorder(new EmptyBorder(16,16,16,16));var form=new JPanel(new GridLayout(0,2,8,8));
        var a=new JSpinner(new SpinnerNumberModel(90.0,0.0,100.0,1.0));var t=new JSpinner(new SpinnerNumberModel(5.0,0.0,100.0,1.0));var g=new JSpinner(new SpinnerNumberModel(15.0,0.0,20.0,0.5));
        form.add(new JLabel("Asistencia (%)"));form.add(a);form.add(new JLabel("Tardanzas (%)"));form.add(t);form.add(new JLabel("Promedio histórico (0–20)"));form.add(g);
        var predict=new JButton("Predecir perfil ficticio");form.add(predict);sim.add(form,BorderLayout.NORTH);
        var result=new JTextArea(10,50);result.setEditable(false);result.setLineWrap(true);result.setWrapStyleWord(true);result.setText("Introduce un perfil ficticio. No uses datos de alumnos reales.");sim.add(new JScrollPane(result),BorderLayout.CENTER);
        predict.addActionListener(e->{try{a.commitEdit();t.commitEdit();g.commitEdit();var p=r.trained().predict(new AcademicMlService.Features(((Number)a.getValue()).doubleValue()/100,((Number)t.getValue()).doubleValue()/100,((Number)g.getValue()).doubleValue()));result.setText(String.format(Locale.ROOT,"Nota futura estimada: %.2f / 20%nClase de demostración: %s%nGrupo: %d%nRevisión docente: %s%nDistancia: %.4f%n%n%s",p.promedio_futuro(),p.clase(),p.cluster(),p.revision_docente()?"Sí":"No",p.distancia(),p.explicacion()));}catch(Exception ex){result.setText("Entrada inválida: "+ex.getMessage());}});tabs.addTab("Simulador",sim);
        var fixture=RecommendationDemo.fixture();var rp=new JPanel(new BorderLayout(8,8));rp.setBorder(new EmptyBorder(16,16,16,16));var options=new JPanel(new FlowLayout(FlowLayout.LEFT));var profile=new JSpinner(new SpinnerNumberModel(2,1,90,1));var mode=new JComboBox<>(ContentRecommender.Mode.values());mode.setSelectedItem(ContentRecommender.Mode.R1);var go=new JButton("Recomendar Top 3");options.add(new JLabel("Perfil ficticio #"));options.add(profile);options.add(mode);options.add(go);rp.add(options,BorderLayout.NORTH);var recText=new JTextArea(10,50);recText.setEditable(false);recText.setLineWrap(true);recText.setWrapStyleWord(true);rp.add(new JScrollPane(recText));go.addActionListener(e->{try{profile.commitEdit();var p=fixture.cases().get(((Number)profile.getValue()).intValue()-1).profile();var b=new StringBuilder("Cursos matriculados: "+p.enrolledCourses()+"\nPreferencias: "+p.preferences()+"\n\n");for(var rec:r.service().recommend(fixture.catalog(),p,3,(ContentRecommender.Mode)mode.getSelectedItem()))b.append(rec.titulo()).append("\n").append(rec.explicacion()).append("\n\n");recText.setText(b.toString());}catch(Exception ex){recText.setText(ex.getMessage());}});tabs.addTab("Top 3",rp);
        root.add(tabs,BorderLayout.CENTER);root.add(new JLabel("Laboratorio experimental offline. No registra notas, sanciones ni datos en Oracle."),BorderLayout.SOUTH);frame.setContentPane(root);frame.setMinimumSize(new Dimension(820,620));frame.setSize(1120,760);frame.setLocationRelativeTo(null);frame.setVisible(true);
    }
}
