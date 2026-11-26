package pe.monitorcampus.dl.integration;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import pe.monitorcampus.application.LaboratoryStatusQueries;
import pe.monitorcampus.dl.lab.SyntheticLaboratory;

/** Composition remains explicit. Reading status never loads weights or grants academic access.
 * The caller owns and closes the laboratory; this adapter cannot open or run its components.
 */
public final class DlLaboratoryStatusAdapter implements LaboratoryStatusQueries {
    private final SyntheticLaboratory laboratory;
    public DlLaboratoryStatusAdapter(SyntheticLaboratory laboratory) {
        this.laboratory = Objects.requireNonNull(laboratory);
    }
    @Override public List<Status> statuses() {
        return laboratory.statuses().stream().map(status -> new Status(
            Component.valueOf(status.component().name()), State.valueOf(status.state().name()),
            status.issue() == SyntheticLaboratory.Issue.NONE ? Optional.empty()
                : Optional.of(Issue.valueOf(status.issue().name())), status.availability())).toList();
    }
}
