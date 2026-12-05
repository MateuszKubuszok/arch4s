package arch4s.lang

import arch4s.core.ScalaClasses

/** One failed rule inside an [[ArchRuleSet]] evaluation. */
final case class RuleFailure(rule: ArchRule, result: EvaluationResult):
  def ruleName: String = rule.ruleName

/** A non-empty list of [[RuleFailure]]s - the failure side of `ArchRuleSet.checkAllEither`. */
final case class RuleFailures(failures: List[RuleFailure]):
  require(failures.nonEmpty, "RuleFailures must not be empty")

  def ruleNames: List[String] = failures.map(_.ruleName)

/** A named aggregation of rules, verified in a single pass over one imported model:
  * every rule is evaluated against the same [[ScalaClasses]] and the report says *which* rules were violated.
  *
  * {{{
  * val suite = ArchRuleSet("app rules", noInfraFromWeb.named("no infra from web"), noCycles.named("acyclic"))
  * suite.checkAll(imported)        // throws, listing the violated rule names
  * suite.checkAllEither(imported) // Either[RuleFailures, Unit], structured
  * }}}
  */
final case class ArchRuleSet(name: String, rules: List[ArchRule]):

  /** Evaluates every rule against `model` (one pass - the model is shared, not re-imported). */
  def evaluateAll(model: ScalaClasses): List[(ArchRule, EvaluationResult)] =
    rules.map(r => (r, r.evaluate(model)))

  /** The subset of rules that failed (violations, or empty-should when not allowed). */
  def failures(model: ScalaClasses): List[RuleFailure] =
    evaluateAll(model).flatMap { (rule, result) =>
      val failed = result.hasViolation || (result.considered == 0 && !rule.allowEmpty)
      if failed then Some(RuleFailure(rule, result)) else None
    }

  /** Non-throwing: `Left` lists exactly which rules failed and how, `Right(())` means all hold. */
  def checkAllEither(model: ScalaClasses): Either[RuleFailures, Unit] =
    failures(model) match
      case Nil     => Right(())
      case failure => Left(RuleFailures(failure))

  /** Throws [[Arch4sAssertionError]] listing each violated rule (by name if set) with its violations. */
  def checkAll(model: ScalaClasses): Unit =
    checkAllEither(model) match
      case Right(()) => ()
      case Left(fs)  => throw Arch4sAssertionError(report(fs))

  def report(fs: RuleFailures): String =
    val header = s"Architecture rule set '$name' violated: ${fs.failures.size} of ${rules.size} rules failed"
    val sections = fs.failures.map { f =>
      val body =
        if f.result.hasViolation then f.result.report.linesIterator.drop(1).map("    " + _).mkString("\n")
        else s"    (applied to no classes; use allowEmptyShould to permit this)"
      s"  - [${f.ruleName}]\n$body"
    }
    (header +: sections).mkString("\n")
end ArchRuleSet

object ArchRuleSet:
  def apply(name: String, rules: ArchRule*): ArchRuleSet = new ArchRuleSet(name, rules.toList)
end ArchRuleSet
