package com.challenge.fintual.e2e;

import io.cucumber.spring.CucumberContextConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * The single Spring context of the e2e suite: the whole application on a random port with the
 * {@code e2e} profile (fixed seed, short latencies, test price history; see
 * {@code src/test/resources/application-e2e.yaml}).
 *
 * <p>Test-only beans the step definitions need (e.g. {@link ApiClient}) are registered here
 * through {@link Import}, so they never leak into other test contexts through component scanning.
 */
@CucumberContextConfiguration
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("e2e")
@Import(ApiClient.class)
public class CucumberSpringConfiguration {
}
