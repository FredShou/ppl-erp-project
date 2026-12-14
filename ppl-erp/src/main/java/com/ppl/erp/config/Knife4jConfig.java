package com.ppl.erp.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class Knife4jConfig {

    @Bean
    public OpenAPI pplErpOpenApi() {
        return new OpenAPI().info(new Info()
                .title("ppl-erp API")
                .description("ppl ERP 后端接口文档")
                .version("0.0.1-SNAPSHOT"));
    }
}
