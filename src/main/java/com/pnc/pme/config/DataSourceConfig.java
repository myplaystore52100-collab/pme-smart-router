package com.pnc.pme.config;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;

import javax.sql.DataSource;

/**
 * Builds the Oracle DataSource and JdbcClient used to read the PRS customer-profile view.
 */
@Configuration
@RequiredArgsConstructor
public class DataSourceConfig {

    private final PrsProperties prsProperties;

    @Bean
    public DataSource prsDataSource() {
        PrsProperties.Datasource ds = prsProperties.datasource();
        return DataSourceBuilder.create()
                .url(ds.url())
                .username(ds.username())
                .password(ds.password())
                .driverClassName(ds.driverClassName())
                .build();
    }

    @Bean
    public JdbcClient jdbcClient(DataSource dataSource) {
        return JdbcClient.create(dataSource);
    }
}
