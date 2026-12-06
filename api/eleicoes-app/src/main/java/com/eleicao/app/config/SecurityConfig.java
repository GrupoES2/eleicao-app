package com.eleicao.app.config;

import com.eleicao.app.auth.TokenFilter;
import com.eleicao.app.auth.TokenService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.time.Clock;
import java.util.Arrays;
import java.util.List;

/**
 * Dois modos de autenticacao: token Bearer (obtido em /auth/login) e HTTP Basic, que continua valido
 * para os endpoints do chefe. A autorizacao por perfil fica aqui; as regras de negocio, nos servicos.
 */
@Configuration
public class SecurityConfig {

    @Bean
    Clock relogio() {
        return Clock.systemUTC();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    SecurityFilterChain filtros(HttpSecurity http, TokenService tokens) throws Exception {
        HttpStatusEntryPoint naoAutenticado = new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED);
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // sem o cabecalho WWW-Authenticate, para o navegador nao abrir a janela de senha no Swagger
                .httpBasic(b -> b.authenticationEntryPoint(naoAutenticado))
                .exceptionHandling(e -> e.authenticationEntryPoint(naoAutenticado))
                .authorizeHttpRequests(a -> a
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        // O contêiner reenvia erros (403, 404, 405) para /error. Sem liberar essa rota, o
                        // despacho de erro chega como anonimo e o 403 vira 401.
                        .requestMatchers("/error").permitAll()
                        .requestMatchers("/auth/login").permitAll()
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .requestMatchers("/eleitores/**").hasRole("CHEFE")
                        .requestMatchers(HttpMethod.GET, "/candidatos").authenticated()
                        .requestMatchers("/candidatos/**").hasRole("CHEFE")
                        .requestMatchers("/perfil").authenticated()
                        .requestMatchers(HttpMethod.POST, "/eleicoes/*/votos").authenticated() 
                        .requestMatchers(HttpMethod.GET, "/eleicoes/*/votos/meus-votos").authenticated()
                        .requestMatchers(HttpMethod.POST, "/eleicoes", "/eleicoes/*/abertura",
                                "/eleicoes/*/encerramento", "/eleicoes/*/sincronizacao").hasRole("CHEFE")
                        .requestMatchers(HttpMethod.PUT, "/eleicoes/*").hasRole("CHEFE")
                        .requestMatchers(HttpMethod.DELETE, "/eleicoes/*").hasRole("CHEFE")
                        .requestMatchers(HttpMethod.GET, "/eleicoes", "/eleicoes/*", "/eleicoes/*/apuracao",
                                "/eleicoes/*/resultado").authenticated()
                        .anyRequest().denyAll())
                .addFilterBefore(new TokenFilter(tokens), BasicAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(@Value("${cors.origens}") String origens) {
        CorsConfiguration configuracao = new CorsConfiguration();
        // lista separada por virgula em cors.origens
        configuracao.setAllowedOrigins(Arrays.stream(origens.split(",")).map(String::trim).filter(o -> !o.isEmpty()).toList());
        configuracao.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        configuracao.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        UrlBasedCorsConfigurationSource fonte = new UrlBasedCorsConfigurationSource();
        fonte.registerCorsConfiguration("/**", configuracao);
        return fonte;
    }
}
