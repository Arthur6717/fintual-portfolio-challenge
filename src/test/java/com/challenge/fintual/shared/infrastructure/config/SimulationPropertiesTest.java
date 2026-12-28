package com.challenge.fintual.shared.infrastructure.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.util.Random;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SimulationPropertiesTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(PropertiesConfiguration.class);

    @Test
    void shouldProduceTheSameSequenceWhenSeedAndPurposeAreTheSame() {
        SimulationProperties first = new SimulationProperties(42L);
        SimulationProperties second = new SimulationProperties(42L);

        assertThat(sample(first.randomFor("seeding"))).containsExactly(sample(second.randomFor("seeding")));
    }

    @Test
    void shouldProduceIndependentSequencesWhenPurposesDiffer() {
        SimulationProperties properties = new SimulationProperties(42L);

        assertThat(sample(properties.randomFor("seeding")))
                .isNotEqualTo(sample(properties.randomFor("current-price")));
    }

    @Test
    void shouldProduceDifferentSequencesWhenSeedsDiffer() {
        assertThat(sample(new SimulationProperties(42L).randomFor("seeding")))
                .isNotEqualTo(sample(new SimulationProperties(43L).randomFor("seeding")));
    }

    @Test
    void shouldReturnAFreshRandomOnEveryCallWhenPurposeIsRepeated() {
        SimulationProperties properties = new SimulationProperties(42L);

        Random first = properties.randomFor("seeding");
        Random second = properties.randomFor("seeding");

        assertThat(first).isNotSameAs(second);
        assertThat(sample(first)).containsExactly(sample(second));
    }

    @Test
    void shouldProduceUnseededSequencesWhenNoSeedIsSet() {
        SimulationProperties properties = new SimulationProperties(null);

        assertThat(sample(properties.randomFor("seeding"))).isNotEqualTo(sample(properties.randomFor("seeding")));
    }

    @Test
    void shouldRejectWhenPurposeIsBlank() {
        SimulationProperties properties = new SimulationProperties(42L);

        assertThatThrownBy(() -> properties.randomFor(" ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> properties.randomFor(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void shouldBindNoSeedWhenRandomSeedIsEmpty() {
        contextRunner.withPropertyValues("simulation.random-seed=")
                .run(context -> assertThat(context.getBean(SimulationProperties.class).randomSeed()).isNull());
    }

    @Test
    void shouldBindTheSeedWhenRandomSeedIsANumber() {
        contextRunner.withPropertyValues("simulation.random-seed=42")
                .run(context -> assertThat(context.getBean(SimulationProperties.class).randomSeed()).isEqualTo(42L));
    }

    @Test
    void shouldFailAtStartupWhenRandomSeedIsNotANumber() {
        contextRunner.withPropertyValues("simulation.random-seed=abc")
                .run(context -> assertThat(context).hasFailed());
    }

    private static long[] sample(Random random) {
        return LongStream.generate(random::nextLong).limit(20).toArray();
    }

    @EnableConfigurationProperties(SimulationProperties.class)
    static class PropertiesConfiguration {
    }
}
