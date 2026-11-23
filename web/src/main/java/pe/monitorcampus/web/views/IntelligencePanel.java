package pe.monitorcampus.web.views;

import com.vaadin.flow.component.html.Div;
import static pe.monitorcampus.web.ui.Elements.*;

public class IntelligencePanel extends Div {
    public IntelligencePanel(String section){
        setClassName("page wb-page");
        String title=switch(section){case "asistente"->"Asistente IA";case "recomendaciones"->"Recomendaciones IA";case "emoscan"->"EmoScan";default->"Indicadores";};
        add(heading("EXPLORACIÓN RESPONSABLE",title,"Servicios de IA sin conectar. Ningún resultado representa un análisis de personas reales."));
        if(section.equals("indicadores")){
            var cards=node("section","wb-analytics-grid");
            for(var module:new String[]{"Segmentación IA","Estadística Básica","Predicción ML","Clasificación ML","Dashboard ML","Red Neuronal IA"}){
                cards.add(node("article","panel wb-analytics-card",icon("activity"),text("span","eyebrow","MODELO PENDIENTE"),text("h2","",module),
                        text("p","","Explora el propósito del módulo. No se entrenan ni invocan modelos desde esta migración."),
                        button("Ver módulo →","secondary",()->PreviewDialogs.info(module,"Contrato I2/I3 pendiente. El original utilizaba fixtures y fórmulas ilustrativas, no un modelo validado. Esta pantalla no muestra predicciones reales."))));
            }
            add(cards);
        }else if(section.equals("emoscan")){
            add(node("section","panel rose-empty",icon("camera"),text("h2","","La cámara está apagada"),
                    text("p","","El prototipo mostraba una cámara y resultados sintéticos. La captura y biometría quedan pendientes de consentimiento, contrato I3 y revisión del equipo. No se toma ni transmite ninguna imagen.")));
        }else if(section.equals("recomendaciones")){
            add(node("section","panel recommendation",node("div","rec-image",photo("database","Servidores de datos")),
                    node("div","rec-copy",text("small","","BASE DE DATOS ORACLE · EJEMPLO"),text("h3","","Domina las consultas SQL avanzadas"),
                            text("p","","Tarjeta del diseño de Rose. No se ha analizado tu rendimiento real ni existe un recomendador conectado."))));
        }else add(empty("Tu asistente académico","El chat original daba respuestas preprogramadas. La integración de LLM y materiales está pendiente; no se aceptan mensajes privados en esta vista previa."));
    }
}
