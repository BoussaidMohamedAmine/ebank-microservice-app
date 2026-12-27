package ma.ebank.app.customerservice.security;

import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** Les appels Feign relaient le token de l'utilisateur connecté : ce sont SES droits qui s'appliquent. */
@Configuration
public class FeignAuthConfig {

    @Bean
    RequestInterceptor bearerTokenInterceptor() {
        return template -> {
            if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
                String incoming = attrs.getRequest().getHeader(HttpHeaders.AUTHORIZATION);
                if (incoming != null) template.header(HttpHeaders.AUTHORIZATION, incoming);
            }
        };
    }
}
