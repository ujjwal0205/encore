package com.encore.common.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * SecurityBeans
*/
@Configuration  // is class mein @Bean methods hain: Spring unke objects bana ke rakhega

public class SecurityBeans {

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    //Har HTTP request controller se phele is chain ke filters se pass hai.
    @Bean
    SecurityFilterChain securityFilterChain(
        HttpSecurity http,

        @Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver) throws Exception{

        http

            .csrf(csrf -> csrf.disable())
            .formLogin(form -> form.disable())
            .httpBasic(basic -> basic.disable())
            .logout(logout -> logout.disable())

            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))


            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.POST,
                    "/api/auth/register",
                    "/api/auth/login",
                    "/api/auth/refresh",
                    "/api/auth/logout").permitAll()

            .requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()
            .anyRequest().authenticated())

            .exceptionHandling(ex -> ex
                    .authenticationEntryPoint((request, response, authException) ->
                        exceptionResolver.resolveException(request, response, null, authException))
                    .accessDeniedHandler((request , response , accessDeniedException) ->
                        exceptionResolver.resolveException(request, response, null, accessDeniedException)));
        return http.build();
    }
}
