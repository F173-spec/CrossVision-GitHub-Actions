package com.crossvision.backend;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    UserDetailsService users(
        PasswordEncoder encoder,
        @Value("${CROSSVISION_ADMIN_PASSWORD:}") String admin,
        @Value("${CROSSVISION_VIEWER_PASSWORD:}") String viewer
    ) {
        var manager = new InMemoryUserDetailsManager();

        if (admin.length() >= 6) {
            manager.createUser(
                User.withUsername("admin")
                    .password(encoder.encode(admin))
                    .roles("ADMIN")
                    .build()
            );
        }

        if (viewer.length() >= 12) {
            manager.createUser(
                User.withUsername("viewer")
                    .password(encoder.encode(viewer))
                    .roles("VIEWER")
                    .build()
            );
        }

        return manager;
    }

    @Bean
    SecurityFilterChain securityFilterChain(
        HttpSecurity http
    ) throws Exception {

        http.authorizeHttpRequests(auth -> auth
            .requestMatchers(
                "/health",
                "/login.html",
                "/api/auth/csrf",
                "/api/auth/login"
            ).permitAll()
            .requestMatchers(
                "/api/auth/me",
                "/api/auth/check"
            ).authenticated()
            .requestMatchers(
                HttpMethod.GET, "/api/**"
            ).hasAnyRole("ADMIN", "VIEWER")
            .requestMatchers(
                HttpMethod.HEAD, "/api/**"
            ).hasAnyRole("ADMIN", "VIEWER")
            .requestMatchers("/api/**").hasRole("ADMIN")
            .anyRequest().denyAll()
        );

        http.formLogin(form -> form
            .loginPage("/login.html")
            .loginProcessingUrl("/api/auth/login")
            .successHandler((req, res, auth) ->
                res.setStatus(204))
            .failureHandler((req, res, ex) ->
                res.setStatus(401))
            .permitAll()
        );

        http.logout(logout -> logout
            .logoutUrl("/api/auth/logout")
            .invalidateHttpSession(true)
            .clearAuthentication(true)
            .deleteCookies("JSESSIONID")
            .logoutSuccessHandler((req, res, auth) ->
                res.setStatus(204))
        );

        http.exceptionHandling(errors -> errors
            .authenticationEntryPoint(
                new HttpStatusEntryPoint(
                    HttpStatus.UNAUTHORIZED
                )
            )
        );

        http.requestCache(cache -> cache.disable());

        // CSRF protection remains enabled.

        return http.build();
    }
}
