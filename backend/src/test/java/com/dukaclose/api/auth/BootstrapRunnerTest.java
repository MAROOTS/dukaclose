package com.dukaclose.api.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.context.PropertyPlaceholderAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** The first-owner runner exists only when switched on, and refuses to start with a setting missing. */
class BootstrapRunnerTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(PropertyPlaceholderAutoConfiguration.class))
            .withBean(BootstrapService.class, () -> mock(BootstrapService.class))
            .withUserConfiguration(BootstrapRunner.class);

    @Test
    void itIsAbsentUnlessSwitchedOn() {
        runner.run(context -> assertThat(context).hasNotFailed().doesNotHaveBean(BootstrapRunner.class));
        runner.withPropertyValues("duka.bootstrap.enabled=false")
                .run(context -> assertThat(context).hasNotFailed().doesNotHaveBean(BootstrapRunner.class));
    }

    @Test
    void switchedOnWithEverySettingItIsThere() {
        runner.withPropertyValues("duka.bootstrap.enabled=true", "duka.bootstrap.business-name=Duka Yetu",
                        "duka.bootstrap.owner-name=Amina", "duka.bootstrap.owner-phone=0712000111",
                        "duka.bootstrap.owner-password=kahawa-tamu-9")
                .run(context -> assertThat(context).hasSingleBean(BootstrapRunner.class));
    }

    @Test
    void switchedOnWithASettingMissingTheStartUpStops() {
        runner.withPropertyValues("duka.bootstrap.enabled=true", "duka.bootstrap.business-name=Duka Yetu",
                        "duka.bootstrap.owner-name=Amina", "duka.bootstrap.owner-phone=0712000111")
                .run(context -> assertThat(context).hasFailed()
                        .getFailure().hasStackTraceContaining("duka.bootstrap.owner-password"));
    }
}
