package arch4s.lang

import arch4s.core.ScalaClasses

/** A non-empty list of violations - the failure side of `ArchRule.checkEither`. */
final case class NonEmptyViolations(violations: List[Violation]):
  require(violations.nonEmpty, "NonEmptyViolations must not be empty")

/** Thrown by [[ArchRule.check]] when a rule is violated. Carries a formatted report. */
final class Arch4sAssertionError(message: String) extends AssertionError(message)

/** A composable architecture rule: a description plus a plain function `ScalaClasses => EvaluationResult`. Because
  * `evaluate` is just a function, rules compose with the standard `andThen`/`compose`, and the extension methods in the
  * companion add `rule(classes)`, `check`, `and`, `or`, `as`.
  *
  * @param priority
  *   used to order violations in reports
  * @param allowEmpty
  *   if false (default), `check` fails when the rule applied to zero classes (ArchUnit's `AllowEmptyShould`)
  * @param name
  *   optional short name (see [[ArchRule.named]]) used to identify the rule in aggregated rule-set reports
  */
final case class ArchRule(
    description: String,
    evaluate: ScalaClasses => EvaluationResult,
    priority: Priority = Priority.MEDIUM,
    allowEmpty: Boolean = false,
    name: Option[String] = None
)

object ArchRule:
  extension (rule: ArchRule)
    def apply(classes: ScalaClasses): EvaluationResult = rule.evaluate(classes)

    /** Evaluates the rule and throws [[Arch4sAssertionError]] listing all violations if any. Fails with an empty-should
      * error when no class matched and the rule does not allow it.
      */
    def check(classes: ScalaClasses): Unit =
      val result = rule.evaluate(classes)
      if result.hasViolation then throw Arch4sAssertionError(result.report)
      else if result.considered == 0 && !rule.allowEmpty then
        throw Arch4sAssertionError(
          s"Architecture rule '${rule.description}' applied to no classes (use allowEmptyShould to permit this)"
        )

    /** Non-throwing variant of [[check]]: `Left` carries the non-empty list of violations (including the empty-should
      * case), `Right(())` means the rule holds.
      */
    def checkEither(classes: ScalaClasses): Either[NonEmptyViolations, Unit] =
      val result = rule.evaluate(classes)
      if result.hasViolation then Left(NonEmptyViolations(result.violations))
      else if result.considered == 0 && !rule.allowEmpty then
        Left(
          NonEmptyViolations(
            List(
              Violation(
                s"Architecture rule '${rule.description}' applied to no classes (use allowEmptyShould to permit this)"
              )
            )
          )
        )
      else Right(())

    def and(other: ArchRule): ArchRule =
      ArchRule(
        s"(${rule.description}) and (${other.description})",
        classes =>
          val a = rule.evaluate(classes)
          val b = other.evaluate(classes)
          EvaluationResult(
            s"${a.ruleDescription} and ${b.ruleDescription}",
            a.violations ++ b.violations,
            a.considered + b.considered
          )
      )

    def or(other: ArchRule): ArchRule =
      ArchRule(
        s"(${rule.description}) or (${other.description})",
        classes =>
          val a = rule.evaluate(classes)
          val b = other.evaluate(classes)
          if !a.hasViolation || !b.hasViolation then
            EvaluationResult(rule.description, Nil, a.considered + b.considered)
          else EvaluationResult(rule.description, a.violations ++ b.violations, a.considered + b.considered)
      )

    def as(newDescription: String): ArchRule = rule.copy(description = newDescription)

    /** Gives the rule a short name, used to identify it in [[ArchRuleSet]] reports. */
    def named(n: String): ArchRule = rule.copy(name = Some(n))

    /** The name if set, else the description - how the rule is identified in reports. */
    def ruleName: String = rule.name.getOrElse(rule.description)

    def asPriority(p: Priority): ArchRule = rule.copy(priority = p)

    /** ArchUnit's `AllowEmptyShould`: `check` passes even when the rule matched no classes. */
    def allowEmptyShould: ArchRule = rule.copy(allowEmpty = true)
end ArchRule
