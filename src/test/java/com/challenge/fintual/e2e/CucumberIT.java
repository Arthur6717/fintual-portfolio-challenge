package com.challenge.fintual.e2e;

import org.junit.platform.suite.api.ConfigurationParameter;
import org.junit.platform.suite.api.IncludeEngines;
import org.junit.platform.suite.api.SelectClasspathResource;
import org.junit.platform.suite.api.Suite;

import static io.cucumber.junit.platform.engine.Constants.GLUE_PROPERTY_NAME;
import static io.cucumber.junit.platform.engine.Constants.PLUGIN_PROPERTY_NAME;

/**
 * Runs every Gherkin feature under {@code src/test/resources/features/} against the running
 * application (NFR-006). Failsafe picks it up in {@code ./mvnw verify} because of its {@code IT} suffix.
 *
 * <p>Step definitions live in {@code com.challenge.fintual.e2e.<context>}; the Spring context they
 * share is declared once in {@link CucumberSpringConfiguration}.
 */
@Suite
@IncludeEngines("cucumber")
@SelectClasspathResource("features")
@ConfigurationParameter(key = GLUE_PROPERTY_NAME, value = "com.challenge.fintual.e2e")
@ConfigurationParameter(key = PLUGIN_PROPERTY_NAME, value = "pretty")
class CucumberIT {
}
