package ado.adomoney.schema;

import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@Configuration
public class SqliteMigrationConfiguration {

    @Bean
    static BeanFactoryPostProcessor sqliteMigrationBeforeJpa() {
        return beanFactory -> addMigrationDependency(beanFactory, "entityManagerFactory");
    }

    private static void addMigrationDependency(
            ConfigurableListableBeanFactory beanFactory,
            String beanName) {
        if (!beanFactory.containsBeanDefinition(beanName)) {
            return;
        }
        var definition = beanFactory.getBeanDefinition(beanName);
        List<String> dependencies = new ArrayList<>();
        if (definition.getDependsOn() != null) {
            dependencies.addAll(Arrays.asList(definition.getDependsOn()));
        }
        if (!dependencies.contains("sqliteSchemaMigration")) {
            dependencies.add("sqliteSchemaMigration");
        }
        definition.setDependsOn(dependencies.toArray(String[]::new));
    }
}
