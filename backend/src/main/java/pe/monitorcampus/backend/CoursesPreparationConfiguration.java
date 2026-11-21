package pe.monitorcampus.backend;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import pe.monitorcampus.application.AcademicActorQueries;
import pe.monitorcampus.application.AuthenticatedActorProvider;
import pe.monitorcampus.application.CourseQueries;
import pe.monitorcampus.application.MyCourses;
import pe.monitorcampus.application.PagedCourseQueries;

/** Disabled by default; activating it still requires a real, separately reviewed identity adapter. */
@Configuration(proxyBeanMethods = false)
@Profile("academic-courses")
public class CoursesPreparationConfiguration {
    @Bean
    MyCoursesService myCoursesService(MyCourses myCourses) { return new MyCoursesService(myCourses); }

    @Bean
    MyCourses myCourses(AuthenticatedActorProvider identities, CourseQueries queries) {
        if (!(queries instanceof AcademicActorQueries actors) || !(queries instanceof PagedCourseQueries paged))
            throw new IllegalStateException("Bounded academic read adapters are required");
        return new MyCourses(identities, actors, paged);
    }
}
