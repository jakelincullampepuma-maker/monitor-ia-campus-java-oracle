package pe.monitorcampus.web.api;

import org.springframework.boot.SpringApplication;
import org.springframework.context.annotation.*;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.router.Route;
import pe.monitorcampus.web.WebApplication;
import pe.monitorcampus.web.views.AcademicWorkspace;

/** Optional interactive DEMO entry point on the TEST classpath only. Never part of the packaged JAR. */
public final class DemoWebApplication {
    public static void main(String[] args){
        var app=new SpringApplication(WebApplication.class,DemoConfiguration.class);
        app.setAdditionalProfiles("http-contract-demo");
        app.setDefaultProperties(java.util.Map.of("server.address","127.0.0.1","server.port","8082","vaadin.launch-browser","false"));
        app.run(args);
    }
    @Configuration(proxyBeanMethods=false)
    @Profile("http-contract-demo")
    public static class DemoConfiguration {
        @Bean(destroyMethod="close") DemoAcademicServer academicTestServer()throws Exception{return new DemoAcademicServer();}
        @Bean com.vaadin.flow.server.VaadinServiceInitListener testRoutes(){
            return event->{
                var routes=com.vaadin.flow.router.RouteConfiguration.forRegistry(event.getSource().getRouter().getRegistry());
                if(!routes.getRoute("demo-academico").map(Class::getName).filter(DemoAcademicRoute.class.getName()::equals).isPresent())
                    throw new IllegalStateException("Test-only Flow route missing");
                System.out.println("CAMPUS_DEMO_ROUTE_REGISTERED");
            };
        }
    }
    @Route("demo-academico")
    @Profile("http-contract-demo")
    public static class DemoAcademicRoute extends Div {
        public DemoAcademicRoute(DemoAcademicServer server){
            var nav=new Div(new Anchor("/","Login visual · DEMO local"),new Anchor("/preview/student/inicio","Dashboard Figma · DEMO local"));
            nav.setClassName("academic-demo-nav");
            add(nav,new AcademicWorkspace(WebAcademicSession.current(server::webClient),true));
        }
    }
}
