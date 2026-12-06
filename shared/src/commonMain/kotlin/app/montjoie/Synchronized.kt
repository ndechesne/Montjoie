@file:OptIn(ExperimentalMultiplatform::class)

package app.montjoie

/**
 * Makes a method synchronized on the JVM (kotlin.jvm.Synchronized); no effect elsewhere, where
 * callers must use it from one thread or lock themselves.
 */
@OptionalExpectation
@Target(AnnotationTarget.FUNCTION)
expect annotation class Synchronized()
