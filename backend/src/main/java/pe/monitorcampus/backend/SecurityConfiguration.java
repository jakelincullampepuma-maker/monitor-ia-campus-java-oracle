package pe.monitorcampus.backend;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
@Configuration(proxyBeanMethods=false)
public class SecurityConfiguration {
    @Bean
    org.springframework.security.core.userdetails.UserDetailsService noDefaultAccounts() {
        return username -> { throw new org.springframework.security.core.userdetails.UsernameNotFoundException("Authentication is not configured"); };
    }
    @Bean
    SecurityFilterChain security(HttpSecurity http) throws Exception {
        return http.sessionManagement(s->s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .httpBasic(AbstractHttpConfigurer::disable).formLogin(AbstractHttpConfigurer::disable)
            .requestCache(AbstractHttpConfigurer::disable)
            .authorizeHttpRequests(a->a.requestMatchers(HttpMethod.GET,"/api/v1/status").permitAll().anyRequest().denyAll())
            .exceptionHandling(e->e
                .authenticationEntryPoint((request,response,error)->AcademicErrorResponses.authenticationPending(response))
                .accessDeniedHandler((request,response,error)->AcademicErrorResponses.denied(response)))
            .build();
    }
}
