package pe.monitorcampus.ml.experiment;

import java.awt.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.nio.file.*;
import java.util.List;
import java.util.Locale;
import static pe.monitorcampus.ml.experiment.SupervisedModels.*;

/** Reproducible M4 offline experiment; outputs only under the requested directory. */
public final class SupervisedDemo {
    private SupervisedDemo(){}
    private static String reg(String part,String model,RegressionMetrics m){return String.format(Locale.ROOT,"%s,%s,%d,%.8f,%.8f,%.8f%n",part,model,m.n(),m.mae(),m.rmse(),m.r2());}
    private static String cls(String part,String model,ClassificationMetrics m){return String.format(Locale.ROOT,"%s,%s,%d,%d,%d,%d,%d,%.8f,%.8f,%.8f,%.8f%n",part,model,m.n(),m.tp(),m.tn(),m.fp(),m.fn(),m.accuracy(),m.precision(),m.recall(),m.f1());}
    private static List<AcademicDataset.Row> partition(List<AcademicDataset.Row> rows,AcademicDataset.Split split){return rows.stream().filter(r->r.split()==split).toList();}
    public static void main(String[] args)throws Exception{
        Path data=Path.of(args.length==0?"datasets/synthetic/i2-academic-v1.csv":args[0]),out=Path.of(args.length<2?"ml/target/i2/m4":args[1]);
        var rows=AcademicDataset.read(data);var train=partition(rows,AcademicDataset.Split.TRAIN);var val=partition(rows,AcademicDataset.Split.VALIDATION);var test=partition(rows,AcademicDataset.Split.TEST);
        Files.createDirectories(out);var linear=Linear.fit(train);double avg=mean(train);boolean majority=train.stream().filter(SupervisedModels::positive).count()*2>=train.size();
        var reg=new StringBuilder("particion,modelo,n,mae,rmse,r2\n");var cls=new StringBuilder("particion,modelo,n,tp,tn,fp,fn,accuracy,precision,recall,f1\n");var folds=new StringBuilder("fold,n_train,n_eval,ultimo_resultado_train,primer_corte_eval,modelo,mae,rmse,accuracy,f1\n");
        int ix=0;for(var f:forwardFolds(train)){ix++;var l=Linear.fit(f.train());double base=mean(f.train());var first=f.test().stream().map(AcademicDataset.Row::cutoff).min(java.time.LocalDate::compareTo).orElseThrow();var last=f.train().stream().map(AcademicDataset.Row::outcome).max(java.time.LocalDate::compareTo).orElseThrow();String pre=ix+","+f.train().size()+","+f.test().size()+","+last+","+first+",";
            var m=regression(f.test(),r->l.predict(r.features()));var b=regression(f.test(),r->base);folds.append(String.format(Locale.ROOT,"%slineal,%.8f,%.8f,,%n%smedia,%.8f,%.8f,,%n",pre,m.mae(),m.rmse(),pre,b.mae(),b.rmse()));
            for(int d=1;d<=5;d++){var t=Tree.fit(f.train(),d,8);var c=classification(f.test(),r->t.predict(r.features()));folds.append(String.format(Locale.ROOT,"%sarbol_%d,,,%.8f,%.8f%n",pre,d,c.accuracy(),c.f1()));}}
        int bestDepth=1;double best=-1;var candidates=new StringBuilder("profundidad,accuracy_validacion,f1_validacion\n");
        for(int d=1;d<=5;d++){var t=Tree.fit(train,d,8);var m=classification(val,r->t.predict(r.features()));candidates.append(String.format(Locale.ROOT,"%d,%.8f,%.8f%n",d,m.accuracy(),m.f1()));if(m.f1()>best+1e-12){best=m.f1();bestDepth=d;}}
        var tree=Tree.fit(train,bestDepth,8);
        for(var part:List.of(val,test)){String name=part.getFirst().split().name();reg.append(reg(name,"media_train",regression(part,r->avg))).append(reg(name,"persistencia",regression(part,AcademicDataset.Row::grade))).append(reg(name,"lineal",regression(part,r->linear.predict(r.features()))));cls.append(cls(name,"mayoria_train",classification(part,r->majority))).append(cls(name,"persistencia",classification(part,r->r.grade()>=DEMO_THRESHOLD))).append(cls(name,"arbol",classification(part,r->tree.predict(r.features()))));}
        var predictions=new StringBuilder("estudiante_id,nota_real,nota_predicha,residuo,clase_real,clase_predicha,frecuencia_hoja\n");for(var r:test){double p=linear.predict(r.features());predictions.append(String.format(Locale.ROOT,"%s,%.8f,%.8f,%.8f,%d,%d,%.8f%n",r.studentId(),r.futureGrade(),p,r.futureGrade()-p,positive(r)?1:0,tree.predict(r.features())?1:0,tree.probability(r.features())));}
        Files.writeString(out.resolve("regresion.csv"),reg);Files.writeString(out.resolve("clasificacion.csv"),cls);Files.writeString(out.resolve("cv_temporal.csv"),folds);Files.writeString(out.resolve("candidatos_arbol.csv"),candidates);Files.writeString(out.resolve("predicciones_test.csv"),predictions);Files.writeString(out.resolve("arbol.txt"),tree.rules());
        double[] b=linear.coefficients();Files.writeString(out.resolve("coeficientes.csv"),String.format(Locale.ROOT,"variable,coeficiente%nintercepto,%.10f%nasistencia_ratio,%.10f%ntardanzas_ratio,%.10f%npromedio_notas,%.10f%n",b[0],b[1],b[2],b[3]));
        var rm=regression(test,r->linear.predict(r.features()));var cm=classification(test,r->tree.predict(r.features()));plot(test,linear,cm,out.resolve("evaluacion_test.png"));
        String summary=String.format(Locale.ROOT,"I2 | M4 | DATOS SINTETICOS%nTRAIN/VALIDATION/TEST: %d/%d/%d%nCV temporal: %d folds%nProfundidad seleccionada: %d%nUmbral de demostración: %.1f%nMAE: %.6f | RMSE: %.6f | R2: %.6f%nAccuracy: %.6f | F1: %.6f%n",train.size(),val.size(),test.size(),ix,bestDepth,DEMO_THRESHOLD,rm.mae(),rm.rmse(),rm.r2(),cm.accuracy(),cm.f1());Files.writeString(out.resolve("resumen.txt"),summary);System.out.println(summary+reg+cls);
    }
    private static void plot(List<AcademicDataset.Row> rows,Linear model,ClassificationMetrics cm,Path file)throws Exception{
        BufferedImage im=new BufferedImage(1200,680,BufferedImage.TYPE_INT_RGB);Graphics2D g=im.createGraphics();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setColor(Color.WHITE);g.fillRect(0,0,1200,680);g.setColor(new Color(18,38,64));g.setFont(new Font("SansSerif",Font.BOLD,30));g.drawString("M4 | Evaluación sobre datos de prueba",48,55);g.setFont(new Font("SansSerif",Font.PLAIN,17));g.drawString("Monitor IA Campus · I2 · "+rows.size()+" estudiantes ficticios · modelos congelados",48,84);
        int x=90,y=135,w=460,h=460;g.setFont(new Font("SansSerif",Font.PLAIN,14));for(int i=0;i<=20;i+=5){int px=x+i*w/20,py=y+h-i*h/20;g.setColor(new Color(226,232,240));g.drawLine(px,y,px,y+h);g.drawLine(x,py,x+w,py);g.setColor(Color.DARK_GRAY);g.drawString(""+i,px-5,y+h+22);g.drawString(""+i,x-28,py+5);}g.setColor(new Color(118,130,150));g.drawLine(x,y+h,x+w,y);g.setColor(new Color(25,99,170,170));for(var r:rows){int px=x+(int)(r.futureGrade()*w/20),py=y+h-(int)(model.predict(r.features())*h/20);g.fillOval(px-4,py-4,8,8);}g.setColor(Color.DARK_GRAY);g.drawString("Nota futura real",x+160,y+h+48);g.drawString("Nota predicha",x,y-12);
        g.setFont(new Font("SansSerif",Font.BOLD,22));g.drawString("Matriz de confusión del árbol",650,151);g.setFont(new Font("SansSerif",Font.PLAIN,16));g.drawString("Predicho < 11",780,200);g.drawString("Predicho ≥ 11",970,200);g.drawString("Real < 11",650,280);g.drawString("Real ≥ 11",650,440);int[] v={cm.tn(),cm.fp(),cm.fn(),cm.tp()};for(int i=0;i<4;i++){int xx=770+(i%2)*180,yy=220+(i/2)*160;g.setColor(i==0||i==3?new Color(219,237,250):new Color(246,231,213));g.fillRoundRect(xx,yy,170,145,16,16);g.setColor(new Color(18,38,64));g.setFont(new Font("SansSerif",Font.BOLD,37));g.drawString(""+v[i],xx+62,yy+82);}g.setFont(new Font("SansSerif",Font.PLAIN,17));g.drawString(String.format(Locale.ROOT,"Accuracy: %.3f   F1: %.3f",cm.accuracy(),cm.f1()),770,570);g.drawString("Umbral ilustrativo, no decisión académica.",700,615);g.dispose();ImageIO.write(im,"png",file.toFile());
    }
}
