package com.mantenimiento.springItv.config;

import com.mantenimiento.springItv.secutity.JwtAuthenticationFilter;
import com.mantenimiento.springItv.services.CustomUserDetailsService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.core.annotation.Order;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;

@Configuration
@RequiredArgsConstructor
public class SecurityConfig implements WebMvcConfigurer {

    private final AlertInterceptor alertInterceptor;

    @Bean
    public CustomUserDetailsService userDetailsService() {
        return new CustomUserDetailsService();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider(CustomUserDetailsService customUserDetailsService) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(customUserDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration authenticationConfiguration) throws Exception {
        return authenticationConfiguration.getAuthenticationManager();
    }

    /**
     * Orígenes (web) que pueden llamar a /api desde el navegador. Lista separada por comas,
     * en la variable de entorno CORS_ALLOWED_ORIGINS (ver application.properties y render.yaml).
     * La app móvil no pasa por CORS.
     */
    @Value("${app.cors.allowed-origins}")
    private String origenesPermitidos;

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(Arrays.stream(origenesPermitidos.split(","))
                .map(String::trim)
                .filter(origen -> !origen.isEmpty())
                .collect(Collectors.toList()));
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        cors.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource fuente = new UrlBasedCorsConfigurationSource();
        fuente.registerCorsConfiguration("/api/**", cors);
        return fuente;
    }

    /**
     * En /api, sin sesión o con el token caducado se responde 401 con un JSON, en vez de
     * redirigir (302) al login de la web antigua, que es lo que necesitan la web y la app.
     */
    private static void responder401(HttpServletRequest peticion, HttpServletResponse respuesta,
                                     AuthenticationException error) throws IOException {
        respuesta.setStatus(HttpStatus.UNAUTHORIZED.value());
        respuesta.setContentType("application/json;charset=UTF-8");
        respuesta.getWriter().write("{\"error\":\"Tu sesión ha caducado. Vuelve a entrar.\"}");
    }

    /**
     * API (/api/**), para la app móvil y la web nueva: solo token, sin sesión. Antes la API
     * compartía la sesión de la web antigua: tras una petición con token se creaba una cookie
     * JSESSIONID que luego bastaba, sin token, para leer los datos (y seguía valiendo tras
     * "cerrar sesión" en la app). Con STATELESS ni se crea ni se lee esa sesión en /api.
     *
     * El filtro JWT llega como parámetro y no por el constructor: él necesita el userDetailsService
     * de esta misma clase y, por constructor, la dependencia sería circular.
     */
    @Bean
    @Order(1)
    public SecurityFilterChain apiFilterChain(HttpSecurity http, JwtAuthenticationFilter jwtAuthenticationFilter) throws Exception {
        http
                .antMatcher("/api/**")
                .authenticationProvider(authenticationProvider((CustomUserDetailsService) userDetailsService()))
                .cors()
                .and()
                .csrf().disable()
                .sessionManagement()
                    .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                .and()
                // Sin token o con el token caducado: 401 con JSON, nunca la redirección al login antiguo.
                .exceptionHandling()
                    .authenticationEntryPoint(SecurityConfig::responder401)
                .and()
                .authorizeRequests()
                    .antMatchers("/api/auth/**").permitAll()
                    .anyRequest().authenticated();

        http.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    /** Web antigua (Thymeleaf): login con formulario y sesión, como siempre. */
    @Bean
    @Order(2)
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .authenticationProvider(authenticationProvider((CustomUserDetailsService) userDetailsService()))
                .csrf().disable()
                .sessionManagement()
                    .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                .and()
                .authorizeRequests()
                    .antMatchers("/usuarios/login", "/usuarios/registro", "/css/**", "/js/**", "/images/**").permitAll()
                    .anyRequest().authenticated()
                .and()
                .formLogin()
                    .loginPage("/usuarios/login")
                    .defaultSuccessUrl("/coches", true)
                    .permitAll()
                .and()
                .logout()
                    .logoutUrl("/usuarios/logout")
                    .logoutSuccessUrl("/usuarios/login?logout")
                    .permitAll();

        return http.build();
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(alertInterceptor)
                .addPathPatterns("/coches/**", "/home", "/dashboard", "/");
    }
}
