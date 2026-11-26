package pe.monitorcampus.web.api;

import java.io.Serializable;
import java.util.Objects;
import java.util.function.Supplier;
import com.vaadin.flow.server.VaadinSession;
import com.vaadin.flow.server.VaadinService;
import com.vaadin.flow.server.VaadinServletRequest;
import pe.monitorcampus.client.AcademicFailure;
import pe.monitorcampus.contracts.LoginRequest;

/** JWT stays in server memory, never a browser attribute or a serialized/passivated session. */
public final class WebAcademicSession implements Serializable {
    private static final long serialVersionUID=1L;
    private transient I1AcademicHttpClient client;
    private transient Runnable rotateSessionId;
    public WebAcademicSession(I1AcademicHttpClient client,Runnable rotateSessionId) {
        this.client=Objects.requireNonNull(client);this.rotateSessionId=Objects.requireNonNull(rotateSessionId);
    }
    public static WebAcademicSession current(Supplier<I1AcademicHttpClient> factory) {
        var session=VaadinSession.getCurrent();
        if(session==null || !session.hasLock())throw new AcademicFailure(401);
        var holder=session.getAttribute(WebAcademicSession.class);
        if(holder==null) {
            holder=new WebAcademicSession(factory.get(),()->{
                if(!(VaadinService.getCurrentRequest() instanceof VaadinServletRequest request))throw new AcademicFailure(401);
                request.getHttpServletRequest().changeSessionId();
            });
            session.setAttribute(WebAcademicSession.class,holder);
        }
        return holder;
    }
    public void login(LoginRequest request) {
        var current=client();current.login(request);
        try { rotateSessionId.run(); } catch(RuntimeException failure) { current.logout();throw new AcademicFailure(401); }
    }
    public I1AcademicHttpClient client() { if(client==null)throw new AcademicFailure(401);return client; }
    public void logout() { if(client!=null)client.logout(); }
    @Override public String toString() { return "WebAcademicSession[redacted]"; }
}
