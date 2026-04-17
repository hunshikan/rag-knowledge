package com.rag.web.config;

import io.swagger.v3.oas.models.ExternalDocumentation;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI 文档配置
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@AutoConfiguration
public class OpenApiConfig {

    @Bean
    public OpenAPI ragOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("RAG 知识库问答系统 API")
                        .description("企业级 AI 知识库问答系统 - 基于 Spring AI Alibaba")
                        .version("1.0.0")
                        .contact(new Contact().name("RAG Team"))
                )
                .externalDocs(new ExternalDocumentation()
                        .description("项目文档")
                );
    }
}
