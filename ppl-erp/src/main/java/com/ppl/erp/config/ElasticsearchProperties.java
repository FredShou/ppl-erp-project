package com.ppl.erp.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "erp.elasticsearch")
public class ElasticsearchProperties {

    private boolean enabled = true;
    private String uris = "http://localhost:9200";
    private String username = "";
    private String password = "";
    private String indexName = "ppl_erp_materials";
    private boolean syncOnStartup = true;
    private int connectTimeoutMs = 3000;
    private int readTimeoutMs = 10000;
}
