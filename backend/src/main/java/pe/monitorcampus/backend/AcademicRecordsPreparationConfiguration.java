package pe.monitorcampus.backend;

import org.springframework.context.annotation.*;
import pe.monitorcampus.application.*;

/** No identity, unpublished-grade fallback, synthetic account or default repositories are supplied. */
@Configuration(proxyBeanMethods=false)
@Profile("academic-records-preparation")
public class AcademicRecordsPreparationConfiguration {
    @Bean
    AcademicRecordsService academicRecordsService(AuthenticatedActorProvider identity,CourseQueries courses,
        AcademicRecordAccessQueries links,PublishedGradeQueries publishedGrades,AttendanceQueries attendance) {
        if (!(courses instanceof AcademicActorQueries actors)) throw new IllegalStateException("Verified academic actor queries required");
        return new AcademicRecordsService(new AcademicReadAuthorizer(identity,actors,links),publishedGrades,attendance);
    }
}
