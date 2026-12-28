package com.challenge.fintual.shared.domain.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks an application use case: the class that implements one inbound port ({@code <Action>Port}) and is named
 * {@code <Action>UseCase} (architecture.md, "Naming").
 *
 * <p>A plain annotation, not a Spring stereotype, so {@code application} stays free of Spring; the starter
 * registers these classes through its {@code @ComponentScan} include filter. The ArchUnit suite checks where
 * they live and how they are named (NFR-006).
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@Inherited
public @interface UseCase {
}