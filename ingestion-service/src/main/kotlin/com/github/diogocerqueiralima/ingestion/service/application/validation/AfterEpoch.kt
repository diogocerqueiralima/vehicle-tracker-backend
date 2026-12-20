package com.github.diogocerqueiralima.ingestion.service.application.validation

import jakarta.validation.Constraint
import jakarta.validation.ConstraintValidator
import jakarta.validation.ConstraintValidatorContext
import jakarta.validation.Payload
import java.time.Instant
import kotlin.reflect.KClass

/**
 * Requires an instant to be after the epoch. A protobuf message without a timestamp has the value of the epoch.
 */
@Target(AnnotationTarget.FIELD)
@Retention(AnnotationRetention.RUNTIME)
@Constraint(validatedBy = [AfterEpochValidator::class])
annotation class AfterEpoch(
    val message: String = "must be after the epoch",
    val groups: Array<KClass<*>> = [],
    val payload: Array<KClass<out Payload>> = []
)

/**
 * The validator of [AfterEpoch].
 */
class AfterEpochValidator : ConstraintValidator<AfterEpoch, Instant> {

    override fun isValid(value: Instant, context: ConstraintValidatorContext): Boolean = value.isAfter(Instant.EPOCH)

}
