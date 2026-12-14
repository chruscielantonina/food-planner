package com.chrus.foodplanner.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI (Swagger) documentation configuration.
 * Describes the API and registers the JWT bearer authentication scheme,
 * so secured endpoints can be called directly from Swagger UI
 * after pasting the token returned by {@code POST /api/auth/login}.
 */
@Configuration
public class OpenApiConfig {

    /**
     * Name of the security scheme referenced by every secured endpoint.
     */
    public static final String BEARER_SCHEME = "bearerAuth";

    /**
     * Builds the OpenAPI definition with API metadata and the global JWT requirement.
     * Public endpoints (login, registration) simply ignore the token.
     *
     * @return the OpenAPI definition used by springdoc
     */
    @Bean
    public OpenAPI foodPlannerOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("FoodPlanner API")
                        .version("1.0")
                        .description("REST API of the FoodPlanner application: meal database, "
                                + "meal calendar with recommendations, dietetic analytics, "
                                + "home pantry and shopping lists. "
                                + "Log in with POST /api/auth/login, then click \"Authorize\" "
                                + "and paste the returned token."))
                .components(new Components()
                        .addSecuritySchemes(BEARER_SCHEME, new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("JWT token returned by POST /api/auth/login")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME));
    }
}