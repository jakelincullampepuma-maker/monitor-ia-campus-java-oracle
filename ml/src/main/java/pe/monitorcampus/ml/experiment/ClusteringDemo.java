package pe.monitorcampus.ml.experiment;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;

/** Offline experiment: select k on validation, evaluate once on held-out test. */
public final class ClusteringDemo {
    private static final long[] SEEDS={17,29,43,59,71};
    private static final String[] NAMES={"asistencia_ratio","tardanzas_ratio","promedio_notas"};
    private static final Color[] PALETTE={new Color(37,99,235),new Color(13,148,136),new Color(217,119,6),new Color(147,51,234),new Color(190,24,93),new Color(71,85,105)};
    private ClusteringDemo() { }
    public static void main(String[] args) throws Exception {
        Path dataset=Path.of(args.length>0?args[0]:"datasets/synthetic/i2-academic-v1.csv");
        Path output=Path.of(args.length>1?args[1]:"ml/target/i2/m3");
        Files.createDirectories(output);
        List<AcademicDataset.Row> rows=AcademicDataset.read(dataset);
        var train=partition(rows,AcademicDataset.Split.TRAIN);var val=partition(rows,AcademicDataset.Split.VALIDATION);var test=partition(rows,AcademicDataset.Split.TEST);
        var scaler=KMeans.Scaler.fit(features(train));
        double[][] x=scaler.transform(features(train)),v=scaler.transform(features(val));
        StringBuilder candidates=new StringBuilder("k,semilla_elegida,inercia_train,silhouette_validacion,ari_medio_validacion,iteraciones\n");
        int selected=-1;double bestSil=Double.NEGATIVE_INFINITY,bestAri=Double.NEGATIVE_INFINITY;KMeans.Model bestModel=null;
        for(int k=2;k<=6;k++){
            List<KMeans.Model> models=new ArrayList<>();int bestRun=0;
            for(long seed:SEEDS){models.add(KMeans.fit(x,k,seed,300));int i=models.size()-1;if(models.get(i).inertia()<models.get(bestRun).inertia())bestRun=i;}
            var candidate=models.get(bestRun);int[] labels=candidate.predict(v);double sil=KMeans.silhouette(v,labels,k);double ari=0;int pairs=0;
            for(int i=0;i<models.size();i++)for(int j=i+1;j<models.size();j++){ari+=KMeans.adjustedRand(models.get(i).predict(v),models.get(j).predict(v));pairs++;}
            ari/=pairs;
            candidates.append(String.format(Locale.ROOT,"%d,%d,%.8f,%.8f,%.8f,%d%n",k,SEEDS[bestRun],candidate.inertia(),sil,ari,candidate.iterations()));
            if(Double.isFinite(sil)&&(sil>bestSil+1e-10||(Math.abs(sil-bestSil)<=1e-10&&ari>bestAri+1e-10))){selected=k;bestSil=sil;bestAri=ari;bestModel=candidate;}
        }
        if(bestModel==null)throw new IllegalStateException("Ningún candidato evaluable");
        double[][] t=scaler.transform(features(test));int[] testLabels=bestModel.predict(t);
        double silTest=KMeans.silhouette(t,testLabels,selected);
        Files.writeString(output.resolve("candidatos.csv"),candidates);
        StringBuilder scaleCsv=new StringBuilder("variable,media_train,desviacion_poblacional_train\n");double[] means=scaler.means(),scales=scaler.scales();
        for(int i=0;i<NAMES.length;i++)scaleCsv.append(String.format(Locale.ROOT,"%s,%.10f,%.10f%n",NAMES[i],means[i],scales[i]));
        Files.writeString(output.resolve("escalado.csv"),scaleCsv);
        StringBuilder groups=new StringBuilder("cluster,train,validation,test\n"),assignments=new StringBuilder("estudiante_id,particion,asistencia_ratio,tardanzas_ratio,promedio_notas,cluster\n");
        int[][] counts=new int[3][selected];
        for(var split:AcademicDataset.Split.values())for(var row:partition(rows,split)){
            int label=bestModel.predict(scaler.transform(row.features()));counts[split.ordinal()][label]++;
            assignments.append(String.format(Locale.ROOT,"%s,%s,%.4f,%.4f,%.4f,%d%n",row.studentId(),split,row.attendance(),row.lateness(),row.grade(),label));
        }
        double[][] centers=bestModel.centers();StringBuilder centroidCsv=new StringBuilder("cluster,asistencia_ratio,tardanzas_ratio,promedio_notas,z_asistencia,z_tardanzas,z_notas\n");
        for(int k=0;k<selected;k++){groups.append(String.format(Locale.ROOT,"%d,%d,%d,%d%n",k,counts[0][k],counts[1][k],counts[2][k]));double[] raw=scaler.inverse(centers[k]);centroidCsv.append(String.format(Locale.ROOT,"%d,%.8f,%.8f,%.8f,%.8f,%.8f,%.8f%n",k,raw[0],raw[1],raw[2],centers[k][0],centers[k][1],centers[k][2]));}
        Files.writeString(output.resolve("clusters.csv"),assignments);Files.writeString(output.resolve("tamanos.csv"),groups);Files.writeString(output.resolve("centroides.csv"),centroidCsv);
        String summary=String.format(Locale.ROOT,"I2 | M3 K-MEANS | DATOS SINTETICOS%nK seleccionado: %d%nSilhouette validacion: %.6f%nARI estabilidad validacion: %.6f%nSilhouette test: %.6f%nInercia train: %.6f%nTrain/validacion/test: %d/%d/%d%n",selected,bestSil,bestAri,silTest,bestModel.inertia(),train.size(),val.size(),test.size());
        Files.writeString(output.resolve("resumen.txt"),summary);plot(test,testLabels,centers,scaler,selected,silTest,output.resolve("clusters_test.png"));
        System.out.println(candidates);System.out.println(summary);System.out.println(groups);System.out.println("Resultados: "+output.toAbsolutePath());
    }
    private static List<AcademicDataset.Row> partition(List<AcademicDataset.Row> rows,AcademicDataset.Split s){return rows.stream().filter(r->r.split()==s).toList();}
    private static double[][] features(List<AcademicDataset.Row> rows){return rows.stream().map(AcademicDataset.Row::features).toArray(double[][]::new);}
    private static void plot(List<AcademicDataset.Row> rows,int[] labels,double[][] centers,KMeans.Scaler scaler,int k,double silhouette,Path path)throws Exception{
        int w=1200,h=780,left=110,top=145,pw=1000,ph=500;
        BufferedImage image=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);Graphics2D g=image.createGraphics();
        try{
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setColor(Color.WHITE);g.fillRect(0,0,w,h);
            g.setColor(new Color(15,23,42));g.setFont(new Font("SansSerif",Font.BOLD,30));g.drawString("Monitor IA Campus | Segmentación K-Means",left,52);
            g.setFont(new Font("SansSerif",Font.PLAIN,18));g.drawString(String.format(Locale.ROOT,"TEST sintético | K = %d | silhouette = %.3f | proyección 2D de 3 variables",k,silhouette),left,84);
            for(int i=0;i<=5;i++){int px=left+i*pw/5,py=top+ph-i*ph/5;g.setColor(new Color(226,232,240));g.drawLine(px,top,px,top+ph);g.drawLine(left,py,left+pw,py);g.setColor(Color.DARK_GRAY);g.setFont(new Font("SansSerif",Font.PLAIN,15));g.drawString((i*20)+"%",px-15,top+ph+25);g.drawString(Integer.toString(i*4),left-36,py+5);}
            g.setColor(new Color(51,65,85));g.drawRect(left,top,pw,ph);
            for(int i=0;i<rows.size();i++){var r=rows.get(i);int px=left+(int)Math.round(r.attendance()*pw),py=top+ph-(int)Math.round(r.grade()*ph/20);Color c=PALETTE[labels[i]];g.setColor(new Color(c.getRed(),c.getGreen(),c.getBlue(),170));g.fillOval(px-5,py-5,10,10);}
            for(int i=0;i<centers.length;i++){double[] raw=scaler.inverse(centers[i]);int px=left+(int)Math.round(raw[0]*pw),py=top+ph-(int)Math.round(raw[2]*ph/20);g.setColor(Color.WHITE);g.fillOval(px-11,py-11,22,22);g.setColor(PALETTE[i]);g.setStroke(new BasicStroke(3));g.drawOval(px-11,py-11,22,22);g.drawLine(px-7,py,px+7,py);g.drawLine(px,py-7,px,py+7);}
            g.setColor(Color.DARK_GRAY);g.setFont(new Font("SansSerif",Font.PLAIN,18));g.drawString("Asistencia (%)",left+pw/2-65,top+ph+55);g.rotate(-Math.PI/2,30,top+ph/2);g.drawString("Promedio histórico (0–20)",30-110,top+ph/2);g.rotate(Math.PI/2,30,top+ph/2);
            g.setFont(new Font("SansSerif",Font.PLAIN,16));for(int i=0;i<k;i++){int px=left+i*135;g.setColor(PALETTE[i]);g.fillOval(px,725,14,14);g.setColor(Color.DARK_GRAY);g.drawString("Grupo "+i,px+20,738);}g.drawString("⊕ Centroide TRAIN",left+pw-175,738);
        }finally{g.dispose();}if(!ImageIO.write(image,"png",path.toFile()))throw new IllegalStateException("PNG no disponible");
    }
}
