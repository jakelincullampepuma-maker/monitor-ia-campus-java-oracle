package pe.monitorcampus.web.preview;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public final class PreviewPolicy {
    private final boolean enabled;
    public PreviewPolicy(@Value("${campus.web.preview.enabled:false}") boolean enabled) { this.enabled = enabled; }
    public boolean enabled() { return enabled; }
}
