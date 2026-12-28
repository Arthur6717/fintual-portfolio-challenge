package com.challenge.fintual;

import com.challenge.fintual.shared.domain.annotations.UseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.AutoConfigurationExcludeFilter;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.boot.context.TypeExcludeFilter;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;

import java.lang.annotation.Annotation;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@SpringBootApplication
// Registers every @ConfigurationProperties record (validated in its constructor, research R10).
@ConfigurationPropertiesScan
@ComponentScan(
        basePackages = {"com.challenge.fintual"},
        includeFilters = @ComponentScan.Filter(
                type = FilterType.ANNOTATION,
                classes = {UseCase.class}
        ),
        // Re-declared because this @ComponentScan replaces the one in @SpringBootApplication.
        // Without TypeExcludeFilter, @WebMvcTest slices would load every use case.
        excludeFilters = {
                @ComponentScan.Filter(type = FilterType.CUSTOM, classes = TypeExcludeFilter.class),
                @ComponentScan.Filter(type = FilterType.CUSTOM, classes = AutoConfigurationExcludeFilter.class)
        }
)
public class FintualApplicationStarter {

    private static final List<Class<? extends Annotation>> CUSTOM_STEREOTYPES = List.of(UseCase.class);
    private static final Logger LOGGER = LoggerFactory.getLogger(FintualApplicationStarter.class);

    public static void main(String[] args) {
        SpringApplication.run(FintualApplicationStarter.class, args);
    }

    /**
     * Logs only the beans registered through custom stereotypes (e.g. {@link UseCase}),
     * leaving out Spring's own infrastructure beans (only for debug development purposes).
     *
     */
    @Bean
    public CommandLineRunner commandLineRunner(ApplicationContext ctx) {
        return args -> {
            LOGGER.info("--- Let's check only the custom stereotype beans! ---");
            CUSTOM_STEREOTYPES.forEach(stereotype -> {
                String[] names = ctx.getBeanNamesForAnnotation(stereotype);
                String beanNames = names.length == 0 ? "(none)"
                        : Arrays.stream(names)
                        .sorted()
                        .collect(Collectors.joining(System.lineSeparator(), System.lineSeparator(), ""));
                LOGGER.info("++Loaded @{} beans: {}", stereotype.getSimpleName(), beanNames);
            });
        };
    }
}